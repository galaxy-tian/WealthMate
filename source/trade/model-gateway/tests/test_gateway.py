from __future__ import annotations

import asyncio
import json
import logging
import time
from collections.abc import Iterable
from typing import Any

import httpx
import pytest
from fastapi.testclient import TestClient

from app.config import Settings
from app.diagnostics import OllamaDiagnostics, duration_ns_to_ms, tokens_per_second
from app.filtering import StreamingThoughtFilter
from app.main import create_app, preload_model


class AsyncChunkStream(httpx.AsyncByteStream):
  def __init__(self, chunks: Iterable[bytes]) -> None:
    self.chunks = list(chunks)
    self.closed = False

  async def __aiter__(self):
    for chunk in self.chunks:
      yield chunk

  async def aclose(self) -> None:
    self.closed = True


class DelayedAsyncChunkStream(httpx.AsyncByteStream):
  def __init__(self, chunks: Iterable[bytes], delay_seconds: float = 0.02) -> None:
    self.chunks = list(chunks)
    self.delay_seconds = delay_seconds

  async def __aiter__(self):
    for chunk in self.chunks:
      await asyncio.sleep(self.delay_seconds)
      yield chunk

  async def aclose(self) -> None:
    pass


def ndjson(payload: dict[str, Any]) -> bytes:
  return (json.dumps(payload, ensure_ascii=False) + '\n').encode('utf-8')


def chat_request(**overrides: Any) -> dict[str, Any]:
  body: dict[str, Any] = {
    'model': 'qwen3:8b',
    'messages': [
      {'role': 'system', 'content': 'Be concise.'},
      {'role': 'user', 'content': '你好'},
      {'role': 'assistant', 'content': '我在'},
      {'role': 'user', 'content': '继续'},
    ],
    'stream': False,
  }
  body.update(overrides)
  return body


def gateway_settings(**overrides: Any) -> Settings:
  values: dict[str, Any] = {
    'ollama_base_url': 'http://ollama.test',
    'model_name': 'qwen3:8b',
    'keep_alive': '-1',
    'default_temperature': 0.2,
    'max_output_tokens': 64,
    'warmup_enabled': False,
    'residency_check_interval_seconds': 0.05,
    'preload_retry_interval_seconds': 0.01,
    'preload_max_retry_interval_seconds': 0.01,
  }
  values.update(overrides)
  return Settings(**values)


def wait_until(predicate, timeout_seconds: float = 1.0) -> None:
  deadline = time.monotonic() + timeout_seconds
  while time.monotonic() < deadline:
    if predicate():
      return
    time.sleep(0.01)
  assert predicate()


def create_test_client(handler, settings: Settings | None = None) -> TestClient:
  app = create_app(
    settings
    or gateway_settings(keep_alive='45m'),
    transport=httpx.MockTransport(handler),
  )
  return TestClient(app)


def default_chat_stream() -> list[bytes]:
  return [
    ndjson({'message': {'role': 'assistant', 'content': '你'}, 'done': False}),
    ndjson({'message': {'role': 'assistant', 'content': '好'}, 'done': False}),
    ndjson({'done': True, 'done_reason': 'stop', 'prompt_eval_count': 9, 'eval_count': 2}),
  ]


def test_ollama_diagnostics_extracts_final_performance_fields() -> None:
  diagnostics = OllamaDiagnostics()
  diagnostics.observe_payload(
    {
      'load_duration': 2_000_000,
      'prompt_eval_count': 100,
      'prompt_eval_duration': 4_000_000_000,
      'eval_count': 20,
      'eval_duration': 2_000_000_000,
      'total_duration': 6_500_000_000,
    },
  )

  assert diagnostics.ollama_load_ms == 2
  assert diagnostics.ollama_prompt_eval_ms == 4000
  assert diagnostics.ollama_eval_ms == 2000
  assert diagnostics.ollama_total_ms == 6500
  assert diagnostics.prompt_eval_count == 100
  assert diagnostics.eval_count == 20
  assert diagnostics.prompt_tokens_per_second == 25.0
  assert diagnostics.completion_tokens_per_second == 10.0


def test_duration_and_token_rate_helpers_handle_zero_and_invalid_values() -> None:
  assert duration_ns_to_ms(1_500_000) == 1
  assert duration_ns_to_ms('2000000') == 2
  assert duration_ns_to_ms(None) is None
  assert tokens_per_second(12, 3_000_000_000) == 4.0
  assert tokens_per_second(12, 0) is None
  assert tokens_per_second(0, 3_000_000_000) is None
  assert tokens_per_second(12, None) is None


def test_diagnostics_records_first_chunk_and_visible_token_once() -> None:
  diagnostics = OllamaDiagnostics()
  diagnostics.mark_first_upstream_chunk(11)
  diagnostics.mark_first_upstream_chunk(22)
  diagnostics.mark_first_visible_token(33)
  diagnostics.mark_first_visible_token(44)

  assert diagnostics.first_upstream_chunk_ms == 11
  assert diagnostics.first_visible_token_ms == 33


def test_thinking_filter_counts_cross_chunk_think_tags_and_ignores_normal_text() -> None:
  thought_filter = StreamingThoughtFilter()
  assert thought_filter.feed('A<th') == 'A'
  assert thought_filter.feed('ink>secret') == ''
  assert thought_filter.feed('</thi') == ''
  assert thought_filter.feed('nk>B') == 'B'
  assert thought_filter.flush() == ''

  assert thought_filter.thinking_chars_dropped == len('secret')
  assert thought_filter.thinking_chunk_count >= 1

  normal_filter = StreamingThoughtFilter()
  assert normal_filter.feed('plain answer') == 'plain answer'
  assert normal_filter.flush() == ''
  assert normal_filter.thinking_chars_dropped == 0
  assert normal_filter.thinking_chunk_count == 0


def test_default_keep_alive_is_permanent_and_env_can_override(monkeypatch: pytest.MonkeyPatch) -> None:
  assert Settings().keep_alive == '-1'

  monkeypatch.setenv('MODEL_KEEP_ALIVE', '15m')
  assert Settings.from_env().keep_alive == '15m'


def test_health_reports_available_loaded_and_degraded_states() -> None:
  def ok_handler(request: httpx.Request) -> httpx.Response:
    if request.url.path == '/api/tags':
      return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}, {'name': 'llama3'}]})
    if request.url.path == '/api/ps':
      return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})
    return httpx.Response(404)

  with create_test_client(ok_handler) as client:
    response = client.get('/health')
    assert response.status_code == 200
    assert response.json()['status'] == 'ok'
    assert response.json()['model'] == 'qwen3:8b'
    assert response.json()['ollamaReachable'] is True
    assert response.json()['modelAvailable'] is True
    assert response.json()['modelLoaded'] is None
    ready = client.get('/ready')
    assert ready.status_code == 200
    assert ready.json()['modelLoaded'] is True

  def unloaded_handler(request: httpx.Request) -> httpx.Response:
    if request.url.path == '/api/tags':
      return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})
    if request.url.path == '/api/ps':
      return httpx.Response(200, json={'models': []})
    return httpx.Response(404)

  with create_test_client(unloaded_handler) as client:
    response = client.get('/health')
    assert response.status_code == 200
    assert response.json()['status'] == 'ok'
    assert response.json()['ollamaReachable'] is True
    assert response.json()['modelAvailable'] is True
    assert response.json()['modelLoaded'] is None
    ready = client.get('/ready')
    assert ready.status_code == 503
    assert ready.json()['status'] == 'degraded'
    assert ready.json()['modelLoaded'] is False

  def down_handler(request: httpx.Request) -> httpx.Response:
    raise httpx.ConnectError('down', request=request)

  with create_test_client(down_handler) as client:
    response = client.get('/health')
    assert response.status_code == 503
    assert response.json()['status'] == 'degraded'
    assert response.json()['ollamaReachable'] is False
    assert response.json()['modelAvailable'] is False
    assert response.json()['modelLoaded'] is None
    ready = client.get('/ready')
    assert ready.status_code == 503
    assert ready.json()['ollamaReachable'] is False
    assert ready.json()['modelLoaded'] is False


def test_models_only_exposes_configured_qwen_model_and_rejects_other_models() -> None:
  with create_test_client(lambda _request: httpx.Response(500)) as client:
    response = client.get('/v1/models')
    assert response.status_code == 200
    assert [item['id'] for item in response.json()['data']] == ['qwen3:8b']

    bad_model = client.post('/v1/chat/completions', json=chat_request(model='not-qwen'))
    assert bad_model.status_code == 400
    assert bad_model.json()['error']['code'] == 'model_not_supported'


def test_ollama_payload_forces_think_false_keep_alive_and_parameter_caps() -> None:
  seen_payload: dict[str, Any] = {}

  def handler(request: httpx.Request) -> httpx.Response:
    nonlocal seen_payload
    seen_payload = json.loads(request.content)
    return httpx.Response(200, stream=AsyncChunkStream(default_chat_stream()))

  with create_test_client(handler) as client:
    response = client.post(
      '/v1/chat/completions',
      json=chat_request(
        stream=False,
        temperature=None,
        top_p=0.7,
        max_tokens=999999,
        stop=['END'],
        user='ignored-user',
        response_format={'type': 'json_object'},
        think=True,
        reasoning='ignored',
      ),
    )

  assert response.status_code == 200
  assert seen_payload['model'] == 'qwen3:8b'
  assert seen_payload['think'] is False
  assert seen_payload['keep_alive'] == '45m'
  assert seen_payload['stream'] is True
  assert seen_payload['format'] == 'json'
  assert seen_payload['options'] == {'temperature': 0.2, 'num_predict': 64, 'top_p': 0.7, 'stop': ['END']}
  assert 'user' not in seen_payload
  assert 'reasoning' not in seen_payload


def test_startup_preload_payload_forces_think_false_and_permanent_keep_alive() -> None:
  seen_payloads: list[dict[str, Any]] = []

  def handler(request: httpx.Request) -> httpx.Response:
    if request.url.path == '/api/ps':
      if seen_payloads:
        return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})
      return httpx.Response(200, json={'models': []})
    if request.url.path == '/api/chat':
      seen_payloads.append(json.loads(request.content))
      return httpx.Response(200, stream=AsyncChunkStream([ndjson({'done': True})]))
    return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})

  settings = gateway_settings(warmup_enabled=True)
  with create_test_client(handler, settings):
    wait_until(lambda: len(seen_payloads) == 1)

  assert seen_payloads[0]['think'] is False
  assert seen_payloads[0]['keep_alive'] == -1
  assert seen_payloads[0]['stream'] is True
  assert seen_payloads[0]['options']['num_predict'] == 1


def test_ollama_not_ready_retries_preload_in_background() -> None:
  chat_attempts = 0

  def handler(request: httpx.Request) -> httpx.Response:
    nonlocal chat_attempts
    if request.url.path == '/api/ps':
      if chat_attempts >= 2:
        return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})
      return httpx.Response(200, json={'models': []})
    if request.url.path == '/api/chat':
      chat_attempts += 1
      if chat_attempts == 1:
        raise httpx.ConnectError('down', request=request)
      return httpx.Response(200, stream=AsyncChunkStream([ndjson({'done': True})]))
    return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})

  settings = gateway_settings(warmup_enabled=True)
  with create_test_client(handler, settings):
    wait_until(lambda: chat_attempts >= 2)

  assert chat_attempts == 2


def test_model_unloaded_triggers_recovery_and_loaded_model_skips_preload() -> None:
  recovery_attempts = 0

  def unloaded_handler(request: httpx.Request) -> httpx.Response:
    nonlocal recovery_attempts
    if request.url.path == '/api/ps':
      if recovery_attempts:
        return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})
      return httpx.Response(200, json={'models': []})
    if request.url.path == '/api/chat':
      recovery_attempts += 1
      return httpx.Response(200, stream=AsyncChunkStream([ndjson({'done': True})]))
    return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})

  with create_test_client(unloaded_handler, gateway_settings(warmup_enabled=True)):
    wait_until(lambda: recovery_attempts == 1)

  loaded_chat_attempts = 0

  def loaded_handler(request: httpx.Request) -> httpx.Response:
    nonlocal loaded_chat_attempts
    if request.url.path == '/api/ps':
      return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})
    if request.url.path == '/api/chat':
      loaded_chat_attempts += 1
      return httpx.Response(200, stream=AsyncChunkStream([ndjson({'done': True})]))
    return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})

  with create_test_client(loaded_handler, gateway_settings(warmup_enabled=True)):
    time.sleep(0.05)

  assert loaded_chat_attempts == 0


def test_loaded_model_with_finite_expiry_refreshes_when_default_is_permanent() -> None:
  refresh_attempts = 0

  def handler(request: httpx.Request) -> httpx.Response:
    nonlocal refresh_attempts
    if request.url.path == '/api/ps':
      if refresh_attempts:
        return httpx.Response(200, json={'models': [{'name': 'qwen3:8b', 'expires_at': '2318-09-27T10:39:04+08:00'}]})
      return httpx.Response(200, json={'models': [{'name': 'qwen3:8b', 'expires_at': '2026-06-17T10:56:08+08:00'}]})
    if request.url.path == '/api/chat':
      refresh_attempts += 1
      return httpx.Response(200, stream=AsyncChunkStream([ndjson({'done': True})]))
    return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})

  with create_test_client(handler, gateway_settings(warmup_enabled=True)):
    wait_until(lambda: refresh_attempts == 1)

  assert refresh_attempts == 1


def test_concurrent_preload_checks_do_not_duplicate_load_requests() -> None:
  chat_attempts = 0

  def handler(request: httpx.Request) -> httpx.Response:
    nonlocal chat_attempts
    if request.url.path == '/api/chat':
      chat_attempts += 1
      return httpx.Response(200, stream=DelayedAsyncChunkStream([ndjson({'done': True})]))
    return httpx.Response(200, json={'models': []})

  async def run() -> list[bool]:
    app = create_app(gateway_settings(), transport=httpx.MockTransport(handler))
    try:
      return await asyncio.gather(preload_model(app), preload_model(app))
    finally:
      await app.state.ollama_client.aclose()

  results = asyncio.run(run())

  assert chat_attempts == 1
  assert results.count(True) == 1
  assert results.count(False) == 1


def test_streaming_openai_sse_format_contains_role_chunks_done_and_utf8() -> None:
  def handler(_request: httpx.Request) -> httpx.Response:
    return httpx.Response(200, stream=AsyncChunkStream(default_chat_stream()))

  with create_test_client(handler) as client:
    with client.stream('POST', '/v1/chat/completions', json=chat_request(stream=True)) as response:
      text = response.read().decode('utf-8')

  assert response.status_code == 200
  assert response.headers['content-type'].startswith('text/event-stream')
  assert text.count('\n\n') >= 4
  assert '"delta":{"role":"assistant"}' in text
  assert '"delta":{"content":"你"}' in text
  assert '"delta":{"content":"好"}' in text
  assert '"finish_reason":"stop"' in text
  assert text.endswith('data: [DONE]\n\n')


def test_non_stream_response_maps_usage_and_filters_thinking_fields() -> None:
  def handler(_request: httpx.Request) -> httpx.Response:
    chunks = [
      ndjson({'message': {'content': '<think>secret</think>最终'}, 'thinking': 'hidden', 'done': False}),
      ndjson({'message': {'content': '回答'}, 'reasoning_content': 'hidden', 'done': False}),
      ndjson({'done': True, 'done_reason': 'stop', 'prompt_eval_count': 11, 'eval_count': 3}),
    ]
    return httpx.Response(200, stream=AsyncChunkStream(chunks))

  with create_test_client(handler) as client:
    response = client.post('/v1/chat/completions', json=chat_request(stream=False))

  assert response.status_code == 200
  payload = response.json()
  assert payload['object'] == 'chat.completion'
  assert payload['choices'][0]['message'] == {'role': 'assistant', 'content': '最终回答'}
  assert payload['usage'] == {'prompt_tokens': 11, 'completion_tokens': 3, 'total_tokens': 14}
  assert 'secret' not in response.text
  assert 'hidden' not in response.text


def test_reasoning_fields_are_counted_but_never_logged_or_returned(caplog: pytest.LogCaptureFixture) -> None:
  def handler(_request: httpx.Request) -> httpx.Response:
    chunks = [
      ndjson({'message': {'content': '<think>hidden-plan'}, 'thinking': 'field-secret', 'done': False}),
      ndjson({'message': {'content': '</think>visible'}, 'reasoning_content': 'reasoning-secret', 'done': False}),
      ndjson(
        {
          'done': True,
          'done_reason': 'stop',
          'prompt_eval_count': 4,
          'eval_count': 2,
          'load_duration': 1_000_000,
          'prompt_eval_duration': 2_000_000_000,
          'eval_duration': 1_000_000_000,
          'total_duration': 3_100_000_000,
        },
      ),
    ]
    return httpx.Response(200, stream=AsyncChunkStream(chunks))

  with caplog.at_level(logging.INFO, logger='model_gateway'):
    with create_test_client(handler) as client:
      response = client.post(
        '/v1/chat/completions',
        json=chat_request(messages=[{'role': 'user', 'content': 'private customer prompt'}]),
      )

  assert response.status_code == 200
  assert response.json()['choices'][0]['message']['content'] == 'visible'
  assert 'hidden-plan' not in response.text
  assert 'field-secret' not in response.text
  assert 'reasoning-secret' not in response.text

  logs = '\n'.join(record.getMessage() for record in caplog.records)
  assert 'ollamaLoadMs=1' in logs
  assert 'ollamaPromptEvalMs=2000' in logs
  assert 'ollamaEvalMs=1000' in logs
  assert 'ollamaTotalMs=3100' in logs
  assert 'promptEvalCount=4' in logs
  assert 'evalCount=2' in logs
  assert 'promptTokensPerSecond=2.0' in logs
  assert 'completionTokensPerSecond=2.0' in logs
  assert 'firstUpstreamChunkMs=' in logs
  assert 'firstVisibleTokenMs=' in logs
  assert 'thinkingChunkCount=' in logs
  assert 'thinkingCharsDropped=' in logs
  assert 'reasoningFieldCount=2' in logs
  assert 'private customer prompt' not in logs
  assert 'hidden-plan' not in logs
  assert 'field-secret' not in logs
  assert 'reasoning-secret' not in logs


def test_think_filter_handles_single_and_cross_chunk_tags_without_dropping_normal_text() -> None:
  def handler(_request: httpx.Request) -> httpx.Response:
    chunks = [
      ndjson({'message': {'content': 'A<think>hidden</think>B'}, 'done': False}),
      ndjson({'message': {'content': 'C<th'}, 'done': False}),
      ndjson({'message': {'content': 'ink>private'}, 'done': False}),
      ndjson({'message': {'content': '</thi'}, 'done': False}),
      ndjson({'message': {'content': 'nk>D'}, 'done': False}),
      ndjson({'done': True, 'done_reason': 'stop'}),
    ]
    return httpx.Response(200, stream=AsyncChunkStream(chunks))

  with create_test_client(handler) as client:
    response = client.post('/v1/chat/completions', json=chat_request(stream=False))

  assert response.json()['choices'][0]['message']['content'] == 'ABCD'


def test_ollama_errors_are_mapped_to_openai_style_errors() -> None:
  def handler(_request: httpx.Request) -> httpx.Response:
    return httpx.Response(503, json={'error': 'raw internal'})

  with create_test_client(handler) as client:
    response = client.post('/v1/chat/completions', json=chat_request(stream=False))

  assert response.status_code == 502
  assert response.json()['error']['message'] == 'Ollama request failed'
  assert 'raw internal' not in response.text


def test_api_key_enabled_and_disabled_modes() -> None:
  def handler(_request: httpx.Request) -> httpx.Response:
    return httpx.Response(200, json={'models': []})

  with create_test_client(handler, Settings(api_key='', warmup_enabled=False)) as client:
    assert client.get('/v1/models').status_code == 200

  with create_test_client(handler, Settings(api_key='test-key', warmup_enabled=False)) as client:
    assert client.get('/v1/models').status_code == 401
    assert client.get('/v1/models', headers={'Authorization': 'Bearer wrong'}).status_code == 401
    assert client.get('/v1/models', headers={'Authorization': 'Bearer test-key'}).status_code == 200


def test_logs_do_not_include_message_body_or_api_key(caplog: pytest.LogCaptureFixture) -> None:
  def handler(_request: httpx.Request) -> httpx.Response:
    return httpx.Response(200, stream=AsyncChunkStream(default_chat_stream()))

  settings = Settings(api_key='super-secret-key', warmup_enabled=False)
  with caplog.at_level(logging.INFO, logger='model_gateway'):
    with create_test_client(handler, settings) as client:
      response = client.post(
        '/v1/chat/completions',
        headers={'Authorization': 'Bearer super-secret-key'},
        json=chat_request(messages=[{'role': 'user', 'content': 'secret customer holdings question'}]),
      )

  assert response.status_code == 200
  logs = '\n'.join(record.getMessage() for record in caplog.records)
  assert 'requestId=' in logs
  assert 'firstTokenMs=' in logs
  assert 'secret customer holdings question' not in logs
  assert 'super-secret-key' not in logs


def test_preload_logs_only_safe_fields(caplog: pytest.LogCaptureFixture) -> None:
  def handler(request: httpx.Request) -> httpx.Response:
    if request.url.path == '/api/chat':
      return httpx.Response(500, json={'error': 'secret customer holdings question super-secret-key'})
    return httpx.Response(200, json={'models': []})

  async def run() -> bool:
    app = create_app(gateway_settings(), transport=httpx.MockTransport(handler))
    try:
      return await preload_model(app, retry_count=3)
    finally:
      await app.state.ollama_client.aclose()

  with caplog.at_level(logging.INFO, logger='model_gateway'):
    assert asyncio.run(run()) is False

  logs = '\n'.join(record.getMessage() for record in caplog.records)
  assert 'event=model_preload_failed' in logs
  assert 'model=qwen3:8b' in logs
  assert 'durationMs=' in logs
  assert 'loaded=false' in logs
  assert 'ollamaReachable=false' in logs
  assert 'retryCount=3' in logs
  assert 'HTTPStatus=' not in logs
  assert 'promptTokenCount' not in logs
  assert 'secret customer holdings question' not in logs
  assert 'super-secret-key' not in logs


def test_warmup_failure_does_not_crash_startup(caplog: pytest.LogCaptureFixture) -> None:
  def handler(request: httpx.Request) -> httpx.Response:
    if request.url.path == '/api/chat':
      return httpx.Response(500, json={'error': 'warmup failed'})
    if request.url.path == '/api/tags':
      return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})
    return httpx.Response(200, json={'models': []})

  with caplog.at_level(logging.WARNING, logger='model_gateway'):
    with create_test_client(handler, gateway_settings(warmup_enabled=True)) as client:
      assert client.get('/health').status_code == 200
      response = client.get('/ready')
      wait_until(lambda: 'event=model_preload_failed' in '\n'.join(record.getMessage() for record in caplog.records))

  assert response.status_code == 503
  assert response.json()['status'] == 'degraded'
  assert 'event=model_preload_failed' in '\n'.join(record.getMessage() for record in caplog.records)


def test_residency_task_is_cancelled_on_shutdown() -> None:
  def handler(request: httpx.Request) -> httpx.Response:
    if request.url.path == '/api/ps':
      return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})
    return httpx.Response(200, json={'models': [{'name': 'qwen3:8b'}]})

  app = create_app(gateway_settings(warmup_enabled=True, residency_check_interval_seconds=10.0), transport=httpx.MockTransport(handler))
  with TestClient(app) as client:
    assert client.get('/health').status_code == 200
    task = app.state.residency_task
    assert task is not None
    assert not task.done()

  assert task.done()


def test_upstream_stream_is_closed_when_client_stream_is_closed() -> None:
  stream = AsyncChunkStream(
    [
      ndjson({'message': {'content': 'first'}, 'done': False}),
      ndjson({'message': {'content': 'second'}, 'done': False}),
      ndjson({'done': True, 'done_reason': 'stop'}),
    ],
  )

  def handler(_request: httpx.Request) -> httpx.Response:
    return httpx.Response(200, stream=stream)

  with create_test_client(handler) as client:
    response = client.build_request('POST', '/v1/chat/completions', json=chat_request(stream=True))
    with client.stream(response.method, str(response.url), content=response.content, headers=response.headers) as stream_response:
      next(stream_response.iter_lines())

  assert stream.closed is True

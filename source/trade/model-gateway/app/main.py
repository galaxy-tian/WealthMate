from __future__ import annotations

import asyncio
import hmac
import json
import logging
import time
import uuid
from collections.abc import AsyncIterator
from contextlib import asynccontextmanager, suppress
from typing import Any

import httpx
from fastapi import Depends, FastAPI, Header, HTTPException, Request, status
from fastapi.exception_handlers import http_exception_handler
from fastapi.responses import JSONResponse, StreamingResponse
from pydantic import ValidationError

from app.config import Settings, configure_logging
from app.diagnostics import OllamaDiagnostics
from app.filtering import StreamingThoughtFilter
from app.schemas import ChatCompletionRequest

logger = logging.getLogger('model_gateway')


def create_app(settings: Settings | None = None, transport: httpx.AsyncBaseTransport | None = None) -> FastAPI:
  resolved_settings = settings or Settings.from_env()
  configure_logging(resolved_settings)

  @asynccontextmanager
  async def lifespan(app: FastAPI) -> AsyncIterator[None]:
    if not resolved_settings.api_key:
      logger.warning('Model gateway authentication is disabled')
    app.state.preload_lock = asyncio.Lock()
    app.state.residency_task = None
    if resolved_settings.warmup_enabled:
      app.state.residency_task = asyncio.create_task(model_residency_loop(app))
    try:
      yield
    finally:
      task: asyncio.Task[None] | None = app.state.residency_task
      if task is not None:
        task.cancel()
        with suppress(asyncio.CancelledError):
          await task
      await app.state.ollama_client.aclose()

  app = FastAPI(title='Unified qwen3 Model Gateway', version='0.1.0', lifespan=lifespan)
  app.state.settings = resolved_settings
  app.state.ollama_client = httpx.AsyncClient(
    base_url=resolved_settings.ollama_base_url,
    timeout=httpx.Timeout(resolved_settings.request_timeout_seconds, connect=10.0),
    transport=transport,
  )

  @app.exception_handler(HTTPException)
  async def openai_http_exception_handler(request: Request, exc: HTTPException) -> JSONResponse:
    if isinstance(exc.detail, dict) and 'error' in exc.detail:
      return JSONResponse(exc.detail, status_code=exc.status_code, headers=exc.headers)
    return await http_exception_handler(request, exc)

  @app.get('/health')
  async def health() -> JSONResponse:
    settings = app.state.settings
    tags_reachable, available = await get_model_available(app)
    healthy = tags_reachable and available
    body = {
      'status': 'ok' if healthy else 'degraded',
      'ollamaReachable': tags_reachable,
      'model': settings.model_name,
      'modelAvailable': available,
      'modelLoaded': None,
      'note': 'health checks service reachability and Ollama tags only; readiness is validated by chat calls',
    }
    return JSONResponse(body, status_code=status.HTTP_200_OK if healthy else status.HTTP_503_SERVICE_UNAVAILABLE)

  @app.get('/ready')
  async def ready() -> JSONResponse:
    settings = app.state.settings
    reachable, loaded, permanent = await get_model_loaded_state(app)
    ready_state = reachable and loaded
    body = {
      'status': 'ok' if ready_state else 'degraded',
      'ollamaReachable': reachable,
      'model': settings.model_name,
      'modelLoaded': loaded,
      'permanentResidency': permanent,
    }
    return JSONResponse(body, status_code=status.HTTP_200_OK if ready_state else status.HTTP_503_SERVICE_UNAVAILABLE)

  @app.get('/v1/models')
  async def models(_: None = Depends(require_api_key)) -> dict[str, Any]:
    settings = app.state.settings
    return {
      'object': 'list',
      'data': [
        {
          'id': settings.model_name,
          'object': 'model',
          'created': 0,
          'owned_by': 'local',
        },
      ],
    }

  @app.post('/v1/chat/completions', response_model=None)
  async def chat_completions(request: Request, _: None = Depends(require_api_key)) -> JSONResponse | StreamingResponse:
    request_id = f'chatcmpl-{uuid.uuid4().hex}'
    started_at = time.perf_counter()
    try:
      chat_request = ChatCompletionRequest.model_validate(await request.json())
    except (ValidationError, json.JSONDecodeError) as exc:
      raise openai_error('Invalid request body', 400, 'invalid_request_error') from exc

    settings = app.state.settings
    if chat_request.model != settings.model_name:
      raise openai_error(f"Unsupported model '{chat_request.model}'. Only '{settings.model_name}' is available.", 400, 'invalid_request_error', 'model', 'model_not_supported')

    ollama_payload = build_ollama_payload(chat_request, settings)
    if chat_request.stream:
      return StreamingResponse(
        stream_openai_chunks(request, request_id, ollama_payload, started_at),
        media_type='text/event-stream',
        headers={'Cache-Control': 'no-cache', 'X-Accel-Buffering': 'no'},
      )

    return await complete_non_stream(request_id, ollama_payload, started_at)

  async def stream_openai_chunks(request: Request, request_id: str, ollama_payload: dict[str, Any], started_at: float) -> AsyncIterator[str]:
    settings = app.state.settings
    thought_filter = StreamingThoughtFilter()
    diagnostics = OllamaDiagnostics()
    first_token_ms: int | None = None
    prompt_tokens = 0
    completion_tokens = 0
    finish_reason = 'stop'
    client_disconnected = False
    error_type = ''
    yield sse_data(chunk_payload(request_id, settings.model_name, {'role': 'assistant'}, None))
    upstream_started_at = time.perf_counter()
    try:
      async with app.state.ollama_client.stream('POST', '/api/chat', json=ollama_payload) as response:
        if response.status_code >= 400:
          error_type = 'ollama_error'
          yield sse_data(error_payload('Ollama request failed', 'upstream_error'))
          yield 'data: [DONE]\n\n'
          log_request(request_id, settings.model_name, True, response.status_code, started_at, first_token_ms, prompt_tokens, completion_tokens, finish_reason, client_disconnected, error_type, diagnostics)
          return
        async for line in response.aiter_lines():
          if await request.is_disconnected():
            client_disconnected = True
            break
          if not line.strip():
            continue
          diagnostics.mark_first_upstream_chunk(elapsed_ms(upstream_started_at))
          payload = json.loads(line)
          diagnostics.observe_payload(payload)
          prompt_tokens = int(payload.get('prompt_eval_count') or prompt_tokens or 0)
          completion_tokens = int(payload.get('eval_count') or completion_tokens or 0)
          if payload.get('done'):
            finish_reason = map_finish_reason(payload.get('done_reason'))
            break
          text = extract_ollama_content(payload)
          before_drop_chunks = thought_filter.thinking_chunk_count
          before_drop_chars = thought_filter.thinking_chars_dropped
          clean = thought_filter.feed(text)
          diagnostics.observe_thinking_drop(
            thought_filter.thinking_chunk_count - before_drop_chunks,
            thought_filter.thinking_chars_dropped - before_drop_chars,
          )
          if clean:
            if first_token_ms is None:
              first_token_ms = elapsed_ms(started_at)
              diagnostics.mark_first_visible_token(elapsed_ms(upstream_started_at))
            yield sse_data(chunk_payload(request_id, settings.model_name, {'content': clean}, None))
      before_drop_chunks = thought_filter.thinking_chunk_count
      before_drop_chars = thought_filter.thinking_chars_dropped
      tail = thought_filter.flush()
      diagnostics.observe_thinking_drop(
        thought_filter.thinking_chunk_count - before_drop_chunks,
        thought_filter.thinking_chars_dropped - before_drop_chars,
      )
      if tail and not client_disconnected:
        if first_token_ms is None:
          first_token_ms = elapsed_ms(started_at)
          diagnostics.mark_first_visible_token(elapsed_ms(upstream_started_at))
        yield sse_data(chunk_payload(request_id, settings.model_name, {'content': tail}, None))
      if not client_disconnected:
        yield sse_data(chunk_payload(request_id, settings.model_name, {}, finish_reason))
        yield 'data: [DONE]\n\n'
    except asyncio.CancelledError:
      client_disconnected = True
      raise
    except Exception:
      error_type = 'gateway_error'
      yield sse_data(error_payload('Model gateway stream failed', 'internal_error'))
      yield 'data: [DONE]\n\n'
    finally:
      log_request(request_id, settings.model_name, True, 200, started_at, first_token_ms, prompt_tokens, completion_tokens, finish_reason, client_disconnected, error_type, diagnostics)

  async def complete_non_stream(request_id: str, ollama_payload: dict[str, Any], started_at: float) -> JSONResponse:
    settings = app.state.settings
    thought_filter = StreamingThoughtFilter()
    diagnostics = OllamaDiagnostics()
    content_parts: list[str] = []
    prompt_tokens = 0
    completion_tokens = 0
    finish_reason = 'stop'
    first_token_ms: int | None = None
    upstream_started_at = time.perf_counter()
    try:
      async with app.state.ollama_client.stream('POST', '/api/chat', json=ollama_payload) as response:
        if response.status_code >= 400:
          log_request(request_id, settings.model_name, False, response.status_code, started_at, first_token_ms, prompt_tokens, completion_tokens, finish_reason, False, 'ollama_error', diagnostics)
          raise openai_error('Ollama request failed', 502, 'upstream_error')
        async for line in response.aiter_lines():
          if not line.strip():
            continue
          diagnostics.mark_first_upstream_chunk(elapsed_ms(upstream_started_at))
          payload = json.loads(line)
          diagnostics.observe_payload(payload)
          prompt_tokens = int(payload.get('prompt_eval_count') or prompt_tokens or 0)
          completion_tokens = int(payload.get('eval_count') or completion_tokens or 0)
          if payload.get('done'):
            finish_reason = map_finish_reason(payload.get('done_reason'))
            break
          before_drop_chunks = thought_filter.thinking_chunk_count
          before_drop_chars = thought_filter.thinking_chars_dropped
          clean = thought_filter.feed(extract_ollama_content(payload))
          diagnostics.observe_thinking_drop(
            thought_filter.thinking_chunk_count - before_drop_chunks,
            thought_filter.thinking_chars_dropped - before_drop_chars,
          )
          if clean:
            if first_token_ms is None:
              first_token_ms = elapsed_ms(started_at)
              diagnostics.mark_first_visible_token(elapsed_ms(upstream_started_at))
            content_parts.append(clean)
      before_drop_chunks = thought_filter.thinking_chunk_count
      before_drop_chars = thought_filter.thinking_chars_dropped
      tail = thought_filter.flush()
      diagnostics.observe_thinking_drop(
        thought_filter.thinking_chunk_count - before_drop_chunks,
        thought_filter.thinking_chars_dropped - before_drop_chars,
      )
      if tail:
        if first_token_ms is None:
          first_token_ms = elapsed_ms(started_at)
          diagnostics.mark_first_visible_token(elapsed_ms(upstream_started_at))
        content_parts.append(tail)
      response_body = {
        'id': request_id,
        'object': 'chat.completion',
        'created': int(time.time()),
        'model': settings.model_name,
        'choices': [
          {
            'index': 0,
            'message': {'role': 'assistant', 'content': ''.join(content_parts)},
            'finish_reason': finish_reason,
          },
        ],
        'usage': {
          'prompt_tokens': prompt_tokens,
          'completion_tokens': completion_tokens,
          'total_tokens': prompt_tokens + completion_tokens,
        },
      }
      log_request(request_id, settings.model_name, False, 200, started_at, first_token_ms, prompt_tokens, completion_tokens, finish_reason, False, '', diagnostics)
      return JSONResponse(response_body)
    except HTTPException:
      raise
    except Exception as exc:
      log_request(request_id, settings.model_name, False, 500, started_at, first_token_ms, prompt_tokens, completion_tokens, finish_reason, False, 'gateway_error', diagnostics)
      raise openai_error('Model gateway request failed', 500, 'internal_error') from exc

  return app


async def require_api_key(request: Request, authorization: str | None = Header(default=None)) -> None:
  settings: Settings = request.app.state.settings
  if not settings.api_key:
    return
  prefix = 'Bearer '
  supplied = authorization[len(prefix):] if authorization and authorization.startswith(prefix) else ''
  if not supplied or not hmac.compare_digest(supplied, settings.api_key):
    raise openai_error('Unauthorized', 401, 'authentication_error')


def build_ollama_payload(chat_request: ChatCompletionRequest, settings: Settings) -> dict[str, Any]:
  max_tokens = settings.max_output_tokens
  if chat_request.max_tokens is not None:
    max_tokens = min(chat_request.max_tokens, settings.max_output_tokens)
  options: dict[str, Any] = {
    'temperature': chat_request.temperature if chat_request.temperature is not None else settings.default_temperature,
    'num_predict': max_tokens,
  }
  if chat_request.top_p is not None:
    options['top_p'] = chat_request.top_p
  if chat_request.stop:
    options['stop'] = chat_request.stop

  payload: dict[str, Any] = {
    'model': settings.model_name,
    'messages': [message.model_dump() for message in chat_request.messages],
    'stream': True,
    'think': False,
    'keep_alive': ollama_keep_alive(settings.keep_alive),
    'options': options,
  }
  if chat_request.response_format and chat_request.response_format.get('type') == 'json_object':
    payload['format'] = 'json'
  return payload


def extract_ollama_content(payload: dict[str, Any]) -> str:
  message = payload.get('message')
  if isinstance(message, dict):
    content = message.get('content')
    return content if isinstance(content, str) else ''
  return ''


def map_finish_reason(done_reason: Any) -> str:
  if done_reason in {'length', 'stop'}:
    return str(done_reason)
  return 'stop'


def chunk_payload(request_id: str, model: str, delta: dict[str, str], finish_reason: str | None) -> dict[str, Any]:
  return {
    'id': request_id,
    'object': 'chat.completion.chunk',
    'created': int(time.time()),
    'model': model,
    'choices': [{'index': 0, 'delta': delta, 'finish_reason': finish_reason}],
  }


def error_payload(message: str, code: str) -> dict[str, Any]:
  return {'error': {'message': message, 'type': code, 'code': code}}


def sse_data(payload: dict[str, Any]) -> str:
  return f"data: {json.dumps(payload, ensure_ascii=False, separators=(',', ':'))}\n\n"


def openai_error(message: str, status_code: int, error_type: str, param: str | None = None, code: str | None = None) -> HTTPException:
  return HTTPException(
    status_code=status_code,
    detail={'error': {'message': message, 'type': error_type, 'param': param, 'code': code or error_type}},
  )


def elapsed_ms(started_at: float) -> int:
  return int((time.perf_counter() - started_at) * 1000)


def log_request(
  request_id: str,
  model: str,
  stream: bool,
  http_status: int,
  started_at: float,
  first_token_ms: int | None,
  prompt_tokens: int,
  completion_tokens: int,
  finish_reason: str,
  client_disconnected: bool,
  error_type: str,
  diagnostics: OllamaDiagnostics | None = None,
) -> None:
  metrics = diagnostics or OllamaDiagnostics()
  logger.info(
    'requestId=%s model=%s stream=%s HTTPStatus=%s firstTokenMs=%s totalDurationMs=%s promptTokenCount=%s completionTokenCount=%s finishReason=%s clientDisconnected=%s errorType=%s firstUpstreamChunkMs=%s firstVisibleTokenMs=%s ollamaLoadMs=%s ollamaPromptEvalMs=%s ollamaEvalMs=%s ollamaTotalMs=%s promptEvalCount=%s evalCount=%s promptTokensPerSecond=%s completionTokensPerSecond=%s thinkingChunkCount=%s thinkingCharsDropped=%s reasoningFieldCount=%s',
    request_id,
    model,
    str(stream).lower(),
    http_status,
    first_token_ms if first_token_ms is not None else 'N/A',
    elapsed_ms(started_at),
    prompt_tokens,
    completion_tokens,
    finish_reason,
    str(client_disconnected).lower(),
    error_type or 'none',
    metric_value(metrics.first_upstream_chunk_ms),
    metric_value(metrics.first_visible_token_ms),
    metric_value(metrics.ollama_load_ms),
    metric_value(metrics.ollama_prompt_eval_ms),
    metric_value(metrics.ollama_eval_ms),
    metric_value(metrics.ollama_total_ms),
    metrics.prompt_eval_count,
    metrics.eval_count,
    metric_value(metrics.prompt_tokens_per_second),
    metric_value(metrics.completion_tokens_per_second),
    metrics.thinking_chunk_count,
    metrics.thinking_chars_dropped,
    metrics.reasoning_field_count,
  )


def metric_value(value: int | float | None) -> int | float | str:
  return value if value is not None else 'N/A'


async def model_residency_loop(app: FastAPI) -> None:
  settings: Settings = app.state.settings
  retry_count = 0
  while True:
    started_at = time.perf_counter()
    reachable, loaded, permanent = await get_model_loaded_state(app)
    log_model_event(
      event='model_residency_checked',
      model=settings.model_name,
      started_at=started_at,
      loaded=loaded,
      ollama_reachable=reachable,
      retry_count=retry_count,
    )
    needs_residency_refresh = loaded and ollama_keep_alive(settings.keep_alive) == -1 and not permanent
    if loaded and not needs_residency_refresh:
      retry_count = 0
      await asyncio.sleep(settings.residency_check_interval_seconds)
      continue

    preload_ok = await preload_model(app, retry_count=retry_count)
    if preload_ok:
      retry_count = 0
      await asyncio.sleep(settings.residency_check_interval_seconds)
      continue

    retry_count += 1
    await asyncio.sleep(preload_retry_delay(settings, retry_count))


def preload_retry_delay(settings: Settings, retry_count: int) -> float:
  exponent = min(max(retry_count - 1, 0), 4)
  return min(settings.preload_retry_interval_seconds * (2**exponent), settings.preload_max_retry_interval_seconds)


async def get_model_available(app: FastAPI) -> tuple[bool, bool]:
  settings: Settings = app.state.settings
  try:
    response = await app.state.ollama_client.get('/api/tags')
    response.raise_for_status()
    return True, model_list_contains(response.json(), settings.model_name)
  except Exception:
    return False, False


async def get_model_loaded(app: FastAPI) -> tuple[bool, bool]:
  reachable, loaded, _permanent = await get_model_loaded_state(app)
  return reachable, loaded


async def get_model_loaded_state(app: FastAPI) -> tuple[bool, bool, bool]:
  settings: Settings = app.state.settings
  try:
    response = await app.state.ollama_client.get('/api/ps')
    response.raise_for_status()
    loaded, permanent = model_list_loaded_state(response.json(), settings.model_name)
    return True, loaded, permanent
  except Exception:
    return False, False, False


def model_list_contains(payload: dict[str, Any], model_name: str) -> bool:
  loaded, _permanent = model_list_loaded_state(payload, model_name)
  return loaded


def model_list_loaded_state(payload: dict[str, Any], model_name: str) -> tuple[bool, bool]:
  models = payload.get('models', [])
  if not isinstance(models, list):
    return False, False
  for model in models:
    if not isinstance(model, dict):
      continue
    if model.get('name') == model_name or model.get('model') == model_name:
      return True, model_has_permanent_residency(model)
  return False, False


def model_has_permanent_residency(model: dict[str, Any]) -> bool:
  expires_at = model.get('expires_at')
  if not isinstance(expires_at, str) or len(expires_at) < 4:
    return True
  year_text = expires_at[:4]
  if not year_text.isdigit():
    return True
  return int(year_text) >= 2100


async def preload_model(app: FastAPI, retry_count: int = 0) -> bool:
  settings: Settings = app.state.settings
  lock = get_preload_lock(app)
  if lock.locked():
    log_model_event(
      event='model_preload_skipped',
      model=settings.model_name,
      started_at=time.perf_counter(),
      loaded=False,
      ollama_reachable=True,
      retry_count=retry_count,
      error_type='preload_in_progress',
    )
    return False

  payload = {
    'model': settings.model_name,
    'messages': [{'role': 'user', 'content': 'OK'}],
    'stream': True,
    'think': False,
    'keep_alive': ollama_keep_alive(settings.keep_alive),
    'options': {'temperature': 0, 'num_predict': 1},
  }
  started_at = time.perf_counter()
  async with lock:
    try:
      async with app.state.ollama_client.stream('POST', '/api/chat', json=payload) as response:
        response.raise_for_status()
        async for _line in response.aiter_lines():
          pass
      log_model_event(
        event='model_preload_succeeded',
        model=settings.model_name,
        started_at=started_at,
        loaded=True,
        ollama_reachable=True,
        retry_count=retry_count,
      )
      return True
    except Exception as exc:
      log_model_event(
        event='model_preload_failed',
        model=settings.model_name,
        started_at=started_at,
        loaded=False,
        ollama_reachable=False,
        retry_count=retry_count,
        error_type=exc.__class__.__name__,
        level=logging.WARNING,
      )
      return False


async def warmup_model(app: FastAPI) -> None:
  await preload_model(app)


def get_preload_lock(app: FastAPI) -> asyncio.Lock:
  lock = getattr(app.state, 'preload_lock', None)
  if lock is None:
    lock = asyncio.Lock()
    app.state.preload_lock = lock
  return lock


def ollama_keep_alive(value: str) -> str | int:
  stripped = value.strip()
  if stripped == '-1':
    return -1
  return stripped


def log_model_event(
  event: str,
  model: str,
  started_at: float,
  loaded: bool,
  ollama_reachable: bool,
  retry_count: int,
  error_type: str = '',
  level: int = logging.INFO,
) -> None:
  logger.log(
    level,
    'event=%s model=%s durationMs=%s loaded=%s ollamaReachable=%s retryCount=%s errorType=%s',
    event,
    model,
    elapsed_ms(started_at),
    str(loaded).lower(),
    str(ollama_reachable).lower(),
    retry_count,
    error_type or 'none',
  )


app = create_app()

from __future__ import annotations

import json
import os
import sys
import time
from pathlib import Path
from typing import Any

import httpx


sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.diagnostics import OllamaDiagnostics  # noqa: E402
from app.filtering import StreamingThoughtFilter  # noqa: E402


GATEWAY_BASE_URL = os.getenv('MODEL_GATEWAY_BASE_URL', 'http://127.0.0.1:11435').rstrip('/')
OLLAMA_BASE_URL = os.getenv('OLLAMA_BASE_URL', 'http://127.0.0.1:11434').rstrip('/')
MODEL_NAME = os.getenv('MODEL_NAME', 'qwen3:8b')
KEEP_ALIVE = os.getenv('MODEL_KEEP_ALIVE', '-1')
API_KEY = os.getenv('MODEL_GATEWAY_API_KEY', '')
TARGET_INPUT_SIZES = (64, 256, 512, 768, 1024)
NUM_CTX_VALUES = (2048, 4096)


def auth_headers() -> dict[str, str]:
  headers = {'Content-Type': 'application/json'}
  if API_KEY:
    headers['Authorization'] = 'Bearer ' + API_KEY
  return headers


def stream_gateway(client: httpx.Client, question: str) -> dict[str, Any]:
  started = time.perf_counter()
  first_token_ms: int | None = None
  output: list[str] = []
  with client.stream(
    'POST',
    f'{GATEWAY_BASE_URL}/v1/chat/completions',
    headers=auth_headers(),
    json={'model': MODEL_NAME, 'stream': True, 'messages': [{'role': 'user', 'content': question}], 'max_tokens': 128},
    timeout=180,
  ) as response:
    response.raise_for_status()
    for line in response.iter_lines():
      if not line.startswith('data: '):
        continue
      data = line[len('data: '):]
      if data == '[DONE]':
        break
      payload = json.loads(data)
      content = payload.get('choices', [{}])[0].get('delta', {}).get('content')
      if content:
        if first_token_ms is None:
          first_token_ms = elapsed_ms(started)
        output.append(content)
  total_duration_ms = elapsed_ms(started)
  text = ''.join(output)
  if '<think>' in text or '</think>' in text:
    raise RuntimeError('gateway output leaked <think> tags')
  return {'firstTokenMs': first_token_ms, 'totalDurationMs': total_duration_ms, 'outputChars': len(text)}


def stream_ollama_direct(client: httpx.Client, question: str, num_predict: int = 128, num_ctx: int | None = None) -> dict[str, Any]:
  started = time.perf_counter()
  upstream_started = time.perf_counter()
  first_token_ms: int | None = None
  output: list[str] = []
  thought_filter = StreamingThoughtFilter()
  diagnostics = OllamaDiagnostics()
  options: dict[str, Any] = {'temperature': 0.2, 'num_predict': num_predict}
  if num_ctx is not None:
    options['num_ctx'] = num_ctx

  with client.stream(
    'POST',
    f'{OLLAMA_BASE_URL}/api/chat',
    json={
      'model': MODEL_NAME,
      'stream': True,
      'think': False,
      'keep_alive': ollama_keep_alive(KEEP_ALIVE),
      'messages': [{'role': 'user', 'content': question}],
      'options': options,
    },
    timeout=240,
  ) as response:
    response.raise_for_status()
    for line in response.iter_lines():
      if not line:
        continue
      diagnostics.mark_first_upstream_chunk(elapsed_ms(upstream_started))
      payload = json.loads(line)
      diagnostics.observe_payload(payload)
      content = payload.get('message', {}).get('content') or ''
      before_drop_chunks = thought_filter.thinking_chunk_count
      before_drop_chars = thought_filter.thinking_chars_dropped
      clean = thought_filter.feed(content)
      diagnostics.observe_thinking_drop(
        thought_filter.thinking_chunk_count - before_drop_chunks,
        thought_filter.thinking_chars_dropped - before_drop_chars,
      )
      if clean:
        if first_token_ms is None:
          first_token_ms = elapsed_ms(started)
          diagnostics.mark_first_visible_token(elapsed_ms(upstream_started))
        output.append(clean)
      if payload.get('done'):
        break

  before_drop_chunks = thought_filter.thinking_chunk_count
  before_drop_chars = thought_filter.thinking_chars_dropped
  tail = thought_filter.flush()
  diagnostics.observe_thinking_drop(
    thought_filter.thinking_chunk_count - before_drop_chunks,
    thought_filter.thinking_chars_dropped - before_drop_chars,
  )
  if tail:
    if first_token_ms is None:
      first_token_ms = elapsed_ms(started)
      diagnostics.mark_first_visible_token(elapsed_ms(upstream_started))
    output.append(tail)

  result = diagnostics_to_dict(diagnostics)
  result.update({'firstTokenMs': first_token_ms, 'totalDurationMs': elapsed_ms(started), 'outputChars': len(''.join(output))})
  return result


def run_long_prompt_benchmarks(client: httpx.Client) -> list[dict[str, Any]]:
  rows: list[dict[str, Any]] = []
  for num_ctx in NUM_CTX_VALUES:
    for target_size in TARGET_INPUT_SIZES:
      prompt = synthetic_prompt(target_size)
      metrics = stream_ollama_direct(client, prompt, num_predict=64, num_ctx=num_ctx)
      rows.append(
        {
          'targetInputTokens': target_size,
          'promptEvalCount': metrics['promptEvalCount'],
          'num_ctx': num_ctx,
          'firstUpstreamChunkMs': metrics['firstUpstreamChunkMs'],
          'firstVisibleTokenMs': metrics['firstVisibleTokenMs'],
          'ollamaLoadMs': metrics['ollamaLoadMs'],
          'ollamaPromptEvalMs': metrics['ollamaPromptEvalMs'],
          'ollamaEvalMs': metrics['ollamaEvalMs'],
          'totalDurationMs': metrics['totalDurationMs'],
          'ollamaTotalMs': metrics['ollamaTotalMs'],
          'thinkingChunkCount': metrics['thinkingChunkCount'],
          'thinkingCharsDropped': metrics['thinkingCharsDropped'],
          'reasoningFieldCount': metrics['reasoningFieldCount'],
          'completionTokensPerSecond': metrics['completionTokensPerSecond'],
        },
      )
  return rows


def synthetic_prompt(target_tokens: int) -> str:
  terms = [
    'synthetic',
    'allocation',
    'risk',
    'return',
    'liquidity',
    'diversification',
    'duration',
    'volatility',
    'rebalance',
    'scenario',
  ]
  words = [terms[index % len(terms)] for index in range(target_tokens)]
  return (
    'Use only this non-sensitive synthetic benchmark text. '
    'Summarize the signal in one short paragraph. '
    + ' '.join(words)
  )


def diagnostics_to_dict(diagnostics: OllamaDiagnostics) -> dict[str, Any]:
  return {
    'firstUpstreamChunkMs': diagnostics.first_upstream_chunk_ms,
    'firstVisibleTokenMs': diagnostics.first_visible_token_ms,
    'ollamaLoadMs': diagnostics.ollama_load_ms,
    'ollamaPromptEvalMs': diagnostics.ollama_prompt_eval_ms,
    'ollamaEvalMs': diagnostics.ollama_eval_ms,
    'ollamaTotalMs': diagnostics.ollama_total_ms,
    'promptEvalCount': diagnostics.prompt_eval_count,
    'evalCount': diagnostics.eval_count,
    'promptTokensPerSecond': diagnostics.prompt_tokens_per_second,
    'completionTokensPerSecond': diagnostics.completion_tokens_per_second,
    'thinkingChunkCount': diagnostics.thinking_chunk_count,
    'thinkingCharsDropped': diagnostics.thinking_chars_dropped,
    'reasoningFieldCount': diagnostics.reasoning_field_count,
  }


def elapsed_ms(started: float) -> int:
  return int((time.perf_counter() - started) * 1000)


def parse_json_body(response: httpx.Response) -> Any:
  try:
    return response.json()
  except ValueError:
    return None


def ollama_keep_alive(value: str) -> str | int:
  stripped = value.strip()
  if stripped == '-1':
    return -1
  return stripped


def main() -> int:
  question = '用一句话说明资产配置的作用。'
  with httpx.Client(trust_env=False) as client:
    health = client.get(f'{GATEWAY_BASE_URL}/health', timeout=10)
    health_body = parse_json_body(health)
    if health.status_code != 200:
      print(json.dumps({'status': 'failed', 'step': 'health', 'httpStatus': health.status_code, 'body': health_body or health.text}, ensure_ascii=False))
      return 2

    warmup = client.post(
      f'{GATEWAY_BASE_URL}/v1/chat/completions',
      headers=auth_headers(),
      json={'model': MODEL_NAME, 'stream': False, 'messages': [{'role': 'user', 'content': '仅回复 OK'}], 'max_tokens': 16},
      timeout=180,
    )
    if warmup.status_code != 200:
      print(json.dumps({'status': 'failed', 'step': 'warmup', 'httpStatus': warmup.status_code, 'body': warmup.text}, ensure_ascii=False))
      return 2

    gateway = stream_gateway(client, question)
    direct = stream_ollama_direct(client, question)
    extra = None
    if gateway['firstTokenMs'] is not None and direct['firstTokenMs'] is not None:
      extra = gateway['firstTokenMs'] - direct['firstTokenMs']

    long_prompt_benchmarks = run_long_prompt_benchmarks(client)

    result = {
      'status': 'ok',
      'model': MODEL_NAME,
      'modelLoaded': health_body.get('modelLoaded') if isinstance(health_body, dict) else None,
      'gateway': gateway,
      'directOllama': direct,
      'gatewayExtraFirstTokenMs': extra,
      'longPromptBenchmarks': long_prompt_benchmarks,
      'targets': {'firstTokenMs': 5000, 'totalDurationMs': 20000, 'extraFirstTokenMs': 500},
    }
    print(json.dumps(result, ensure_ascii=False, indent=2))
    if gateway['firstTokenMs'] is None or gateway['firstTokenMs'] > 5000 or gateway['totalDurationMs'] > 20000:
      return 3
    return 0


if __name__ == '__main__':
  sys.exit(main())

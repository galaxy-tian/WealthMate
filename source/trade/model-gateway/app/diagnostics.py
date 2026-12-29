from __future__ import annotations

from dataclasses import dataclass
from typing import Any


REASONING_FIELD_NAMES = ('thinking', 'reasoning', 'reasoning_content', 'thought')


def duration_ns_to_ms(value: Any) -> int | None:
  if value is None:
    return None
  try:
    duration_ns = int(value)
  except (TypeError, ValueError):
    return None
  if duration_ns < 0:
    return None
  return int(duration_ns / 1_000_000)


def tokens_per_second(count: int | None, duration_ns: Any) -> float | None:
  if not count:
    return None
  try:
    duration = int(duration_ns)
  except (TypeError, ValueError):
    return None
  if duration <= 0:
    return None
  return round(count / (duration / 1_000_000_000), 2)


def safe_int(value: Any) -> int:
  try:
    return int(value)
  except (TypeError, ValueError):
    return 0


@dataclass
class OllamaDiagnostics:
  first_upstream_chunk_ms: int | None = None
  first_visible_token_ms: int | None = None
  ollama_load_ms: int | None = None
  ollama_prompt_eval_ms: int | None = None
  ollama_eval_ms: int | None = None
  ollama_total_ms: int | None = None
  prompt_eval_count: int = 0
  eval_count: int = 0
  prompt_tokens_per_second: float | None = None
  completion_tokens_per_second: float | None = None
  thinking_chunk_count: int = 0
  thinking_chars_dropped: int = 0
  reasoning_field_count: int = 0

  def mark_first_upstream_chunk(self, elapsed_ms: int) -> None:
    if self.first_upstream_chunk_ms is None:
      self.first_upstream_chunk_ms = elapsed_ms

  def mark_first_visible_token(self, elapsed_ms: int) -> None:
    if self.first_visible_token_ms is None:
      self.first_visible_token_ms = elapsed_ms

  def observe_payload(self, payload: dict[str, Any]) -> None:
    self._observe_reasoning_fields(payload)
    message = payload.get('message')
    if isinstance(message, dict):
      self._observe_reasoning_fields(message)

    if 'load_duration' in payload:
      self.ollama_load_ms = duration_ns_to_ms(payload.get('load_duration'))
    if 'prompt_eval_duration' in payload:
      self.ollama_prompt_eval_ms = duration_ns_to_ms(payload.get('prompt_eval_duration'))
    if 'eval_duration' in payload:
      self.ollama_eval_ms = duration_ns_to_ms(payload.get('eval_duration'))
    if 'total_duration' in payload:
      self.ollama_total_ms = duration_ns_to_ms(payload.get('total_duration'))
    if 'prompt_eval_count' in payload:
      self.prompt_eval_count = safe_int(payload.get('prompt_eval_count'))
    if 'eval_count' in payload:
      self.eval_count = safe_int(payload.get('eval_count'))

    self.prompt_tokens_per_second = tokens_per_second(self.prompt_eval_count, payload.get('prompt_eval_duration'))
    self.completion_tokens_per_second = tokens_per_second(self.eval_count, payload.get('eval_duration'))

  def observe_thinking_drop(self, chunk_count: int, char_count: int) -> None:
    self.thinking_chunk_count += chunk_count
    self.thinking_chars_dropped += char_count

  def _observe_reasoning_fields(self, payload: dict[str, Any]) -> None:
    fields_seen = 0
    chars_seen = 0
    for field_name in REASONING_FIELD_NAMES:
      value = payload.get(field_name)
      if value is None:
        continue
      fields_seen += 1
      chars_seen += value_length(value)
    if fields_seen:
      self.reasoning_field_count += fields_seen
      self.thinking_chunk_count += 1
      self.thinking_chars_dropped += chars_seen


def value_length(value: Any) -> int:
  if isinstance(value, str):
    return len(value)
  if isinstance(value, bytes):
    return len(value)
  if isinstance(value, list | tuple | set):
    return sum(value_length(item) for item in value)
  if isinstance(value, dict):
    return sum(value_length(item) for item in value.values())
  return len(str(value))

from __future__ import annotations

import logging
import os
from dataclasses import dataclass


def _bool_env(name: str, default: bool) -> bool:
  value = os.getenv(name)
  if value is None:
    return default
  return value.strip().lower() in {'1', 'true', 'yes', 'on'}


def _float_env(name: str, default: float) -> float:
  value = os.getenv(name)
  if value is None or not value.strip():
    return default
  try:
    return float(value)
  except ValueError:
    return default


def _int_env(name: str, default: int) -> int:
  value = os.getenv(name)
  if value is None or not value.strip():
    return default
  try:
    return int(value)
  except ValueError:
    return default


@dataclass(frozen=True)
class Settings:
  ollama_base_url: str = 'http://host.docker.internal:11434'
  model_name: str = 'qwen3:8b'
  keep_alive: str = '-1'
  default_temperature: float = 0.2
  max_output_tokens: int = 2048
  log_level: str = 'INFO'
  api_key: str = ''
  warmup_enabled: bool = True
  request_timeout_seconds: float = 120.0
  residency_check_interval_seconds: float = 60.0
  preload_retry_interval_seconds: float = 5.0
  preload_max_retry_interval_seconds: float = 60.0

  @classmethod
  def from_env(cls) -> 'Settings':
    return cls(
      ollama_base_url=os.getenv('OLLAMA_BASE_URL', cls.ollama_base_url).rstrip('/'),
      model_name=os.getenv('MODEL_NAME', cls.model_name),
      keep_alive=os.getenv('MODEL_KEEP_ALIVE', cls.keep_alive),
      default_temperature=_float_env('MODEL_DEFAULT_TEMPERATURE', cls.default_temperature),
      max_output_tokens=max(_int_env('MODEL_MAX_OUTPUT_TOKENS', cls.max_output_tokens), 1),
      log_level=os.getenv('MODEL_GATEWAY_LOG_LEVEL', cls.log_level),
      api_key=os.getenv('MODEL_GATEWAY_API_KEY', cls.api_key),
      warmup_enabled=_bool_env('MODEL_GATEWAY_WARMUP_ENABLED', cls.warmup_enabled),
      residency_check_interval_seconds=max(_float_env('MODEL_RESIDENCY_CHECK_INTERVAL_SECONDS', cls.residency_check_interval_seconds), 1.0),
      preload_retry_interval_seconds=max(_float_env('MODEL_PRELOAD_RETRY_INTERVAL_SECONDS', cls.preload_retry_interval_seconds), 1.0),
      preload_max_retry_interval_seconds=max(_float_env('MODEL_PRELOAD_MAX_RETRY_INTERVAL_SECONDS', cls.preload_max_retry_interval_seconds), 1.0),
    )


def configure_logging(settings: Settings) -> None:
  level = getattr(logging, settings.log_level.upper(), logging.INFO)
  logging.basicConfig(level=level, format='%(asctime)s %(levelname)s %(name)s %(message)s')

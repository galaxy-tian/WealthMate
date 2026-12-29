from __future__ import annotations

from typing import Any, Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator


class ChatMessage(BaseModel):
  role: Literal['system', 'user', 'assistant']
  content: str


class ChatCompletionRequest(BaseModel):
  model_config = ConfigDict(extra='allow')

  model: str
  messages: list[ChatMessage] = Field(min_length=1)
  stream: bool = False
  temperature: float | None = None
  top_p: float | None = None
  max_tokens: int | None = None
  stop: str | list[str] | None = None
  user: str | None = None
  response_format: dict[str, Any] | None = None

  @field_validator('max_tokens')
  @classmethod
  def validate_max_tokens(cls, value: int | None) -> int | None:
    if value is not None and value < 1:
      raise ValueError('max_tokens must be greater than 0')
    return value

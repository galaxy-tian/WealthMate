from __future__ import annotations


class StreamingThoughtFilter:
  """Stateful filter for <think>...</think> content split across chunks."""

  _start = '<think>'
  _end = '</think>'

  def __init__(self) -> None:
    self._buffer = ''
    self._inside_think = False
    self.thinking_chunk_count = 0
    self.thinking_chars_dropped = 0

  def feed(self, text: str | None) -> str:
    if not text:
      return ''
    self._buffer += text
    output: list[str] = []
    dropped_this_chunk = 0

    while self._buffer:
      lower = self._buffer.lower()
      if self._inside_think:
        end_index = lower.find(self._end)
        if end_index < 0:
          keep = min(len(self._end) - 1, len(self._buffer))
          dropped_this_chunk += len(self._buffer) - keep
          self._buffer = self._buffer[-keep:] if keep else ''
          self._record_drop(dropped_this_chunk)
          return ''.join(output)
        dropped_this_chunk += end_index
        self._buffer = self._buffer[end_index + len(self._end):]
        self._inside_think = False
        continue

      start_index = lower.find(self._start)
      stray_end_index = lower.find(self._end)
      if stray_end_index >= 0 and (start_index < 0 or stray_end_index < start_index):
        output.append(self._buffer[:stray_end_index])
        self._buffer = self._buffer[stray_end_index + len(self._end):]
        continue
      if start_index >= 0:
        output.append(self._buffer[:start_index])
        self._buffer = self._buffer[start_index + len(self._start):]
        self._inside_think = True
        continue

      keep = self._partial_start_suffix_length(self._buffer)
      if keep:
        output.append(self._buffer[:-keep])
        self._buffer = self._buffer[-keep:]
      else:
        output.append(self._buffer)
        self._buffer = ''
      break

    self._record_drop(dropped_this_chunk)
    return ''.join(output)

  def flush(self) -> str:
    if self._inside_think:
      self._record_drop(len(self._buffer))
      self._buffer = ''
      self._inside_think = False
      return ''
    output = self._buffer
    self._buffer = ''
    return output

  def _partial_start_suffix_length(self, text: str) -> int:
    lower = text.lower()
    max_len = min(len(self._start) - 1, len(lower))
    for size in range(max_len, 0, -1):
      if self._start.startswith(lower[-size:]):
        return size
    return 0

  def _record_drop(self, char_count: int) -> None:
    if char_count <= 0:
      return
    self.thinking_chunk_count += 1
    self.thinking_chars_dropped += char_count

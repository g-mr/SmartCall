"""Keep ordinary speech streaming; defer actual Markdown to the SDK parser."""

import re
from collections.abc import AsyncIterable

from livekit.agents.voice.transcription.filters import filter_markdown


# Once markup is encountered, let the pinned SDK handle split delimiters, links,
# code blocks and line markers. Before that point plain Chinese needs no lookahead.
_MARKER = re.compile(r"[*_`~\[#!>+\-]|(?m:^[^\S\r\n])")


async def streaming_markdown(text: AsyncIterable[str]) -> AsyncIterable[str]:
    iterator = text.__aiter__()
    previous = ""
    async for chunk in iterator:
        if not chunk:
            continue
        marker = _MARKER.search(chunk)
        plain = chunk if marker is None else chunk[:marker.start()]
        if plain:
            yield plain
            previous = plain[-1]
        if marker is None:
            continue

        # Preserve the preceding character for emphasis word boundaries. A safe
        # prefix prevents the middle of a line being mistaken for a new heading
        # or list. It is removed from the parser output before anything is spoken.
        prefix = "x" + previous if previous and previous != "\n" else ""

        async def remaining() -> AsyncIterable[str]:
            yield prefix + chunk[marker.start():]
            async for tail in iterator:
                yield tail

        skip = len(prefix)
        async for filtered in filter_markdown(remaining()):
            count = min(skip, len(filtered))
            skip -= count
            filtered = filtered[count:]
            if filtered:
                yield filtered
        return


PHONE_TTS_TEXT_TRANSFORMS = (streaming_markdown, "filter_emoji")

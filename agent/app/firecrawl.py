"""Minimal Firecrawl v2 adapter isolated from PolicyMind task orchestration."""

from collections.abc import Sequence
from dataclasses import dataclass
from typing import Any

import httpx


@dataclass(frozen=True)
class SearchResult:
    url: str
    title: str | None
    markdown: str | None
    description: str | None
    metadata: dict[str, Any]


class FirecrawlClient:
    def __init__(self, api_key: str, base_url: str = "https://api.firecrawl.dev") -> None:
        self._api_key = api_key
        self._base_url = base_url.rstrip("/")

    async def search(
        self, query: str, limit: int, include_domains: Sequence[str] = (), tbs: str | None = None
    ) -> list[SearchResult]:
        payload: dict[str, Any] = {
            "query": query,
            "limit": limit,
            "sources": ["web"],
            "ignoreInvalidURLs": True,
            "scrapeOptions": {"formats": [{"type": "markdown"}], "onlyMainContent": True},
        }
        if include_domains:
            payload["includeDomains"] = list(include_domains)
        if tbs:
            payload["tbs"] = tbs
        async with httpx.AsyncClient(timeout=70.0) as client:
            response = await client.post(
                f"{self._base_url}/v2/search",
                headers={"Authorization": f"Bearer {self._api_key}"},
                json=payload,
            )
            response.raise_for_status()
        body = response.json()
        if not body.get("success", False):
            raise RuntimeError(f"Firecrawl search failed: {body.get('error', 'unknown error')}")
        rows = body.get("data", {}).get("web", [])
        return [
            SearchResult(
                url=row["url"],
                title=row.get("title"),
                markdown=row.get("markdown"),
                description=row.get("description"),
                metadata=row.get("metadata") or {},
            )
            for row in rows
            if row.get("url")
        ]

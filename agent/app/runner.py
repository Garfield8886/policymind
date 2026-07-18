"""One-shot task runner. A scheduler can invoke this safely because ingestion is idempotent."""

import json
from typing import Any
from urllib.parse import urlparse

import httpx

from app.config import settings
from app.firecrawl import FirecrawlClient
from app.main import ingest_candidate


async def fetch_enabled_tasks() -> list[dict[str, Any]]:
    async with httpx.AsyncClient(base_url=settings.api_base_url, timeout=20.0) as client:
        response = await client.get("/internal/v1/tasks")
        response.raise_for_status()
        return response.json()


async def run_task(task: dict[str, Any]) -> dict[str, int]:
    if settings.firecrawl_api_key is None:
        raise RuntimeError("FIRECRAWL_API_KEY is required to run collection")
    firecrawl = FirecrawlClient(settings.firecrawl_api_key.get_secret_value())
    summary = {"tasks": 1, "discovered": 0, "created": 0, "duplicates": 0}
    for source in task["sources"]:
        domain = source.get("searchDomain") or urlparse(source["baseUrl"]).hostname
        for keyword in task["keywords"]:
            results = await firecrawl.search(
                keyword["phrase"], int(task["resultLimit"]), [domain] if domain else [], tbs="qdr:m"
            )
            for result in results:
                summary["discovered"] += 1
                saved = await ingest_candidate({
                    "sourceId": source["id"],
                    "keywordId": keyword["id"],
                    "canonicalUrl": result.url,
                    "title": result.title,
                    "contentText": result.markdown or result.description,
                    "contentMarkdown": result.markdown,
                    "metadata": json.dumps({"firecrawl": result.metadata, "taskId": task["id"], "keywordId": keyword["id"]}),
                })
                if saved["status"] == "CREATED":
                    summary["created"] += 1
                else:
                    summary["duplicates"] += 1
    return summary


async def run_enabled_tasks() -> dict[str, int]:
    tasks = await fetch_enabled_tasks()
    summary = {"tasks": len(tasks), "discovered": 0, "created": 0, "duplicates": 0}
    for task in tasks:
        result = await run_task(task)
        for key in ("discovered", "created", "duplicates"):
            summary[key] += result[key]
    return summary

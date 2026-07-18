"""Entrypoint for the scheduled collection worker.

Scheduling and Firecrawl transport deliberately remain separate from task logic so
the provider adapter can evolve without changing the persistent task model.
"""

import argparse
import asyncio
from collections.abc import Mapping
from datetime import datetime
import httpx
from zoneinfo import ZoneInfo

from app.config import settings


async def ingest_candidate(candidate: Mapping[str, object]) -> dict[str, object]:
    """Submit a normalized candidate to the API's idempotent ingestion endpoint."""
    required = {"canonicalUrl"}
    missing = required - candidate.keys()
    if missing:
        raise ValueError(f"candidate missing fields: {', '.join(sorted(missing))}")
    async with httpx.AsyncClient(base_url=settings.api_base_url, timeout=20.0) as client:
        response = await client.post("/internal/v1/articles", json=dict(candidate))
        response.raise_for_status()
        return response.json()


def main() -> None:
    parser = argparse.ArgumentParser(description="PolicyMind collection agent")
    parser.add_argument("--once", action="store_true", help="run all enabled collection tasks once")
    parser.add_argument("--daemon", action="store_true", help="run scheduled and user-requested tasks continuously")
    args = parser.parse_args()
    if args.once:
        from app.runner import run_enabled_tasks
        print(asyncio.run(run_enabled_tasks()))
    elif args.daemon:
        print(asyncio.run(run_daemon()))
    else:
        configured = settings.firecrawl_api_key is not None
        print(f"PolicyMind agent ready; Firecrawl configured: {configured}. Use --once to collect.")


def scheduled_now(task: Mapping[str, object], seen: set[str]) -> bool:
    """Support the V1 daily six-field cron format: 0 minute hour * * ?."""
    try:
        second, minute, hour, *_ = str(task["cronExpression"]).split()
        now = datetime.now(ZoneInfo(str(task.get("timezone") or "Asia/Shanghai")))
        token = f"{task['id']}:{now.date()}:{hour}:{minute}"
        return second == "0" and now.hour == int(hour) and now.minute == int(minute) and token not in seen
    except (KeyError, ValueError):
        return False


async def run_daemon() -> str:
    from app.runner import fetch_enabled_tasks, run_task

    seen: set[str] = set()
    while True:
        try:
            tasks = await fetch_enabled_tasks()
            by_id = {int(task["id"]): task for task in tasks}
            for task in tasks:
                if scheduled_now(task, seen):
                    now = datetime.now(ZoneInfo(str(task.get("timezone") or "Asia/Shanghai")))
                    seen.add(f"{task['id']}:{now.date()}:{str(task['cronExpression']).split()[2]}:{str(task['cronExpression']).split()[1]}")
                    print(f"running scheduled task {task['id']}", flush=True)
                    await run_task(task)

            async with httpx.AsyncClient(base_url=settings.api_base_url, timeout=20.0) as client:
                queued = (await client.get("/internal/v1/tasks/run-requests")).json()
                for request in queued:
                    run_id, task_id = int(request["runId"]), int(request["taskId"])
                    claim = await client.post(f"/internal/v1/tasks/run-requests/{run_id}/claim")
                    if not claim.json().get("claimed"):
                        continue
                    try:
                        result = await run_task(by_id[task_id])
                        await client.post(f"/internal/v1/tasks/run-requests/{run_id}/complete", json={"status": "SUCCEEDED", **result})
                    except Exception as exc:
                        await client.post(f"/internal/v1/tasks/run-requests/{run_id}/complete", json={"status": "FAILED", "error": str(exc)[:1000]})
        except Exception as exc:
            print(f"scheduler check failed: {exc}", flush=True)
        await asyncio.sleep(15)


if __name__ == "__main__":
    main()

"""Explicit same-fixture local/cloud comparison. No automatic retries or real calls in CI."""
import argparse
import json
import time
import urllib.request
import urllib.error
from pathlib import Path

BASE = "http://127.0.0.1:8080/api/workbench/model-benchmark"
LOCAL = ("OLLAMA", "OLLAMA_REVIEW")
CLOUD = ("GPT", "CLAUDE", "GPT_CLAUDE_REVIEW")


def request(body=None):
    req = urllib.request.Request(BASE, data=None if body is None else json.dumps(body).encode(),
                                 headers={"Content-Type": "application/json"})
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    start = time.monotonic()
    try:
        with opener.open(req, timeout=200) as response:
            return {"http": response.status, "body": json.loads(response.read(200000)),
                    "seconds": round(time.monotonic() - start, 3)}
    except urllib.error.HTTPError as exc:
        return {"http": exc.code, "seconds": round(time.monotonic() - start, 3)}
    except Exception as exc:
        return {"http": None, "error": type(exc).__name__, "seconds": round(time.monotonic() - start, 3)}


def summarize(rows, arms, groups):
    by_key = {(r["group"], r["arm"]): r for r in rows}
    result = {}
    for arm in arms:
        scores = []
        stages = []
        within = []
        for group in groups:
            body = by_key.get((group, arm), {}).get("response", {}).get("body") or {}
            score = body.get("finalScore")
            stages.extend(body.get("stages") or [])
            pair = body.get("stages") or []
            if body.get("status") == "COMPLETE" and len(pair) == 2 and all(s.get("score") for s in pair):
                within.append(pair[1]["score"]["correct"] - pair[0]["score"]["correct"])
            if body.get("status") == "COMPLETE" and isinstance(score, dict):
                scores.append(score)
        expected = 3 * len(groups)
        result[arm] = {"expected": expected, "scored": sum(s["scored"] for s in scores),
                       "correct": sum(s["correct"] for s in scores),
                       "false_support": sum(s["falseSupport"] for s in scores)}
        item = result[arm]
        item["coverage"] = item["scored"] / expected if expected else None
        item["agreement_all"] = item["correct"] / expected if item["scored"] else None
        item["agreement_on_scored"] = item["correct"] / item["scored"] if item["scored"] else None
        item["reported_stages"] = len(stages)
        item["reported_elapsed_ms"] = sum(s["elapsedMs"] for s in stages) if stages else None
        for field in ("inputTokens", "outputTokens"):
            measured = [s[field] for s in stages if s.get(field) is not None]
            item[field + "_measured_stages"] = len(measured)
            item[field + "_sum"] = sum(measured) if measured else None
        item["within_review_groups"] = len(within)
        item["within_review_correct_delta"] = sum(within) if within else None
    pairs = {}
    for single, review in (("OLLAMA", "OLLAMA_REVIEW"), ("GPT", "GPT_CLAUDE_REVIEW"), ("CLAUDE", "GPT_CLAUDE_REVIEW")):
        if single not in arms or review not in arms:
            continue
        paired = []
        for group in groups:
            bodies = [(by_key.get((group, arm), {}).get("response", {}).get("body") or {}) for arm in (single, review)]
            if all(b.get("status") == "COMPLETE" and b.get("finalScore") for b in bodies):
                paired.append(bodies[1]["finalScore"]["correct"] - bodies[0]["finalScore"]["correct"])
        pairs[single + "_vs_" + review] = {"matched_groups": len(paired), "correct_delta": sum(paired) if paired else None}
    return {"arms": result, "paired": pairs,
            "notice": "Editorial fixed cases only. Failed/unattempted groups stay in expected denominator; paired delta uses complete matching groups only."}


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--out", required=True)
    p.add_argument("--group", action="append", required=True, help="Repeat for up to three fixed evidence card IDs")
    p.add_argument("--ack-local-transfer", action="store_true")
    p.add_argument("--cloud", action="store_true")
    p.add_argument("--ack-cloud-transfer-and-cost", action="store_true")
    a = p.parse_args()
    if not a.ack_local_transfer or a.cloud and not a.ack_cloud_transfer_and_cost:
        p.error("explicit local consent and separate cloud transfer/cost consent required")
    groups = list(dict.fromkeys(a.group))
    if not 1 <= len(groups) <= 3:
        p.error("choose 1..3 distinct groups")
    arms = LOCAL + (CLOUD if a.cloud else ())
    out = Path(a.out)
    out.mkdir(parents=True, exist_ok=False)
    setup = request()
    status = setup.get("body") or {}
    if setup.get("http") != 200 or not set(groups).issubset(status.get("groups", [])):
        (out / "setup.json").write_text(json.dumps(setup, ensure_ascii=False, indent=2), encoding="utf-8")
        raise SystemExit("Benchmark server or group unavailable; no model calls made.")
    rows = []
    for group in groups:
        for arm in arms:
            if arm.startswith("OLLAMA") and not status.get("localReady"):
                continue
            if arm in ("GPT", "GPT_CLAUDE_REVIEW") and not status.get("gptReady"):
                continue
            if arm in ("CLAUDE", "GPT_CLAUDE_REVIEW") and not status.get("claudeReady"):
                continue
            response = request({"group": group, "arm": arm, "consent": True,
                                "cloudConsent": a.cloud and a.ack_cloud_transfer_and_cost})
            rows.append({"group": group, "arm": arm, "response": response})
            (out / "observations.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding="utf-8")
            if response.get("http") in (429, None):
                # Stop all further calls after uncertain connection or exhausted budget.
                (out / "summary.json").write_text(json.dumps(summarize(rows, arms, groups), indent=2), encoding="utf-8")
                return
    (out / "observations.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding="utf-8")
    result = summarize(rows, arms, groups)
    (out / "summary.json").write_text(json.dumps(result, indent=2), encoding="utf-8")
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()

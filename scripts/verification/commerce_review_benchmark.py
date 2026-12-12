"""Opt-in benchmark for the local learning server. No learner code or API keys are sent."""
import argparse
import datetime as dt
import json
import pathlib
import statistics
import subprocess
import sys
import urllib.error
import urllib.request

ARMS = {"OLLAMA": (1, 0), "GPT": (0, 1), "CLAUDE": (0, 1),
        "OLLAMA_REVIEW": (2, 0), "GPT_CLAUDE_REVIEW": (0, 2), "ALL_REVIEW": (1, 2)}

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

def api(port, data=None):
    url = f"http://127.0.0.1:{port}/api/workbench/commerce-evolution/review-benchmark"
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    request = urllib.request.Request(url, data=None if data is None else json.dumps(data).encode(),
                                     headers={"Content-Type": "application/json"})
    with opener.open(request, timeout=300) as response:
        return json.loads(response.read(1000000))

def gpu_info():
    try:
        result = subprocess.run(["nvidia-smi", "--query-gpu=name,memory.total,driver_version",
                                 "--format=csv,noheader"], capture_output=True, text=True,
                                timeout=8, check=True)
        return result.stdout.strip()[:1000] or None
    except (OSError, subprocess.SubprocessError):
        return None

def summarize(rows):
    out = {}
    for arm in dict.fromkeys(x["arm"] for x in rows):
        attempts = [x for x in rows if x["arm"] == arm]
        complete = [x["report"] for x in attempts if x.get("report", {}).get("status") == "COMPLETE"]
        times = [sum(s["elapsedMs"] for s in r["stages"]) for r in complete]
        out[arm] = {"attempted": len(attempts), "complete": len(complete),
                    "correct": sum(r["correct"] for r in complete),
                    "scoredCases": sum(r["total"] for r in complete),
                    "medianCompleteStageMs": statistics.median(times) if times else None}
    return out

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--port", type=int, default=8080)
    p.add_argument("--arms", nargs="+", choices=ARMS, default=["OLLAMA"])
    p.add_argument("--repeat", type=int, choices=(1, 2, 3), default=1)
    p.add_argument("--execute", action="store_true", help="explicitly consume configured model budgets")
    p.add_argument("--allow-cloud", action="store_true", help="consent to paid external calls on public fixtures")
    p.add_argument("--output", type=pathlib.Path, default=pathlib.Path("target/commerce-review-benchmark.json"))
    args = p.parse_args()
    if not 1 <= args.port <= 65535 or len(set(args.arms)) != len(args.arms):
        p.error("valid port and unique arms required")
    local = sum(ARMS[a][0] for a in args.arms) * args.repeat
    cloud = sum(ARMS[a][1] for a in args.arms) * args.repeat
    print(f"Maximum calls: LOCAL={local}, CLOUD={cloud}; no retries")
    if not args.execute:
        print("Plan only. No network calls. Use --execute to run.")
        return 0
    if cloud and not args.allow_cloud:
        p.error("--allow-cloud required for paid external providers")
    setup = api(args.port)
    remaining = {pool["pool"]: pool["remaining"] for pool in setup["budgets"]}
    if remaining.get("LOCAL", 0) < local or remaining.get("CLOUD", 0) < cloud:
        p.error("requested maximum exceeds current shared daily budgets")
    if (local and not setup["localReady"]) or (any(a in ("GPT","GPT_CLAUDE_REVIEW","ALL_REVIEW") for a in args.arms) and not setup["gptReady"]) or (any(a in ("CLAUDE","GPT_CLAUDE_REVIEW","ALL_REVIEW") for a in args.arms) and not setup["claudeReady"]):
        p.error("requested provider not configured")
    report = {"createdAt": dt.datetime.now(dt.timezone.utc).isoformat(),
              "revision": setup["revision"], "gpuInventory": gpu_info(),
              "notice": "GPU inventory is not evidence of GPU inference. Fixed 3-case editorial benchmark, no causal learning claims.",
              "runs": [], "summary": {}}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    for i in range(args.repeat):
        # Rotate the arm order to reduce a fixed warm-up order effect.
        arms = args.arms[i % len(args.arms):] + args.arms[:i % len(args.arms)]
        for arm in arms:
            row = {"arm": arm, "repeat": i + 1}
            try:
                row["report"] = api(args.port, {"arm": arm, "consent": True, "cloudConsent": args.allow_cloud})
            except (OSError, ValueError, urllib.error.URLError) as e:
                row["error"] = type(e).__name__
            report["runs"].append(row)
            report["summary"] = summarize(report["runs"])
            args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")
            print(arm, row.get("report", {}).get("status", "UNSCORED"))
    return 0 if all(x.get("report", {}).get("status") == "COMPLETE" for x in report["runs"]) else 1

if __name__ == "__main__":
    sys.exit(main())

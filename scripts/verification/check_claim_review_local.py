"""Evaluate the actual opt-in local claim-review endpoint on a fixed editorial set.
No model calls on import or in CI. Scores are agreement with these cases, not general fact accuracy.
"""
import argparse
import collections
import json
import random
import urllib.parse
from pathlib import Path
from check_grounded_local import request

ROOT = Path(__file__).resolve().parents[2]
LABELS = ("SUPPORTED_BY_SUMMARY", "CONTRADICTED", "UNCERTAIN")
CASES = ROOT / "src/main/resources/grounded-learning/counterexamples.json"


def summarize(rows):
    matrix = {label: {p: 0 for p in (*LABELS, "UNSCORED")} for label in LABELS}
    for row in rows:
        predicted = row.get("predicted")
        matrix[row["expected"]][predicted if predicted in LABELS else "UNSCORED"] += 1
    total = len(rows)
    scored = sum(sum(matrix[e][p] for p in LABELS) for e in LABELS)
    correct = sum(matrix[e][e] for e in LABELS)
    unsafe = sum(matrix[e]["SUPPORTED_BY_SUMMARY"] for e in ("CONTRADICTED", "UNCERTAIN"))
    non_supported = sum(sum(matrix[e].values()) for e in ("CONTRADICTED", "UNCERTAIN"))
    return {
        "cases": total, "scored": scored, "correct": correct,
        "coverage": scored / total if total else None,
        "agreement_on_scored": correct / scored if scored else None,
        "agreement_on_all": correct / total if total else None,
        "false_support_count": unsafe,
        "false_support_denominator_all_non_supported": non_supported,
        "confusion": matrix,
        "scope": "Editorial fixed-set agreement only; no general factual certification."
    }


def evaluate(groups, call=request):
    records = []
    for group in groups:
        first = group[0]
        sr = call("/search?" + urllib.parse.urlencode({"domain": first["domain"], "q": first["question"]}))
        body = sr.get("body") or {}
        source = next((c for c in body.get("sources", []) if c["id"] == first["sourceId"]), None)
        review = None
        if sr.get("http") == 200 and body.get("status") == "MATCH" and source and body.get("corpusVersion"):
            review = call("/check-claims", {
                "domain": first["domain"], "question": first["question"],
                "corpusVersion": body["corpusVersion"], "consentToLocalReview": True,
                "claims": [{"text": c["claim"], "sourceId": c["sourceId"], "support": source["evidence"]} for c in group],
            })
        result = (review or {}).get("body") or {}
        checks = result.get("checks") or []
        valid = (review or {}).get("http") == 200 and isinstance(checks, list) and len(checks) == len(group)
        valid = valid and all(isinstance(c, dict) and c.get("verdict") in LABELS and isinstance(c.get("reason"), str) and c["reason"].strip() for c in checks)
        for i, case in enumerate(group):
            records.append({**case, "predicted": checks[i]["verdict"] if valid else None,
                            "modelReason": checks[i]["reason"] if valid else None,
                            "model": result.get("model"), "searchHttp": sr.get("http"),
                            "reviewHttp": (review or {}).get("http"), "attempted": review is not None})
        if review and review.get("http") == 429:
            break
    return records


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--out", required=True)
    p.add_argument("--domain", choices=["JAVA", "SPRING", "MYSQL"], required=True)
    p.add_argument("--max-calls", type=int, choices=range(1, 7), default=2)
    p.add_argument("--ack-local-transfer", action="store_true")
    args = p.parse_args()
    if not args.ack_local_transfer:
        p.error("read fixed cases and explicitly acknowledge local model calls")
    groups = collections.defaultdict(list)
    for case in json.loads(CASES.read_text(encoding="utf-8")):
        if case["domain"] == args.domain:
            groups[case["sourceId"]].append(case)
    rng = random.Random(20261206)
    selected = list(groups.values())
    rng.shuffle(selected)
    selected = selected[:args.max_calls]
    for group in selected:
        rng.shuffle(group)
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=False)
    rows = evaluate(selected)
    # Unattempted cases after budget exhaustion stay unscored, not correct or silently dropped.
    seen = {r["id"] for r in rows}
    rows.extend({**c, "predicted": None, "attempted": False} for g in selected for c in g if c["id"] not in seen)
    summary = summarize(rows)
    summary.update({"domain": args.domain, "max_calls": args.max_calls,
                    "review_attempts": sum(any(r["attempted"] for r in rows if r["sourceId"] == g[0]["sourceId"]) for g in selected)})
    (out / "observations.json").write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding="utf-8")
    (out / "summary.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(summary, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()

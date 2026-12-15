"""Offline paired review of imported answers. Never contacts a provider."""
import argparse
import hashlib
import itertools
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2] / "src/main/resources"
PROVIDERS = ("OLLAMA", "CLAUDE", "CHATGPT")
CRITERIA = ("correct", "beginner_clear", "actionable", "boundary")
INSTRUCTION = "초보 백엔드 개발자에게 한국어로 설명하세요. 실행 순서, 작은 예시, 실패 경계와 확인 방법을 포함하세요."


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def questions():
    cards = read(ROOT / "retention/cards.json")
    items = [(c["id"], c["domain"], c["prompt"]) for c in cards]
    items += [(c["id"], c["domain"], c["question"])
              for c in read(ROOT / "adaptive-interview/cases.json")
              if c["id"] in {"project-orders", "project-payment"}]
    if len(items) != 100 or len({i[0] for i in items}) != 100 or len({i[2] for i in items}) != 100:
        raise ValueError("Recheck comparison set after content changes")
    return [{"id": key, "domain": domain, "prompt": INSTRUCTION + "\n" + text}
            for key, domain, text in items]


def digest(text):
    return hashlib.sha256(text.encode()).hexdigest()


def comparison(rows):
    bank = {q["id"]: digest(q["prompt"]) for q in questions()}
    results = {p: {} for p in PROVIDERS}
    versions = {}
    for row in rows:
        provider, key = row["provider"], row["id"]
        if provider not in results or key not in bank or key in results[provider]:
            raise ValueError("Unknown or duplicate observation")
        if not all(isinstance(row.get(k), str) and row[k].strip() for k in ("version", "evidence", "answer")):
            raise ValueError("Missing answer, source or model identifier")
        if versions.setdefault(provider, row["version"]) != row["version"]:
            raise ValueError("Separate different model versions into different comparisons")
        if row["prompt_sha256"] != bank[key]:
            raise ValueError("Different prompt")
        if any(type(row.get(c)) is not bool for c in CRITERIA):
            raise ValueError("All four independent review flags are required")
        results[provider][key] = row

    def tally(provider, keys):
        return {c: sum(results[provider][k][c] for k in keys) if keys else None for c in CRITERIA}

    pairs = []
    for left, right in itertools.combinations(PROVIDERS, 2):
        common = results[left].keys() & results[right].keys()
        pairs.append({"matched": len(common), left: tally(left, common), right: tally(right, common),
                      "complete": len(common) == len(bank)})
    return {"expected_per_provider": len(bank), "versions": versions, "paired": pairs,
            "reviewed": {p: len(d) for p, d in results.items()},
            "note": "Imported human judgments only. Source authenticity and long-term learning are not verified."}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--observations", type=Path)
    args = parser.parse_args()
    data = comparison(read(args.observations)) if args.observations else [
        dict(q, prompt_sha256=digest(q["prompt"])) for q in questions()]
    print(json.dumps(data, indent=2, ensure_ascii=False))

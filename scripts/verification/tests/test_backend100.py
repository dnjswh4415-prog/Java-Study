import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from backend100 import comparison, questions, digest, CRITERIA


def fixture(provider, n=0):
    q = questions()[n]
    return dict(provider=provider, version="fixture", evidence="synthetic", answer="test",
                id=q["id"], prompt_sha256=digest(q["prompt"]), **dict.fromkeys(CRITERIA, True))


class Backend100Test(unittest.TestCase):
    def test_no_answer_keys_or_invented_measurements(self):
        self.assertEqual(100, len(questions()))
        self.assertTrue(all(set(q) == {"id", "domain", "prompt"} for q in questions()))
        self.assertIsNone(comparison([])["paired"][0]["OLLAMA"]["correct"])

    def test_common_denominator_only(self):
        rows = [fixture("OLLAMA"), fixture("OLLAMA", 1), dict(fixture("CHATGPT"), correct=False)]
        pair = comparison(rows)["paired"][1]
        self.assertEqual(1, pair["matched"])
        self.assertEqual(1, pair["OLLAMA"]["correct"])
        self.assertEqual(0, pair["CHATGPT"]["correct"])
        self.assertFalse(pair["complete"])

    def test_rejects_mixed_or_duplicate_evidence(self):
        a, b = fixture("CLAUDE"), fixture("CLAUDE", 1)
        for other in (a, dict(b, prompt_sha256="changed"), dict(b, version="other"),
                      dict(b, correct="yes"), dict(b, evidence=""), dict(b, answer="")):
            with self.assertRaises(ValueError):
                comparison([a, other])

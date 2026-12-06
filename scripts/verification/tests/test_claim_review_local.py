import sys
import unittest
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_claim_review_local import evaluate, summarize

def case(i, expected):
    return {"id": str(i), "domain": "JAVA", "sourceId": "J21-JMM", "question": "volatile", "claim": "claim "+str(i), "expected": expected, "reason": "editorial"}

class ClaimReviewEvaluationTest(unittest.TestCase):
    def test_false_support_and_unscored_are_not_counted_correct(self):
        rows = [
            {**case(1,"SUPPORTED_BY_SUMMARY"),"predicted":"SUPPORTED_BY_SUMMARY"},
            {**case(2,"CONTRADICTED"),"predicted":"SUPPORTED_BY_SUMMARY"},
            {**case(3,"UNCERTAIN"),"predicted":None},
        ]
        result = summarize(rows)
        self.assertEqual(result["correct"],1)
        self.assertEqual(result["scored"],2)
        self.assertEqual(result["false_support_count"],1)
        self.assertEqual(result["coverage"],2/3)
        self.assertEqual(result["agreement_on_all"],1/3)
        self.assertEqual(result["confusion"]["UNCERTAIN"]["UNSCORED"],1)

    def test_expected_labels_never_sent_and_missing_source_skips_call(self):
        group=[case(1,"CONTRADICTED"),case(2,"UNCERTAIN")]
        calls=[]
        def missing(path,body=None):
            calls.append((path,body))
            return {"http":200,"body":{"status":"MATCH","sources":[]}}
        rows=evaluate([group],missing)
        self.assertEqual(len(calls),1)
        self.assertTrue(all(r["predicted"] is None and not r["attempted"] for r in rows))
        calls.clear()
        def fake(path,body=None):
            calls.append((path,body))
            if body is None:
                return {"http":200,"body":{"status":"MATCH","corpusVersion":"grounded-v4","sources":[{"id":"J21-JMM","evidence":"fixed evidence"}]}}
            self.assertTrue(body["consentToLocalReview"])
            for item in body["claims"]:
                self.assertEqual(set(item),{"text","sourceId","support"})
            return {"http":200,"body":{"model":"mock","checks":[{"verdict":"CONTRADICTED","reason":"r"},{"verdict":"UNCERTAIN","reason":"r"}]}}
        rows=evaluate([group],fake)
        self.assertEqual(len(calls),2)
        self.assertEqual(summarize(rows)["correct"],2)

    def test_budget_response_stops_without_retry(self):
        calls=[]
        def limited(path,body=None):
            calls.append(path)
            return {"http":429} if body else {"http":200,"body":{"status":"MATCH","corpusVersion":"v","sources":[{"id":"J21-JMM","evidence":"fixed"}]}}
        rows=evaluate([[case(1,"UNCERTAIN")],[case(2,"CONTRADICTED")]],limited)
        self.assertEqual(len(calls),2)
        self.assertEqual(len(rows),1)
        self.assertIsNone(rows[0]["predicted"])

if __name__ == "__main__":
    unittest.main()

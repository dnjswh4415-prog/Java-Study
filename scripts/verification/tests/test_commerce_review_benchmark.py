import sys
import unittest
from pathlib import Path
from unittest.mock import patch
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import commerce_review_benchmark as bench

class BenchmarkTest(unittest.TestCase):
    def test_default_plan_never_calls_api(self):
        with patch.object(sys,"argv",["bench"]),patch.object(bench,"api") as api:
            self.assertEqual(0,bench.main())
            api.assert_not_called()
    def test_cloud_requires_explicit_permission_before_network(self):
        with patch.object(sys,"argv",["bench","--arms","ALL_REVIEW","--execute"]),patch.object(bench,"api") as api:
            with self.assertRaises(SystemExit):
                bench.main()
            api.assert_not_called()
    def test_partial_runs_do_not_fabricate_score_or_latency(self):
        rows=[{"arm":"OLLAMA","report":{"status":"COMPLETE","correct":2,"total":3,"stages":[{"elapsedMs":100}]}},
              {"arm":"OLLAMA","report":{"status":"PARTIAL","correct":None}},
              {"arm":"GPT","error":"HTTPError"}]
        summary=bench.summarize(rows)
        self.assertEqual(summary["OLLAMA"],{"attempted":2,"complete":1,"correct":2,"scoredCases":3,"medianCompleteStageMs":100})
        self.assertEqual(summary["GPT"]["scoredCases"],0)
        self.assertIsNone(summary["GPT"]["medianCompleteStageMs"])

if __name__=="__main__":
    unittest.main()

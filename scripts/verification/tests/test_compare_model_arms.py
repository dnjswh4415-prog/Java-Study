import sys
import unittest
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from compare_model_arms import summarize

class ComparisonTest(unittest.TestCase):
    def test_failed_and_unattempted_groups_remain_unscored(self):
        def row(group,arm,status,correct):
            return {"group":group,"arm":arm,"response":{"body":{"status":status,"finalScore":{"scored":3,"correct":correct,"falseSupport":0} if status=="COMPLETE" else None}}}
        rows=[row("a","OLLAMA","COMPLETE",1),row("a","OLLAMA_REVIEW","COMPLETE",2),row("b","OLLAMA","PARTIAL",0)]
        result=summarize(rows,("OLLAMA","OLLAMA_REVIEW"),["a","b"])
        self.assertEqual(result["arms"]["OLLAMA"]["expected"],6)
        self.assertEqual(result["arms"]["OLLAMA"]["scored"],3)
        self.assertEqual(result["arms"]["OLLAMA"]["agreement_all"],1/6)
        pair=result["paired"]["OLLAMA_vs_OLLAMA_REVIEW"]
        self.assertEqual(pair["matched_groups"],1)
        self.assertEqual(pair["correct_delta"],1)
    def test_no_observations_is_not_success(self):
        r=summarize([],("GPT","GPT_CLAUDE_REVIEW"),["a"])
        self.assertEqual(r["arms"]["GPT"]["scored"],0)
        self.assertIsNone(r["paired"]["GPT_vs_GPT_CLAUDE_REVIEW"]["correct_delta"])

if __name__=="__main__":
    unittest.main()

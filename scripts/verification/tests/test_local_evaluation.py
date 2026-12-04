import copy
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import Mock, patch
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import evaluate_local_v3 as ev

class EvaluationTest(unittest.TestCase):
    def setUp(self):
        self.suite = copy.deepcopy(ev.load_suite()); self.suite['cases'] = self.suite['cases'][:1]
        self.case = self.suite['cases'][0]
        self.found = {'query':self.case['query'],'corpusVersion':'v3-excerpts-2','explanationAllowed':True,'scopeNotice':'','items':[{'excerptId':'JAVA21-LIST-P1'}]}
        self.answer = {'query':self.case['query'],'corpusVersion':'v3-excerpts-2','status':'EXPLAINED',
                       'answerGenerated':True,'factVerified':False,'citationCheck':'RETRIEVED_IDS_ONLY',
                       'statements':[{'text':'설명','excerptIds':['JAVA21-LIST-P1']}]}
    def client(self, method, path, payload=None):
        if path.endswith('/catalog'): return {'corpusVersion':'v3-excerpts-2'}
        if method == 'GET': return self.found
        return self.answer
    def test_plan_never_touches_client(self):
        client = Mock(side_effect=AssertionError('network forbidden'))
        result = ev.evaluate(self.suite, client)
        client.assert_not_called(); self.assertEqual(result['status'],'PLAN_ONLY_NO_NETWORK')
        self.assertEqual(result['explanationPostAttempts'],0); self.assertEqual(result['realPcValidation'],'NOT_RUN')
    def test_run_requires_explicit_ack_before_any_network(self):
        client = Mock()
        with self.assertRaises(ev.EvaluationError): ev.evaluate(self.suite,client,True,False)
        client.assert_not_called()
    def test_local_run_records_shape_not_truth(self):
        client = Mock(side_effect=self.client); result = ev.evaluate(self.suite,client,True,True)
        self.assertEqual(result['explanationPostAttempts'],1)
        self.assertTrue(result['results'][0]['citationShapeAndMembershipOk'])
        self.assertEqual(result['summary']['correctAnswers'],'NOT_SCORED')
        self.assertEqual(result['results'][0]['humanSemanticReview'],'NOT_DONE')
        payload = client.call_args_list[-1].args[2]
        self.assertEqual(set(payload),{'query','corpusVersion','localConsent'})
    def test_no_hit_does_not_post_explanation(self):
        self.found['items'] = []; client = Mock(side_effect=self.client)
        result = ev.evaluate(self.suite,client,True,True)
        self.assertEqual(result['explanationPostAttempts'],0)
        self.assertEqual(client.call_count,2)
    def test_version_mismatch_stops_before_search_or_post(self):
        client = Mock(return_value={'corpusVersion':'old'})
        with self.assertRaises(ev.EvaluationError): ev.evaluate(self.suite,client,True,True)
        self.assertEqual(client.call_count,1)
    def test_api_502_is_recorded_without_raw_model_body_or_retry(self):
        def call(method,path,payload=None):
            if method == 'POST': raise ev.ApiFailure(502)
            return self.client(method,path,payload)
        client = Mock(side_effect=call); result = ev.evaluate(self.suite,client,True,True)
        self.assertEqual(result['summary']['requestOrContractFailures'],1)
        self.assertEqual(client.call_count,3)
        self.assertNotIn('explanation',result['results'][0])
    def test_missing_wrong_duplicate_and_unretrieved_citations_fail_shape_check(self):
        for ids in ([],['MADE-UP'],['SPRING6212-TX-P1'],['JAVA21-LIST-P1','JAVA21-LIST-P1'],[None]):
            response = copy.deepcopy(self.answer); response['statements'][0]['excerptIds'] = ids
            self.assertFalse(ev.check_explanation(response,self.found))
    def test_shape_failure_is_a_contract_failure_not_a_success(self):
        self.answer['statements'][0]['excerptIds'] = ['FAKE-ID']
        result = ev.evaluate(self.suite,self.client,True,True)
        self.assertEqual(result['results'][0]['status'],'RESPONSE_CONTRACT_FAILED')
        self.assertEqual(result['summary']['requestOrContractFailures'],1)
    def test_control_characters_or_non_object_explanations_fail_shape(self):
        self.assertFalse(ev.check_explanation([],self.found))
        for char in ('\n','\x00','\x7f','\x85'):
            self.answer['statements'][0]['text'] = 'text' + char
            self.assertFalse(ev.check_explanation(self.answer,self.found))
    def test_semantically_wrong_text_is_not_certified_by_shape_check(self):
        self.answer['statements'][0]['text'] = '이 목록은 모든 수정을 허용합니다.'
        self.assertTrue(ev.check_explanation(self.answer,self.found))
        self.assertFalse(self.answer['factVerified'])
    def test_model_decline_is_not_a_scored_correct_answer(self):
        self.answer.update(status='INSUFFICIENT_EVIDENCE',statements=[],answerGenerated=False,citationCheck='NOT_APPLICABLE')
        result = ev.evaluate(self.suite,self.client,True,True)
        self.assertEqual(result['results'][0]['humanSemanticReview'],'NOT_DONE')
        self.assertEqual(result['summary']['appropriateRefusals'],'NOT_SCORED')
    def test_only_loopback_api_whitelist_can_be_requested(self):
        client = ev.LoopbackClient()
        with self.assertRaises(ev.EvaluationError): client('POST','https://external.invalid/')
        with self.assertRaises(ev.EvaluationError): client('POST','/api/meetings')
        with self.assertRaises(ev.EvaluationError): ev.LoopbackClient(80)
    def test_redirect_and_proxy_paths_are_not_used(self):
        with patch.object(ev.request,'build_opener',return_value=Mock()) as opener:
            ev.LoopbackClient()
            handlers = opener.call_args.args
            self.assertTrue(any(isinstance(x,ev.NoRedirect) for x in handlers))
            proxy = next(x for x in handlers if isinstance(x,ev.request.ProxyHandler))
            self.assertEqual(proxy.proxies,{})
        with self.assertRaises(ev.ApiFailure): ev.NoRedirect().redirect_request(None,None,302,'',{},'https://external.invalid')
    def test_suite_is_30_draft_cases_and_not_independent(self):
        suite = ev.load_suite(); self.assertEqual(len(suite['cases']),30)
        self.assertIn('NOT_INDEPENDENT',suite['independence'])
        self.assertEqual(len({c['id'] for c in suite['cases']}),30)
    def test_results_do_not_overwrite_and_csv_formula_cells_are_escaped(self):
        self.assertEqual(ev.csv_cell('=1+1'),"'=1+1")
        with tempfile.TemporaryDirectory() as root:
            path = Path(root) / 'out'; result = ev.evaluate(self.suite)
            ev.write_results(path,self.suite,result)
            self.assertEqual(json.loads((path/'results.json').read_text())['realPcValidation'],'NOT_RUN')
            with self.assertRaises(FileExistsError): ev.write_results(path,self.suite,result)

    def test_scope_block_does_not_post_even_when_excerpts_exist(self):
        self.found['explanationAllowed'] = False; self.found['scopeNotice'] = 'H2 scope'
        client = Mock(side_effect=self.client); result = ev.evaluate(self.suite,client,True,True)
        self.assertEqual(result['explanationPostAttempts'],0)
        self.assertEqual(result['results'][0]['status'],'SCOPE_BLOCKED_NO_EXPLANATION_POST')
        self.assertEqual(client.call_count,2)
    def test_non_object_explanation_is_recorded_as_failure(self):
        self.answer = []
        result = ev.evaluate(self.suite,self.client,True,True)
        self.assertEqual(result['summary']['requestOrContractFailures'],1)
    def test_malformed_scope_contract_never_posts(self):
        for flag,notice in [('true',''),(None,''),(True,{}),(False,None)]:
            self.found.update(explanationAllowed=flag,scopeNotice=notice)
            client = Mock(side_effect=self.client); result = ev.evaluate(self.suite,client,True,True)
            self.assertEqual(result['explanationPostAttempts'],0)
            self.assertEqual(result['summary']['requestOrContractFailures'],1)
            self.assertEqual(client.call_count,2)
    def test_missing_scope_contract_does_not_post(self):
        self.found.pop('explanationAllowed')
        client = Mock(side_effect=self.client); result = ev.evaluate(self.suite,client,True,True)
        self.assertEqual(result['explanationPostAttempts'],0)
        self.assertEqual(result['summary']['requestOrContractFailures'],1)
        self.assertEqual(client.call_count,2)

if __name__ == '__main__': unittest.main()

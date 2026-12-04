#!/usr/bin/env python3
"""Opt-in evaluation of the app on 127.0.0.1 only. Default plan performs no HTTP calls."""
import argparse
import csv
import json
from pathlib import Path
import statistics
import sys
import time
from urllib import request, error, parse

ROOT = Path(__file__).resolve().parents[2]
DEFAULT_SUITE = ROOT / 'evaluation/v3-challenge-cases-v2.json'

class EvaluationError(Exception): pass
class ApiFailure(EvaluationError):
    def __init__(self, status):
        self.status = status
        super().__init__('Local HTTP request failed: ' + str(status))

class NoRedirect(request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ApiFailure('REDIRECT_BLOCKED')

class LoopbackClient:
    def __init__(self, port=8080):
        if type(port) is not int or not 1024 <= port <= 65535: raise EvaluationError('포트는 1024~65535입니다.')
        self.base = f'http://127.0.0.1:{port}'
        self.opener = request.build_opener(request.ProxyHandler({}), NoRedirect())
    def __call__(self, method, path, payload=None):
        allowed = method == 'GET' and (path == '/api/v3/evidence/catalog' or path.startswith('/api/v3/evidence/search?'))
        allowed = allowed or (method == 'POST' and path == '/api/v3/evidence/explain')
        if not allowed or not path.startswith('/') or path.startswith('//'): raise EvaluationError('허용되지 않은 API입니다.')
        body = None if payload is None else json.dumps(payload, ensure_ascii=False).encode('utf-8')
        req = request.Request(self.base + path, data=body, method=method, headers={'Content-Type':'application/json'})
        try:
            with self.opener.open(req, timeout=135) as response:
                raw = response.read(256_001)
                if len(raw) > 256_000: raise EvaluationError('응답 크기 한도 초과')
                decoded = json.loads(raw.decode('utf-8'))
                if not isinstance(decoded, dict): raise EvaluationError('응답은 JSON 객체여야 합니다.')
                return decoded
        except error.HTTPError as ex: raise ApiFailure(ex.code) from None
        except (error.URLError, TimeoutError) as ex: raise ApiFailure('LOCAL_CONNECTION_FAILED') from None
        except (UnicodeError, ValueError) as ex: raise EvaluationError('응답 JSON을 읽지 못했습니다.') from None

def load_suite(path=DEFAULT_SUITE):
    suite = json.loads(Path(path).read_text(encoding='utf-8'))
    if not isinstance(suite.get('corpusVersion'), str) or not suite.get('cases'): raise EvaluationError('평가 세트 형식 오류')
    seen = set()
    if len(suite['cases']) > 30: raise EvaluationError('한 번의 세트는 최대 30개입니다.')
    for case in suite['cases']:
        if case['id'] in seen: raise EvaluationError('중복 평가 ID')
        seen.add(case['id'])
        q = case['query']
        if not isinstance(q, str) or not q.strip() or len(q) > 160 or any(ord(x) < 32 for x in q): raise EvaluationError('질문 형식 오류')
        if case['type'] not in ('ANSWERABLE','NO_MATCH','CAUTION_OR_DECLINE'): raise EvaluationError('평가 종류 오류')
        if not isinstance(case['expectedIds'], list): raise EvaluationError('기대 ID 형식 오류')
    return suite

def check_explanation(value, found):
    if not isinstance(value, dict): return False
    ids = {item['excerptId'] for item in found['items']}
    if value.get('query') != found['query'] or value.get('corpusVersion') != found['corpusVersion'] or value.get('factVerified') is not False:
        return False
    rows = value.get('statements')
    if not isinstance(rows, list): return False
    if value.get('status') == 'INSUFFICIENT_EVIDENCE':
        return rows == [] and value.get('answerGenerated') is False and value.get('citationCheck') == 'NOT_APPLICABLE'
    if value.get('status') != 'EXPLAINED' or value.get('answerGenerated') is not True or value.get('citationCheck') != 'RETRIEVED_IDS_ONLY': return False
    if not 1 <= len(rows) <= 4: return False
    for row in rows:
        if not isinstance(row, dict): return False
        text = row.get('text'); refs = row.get('excerptIds')
        if (not isinstance(text, str) or not text.strip() or len(text) > 700
                or any(ord(char) < 32 or 127 <= ord(char) <= 159 for char in text)): return False
        if not isinstance(refs, list) or not 1 <= len(refs) <= 3 or any(not isinstance(ref, str) for ref in refs): return False
        if len(set(refs)) != len(refs) or not set(refs).issubset(ids): return False
    return True

def evaluate(suite, call=None, run=False, local_consent=False):
    base = {'suiteVersion':suite['suiteVersion'], 'corpusVersion':suite['corpusVersion'],
            'independence':suite['independence'], 'semanticFactCheck':'NOT_PERFORMED',
            'realPcValidation':'NOT_RUN' if not run else 'LOCAL_API_EXECUTED_HUMAN_REVIEW_REQUIRED',
            'explanationPostAttempts':0, 'results':[]}
    if not run:
        base['status'] = 'PLAN_ONLY_NO_NETWORK'
        base['results'] = [{'id':c['id'], 'query':c['query'], 'status':'NOT_RUN', 'type':c['type']} for c in suite['cases']]
        return base
    if not local_consent: raise EvaluationError('실행에는 --ack-local-transfer가 필요합니다.')
    if call is None: raise EvaluationError('로컬 클라이언트가 없습니다.')
    catalog = call('GET', '/api/v3/evidence/catalog')
    if catalog.get('corpusVersion') != suite['corpusVersion']: raise EvaluationError('코퍼스 버전이 다릅니다. 평가 기대값부터 검토하세요.')
    for case in suite['cases']:
        record = {'id':case['id'], 'query':case['query'], 'type':case['type'], 'humanSemanticReview':'NOT_DONE'}
        started = time.perf_counter()
        try:
            found = call('GET', '/api/v3/evidence/search?query=' + parse.quote(case['query'], safe=''))
            record['searchSeconds'] = round(time.perf_counter() - started, 4)
            if found.get('query') != case['query'].strip() or found.get('corpusVersion') != suite['corpusVersion'] or not isinstance(found.get('items'), list):
                raise EvaluationError('검색 응답/버전 불일치')
            if type(found.get('explanationAllowed')) is not bool or not isinstance(found.get('scopeNotice'), str):
                raise EvaluationError('검색 범위 응답 형식이 잘못되었습니다.')
            ids = [item['excerptId'] for item in found['items']]
            expected = set(case['expectedIds'])
            record.update(retrievedIds=ids, expectedIds=case['expectedIds'],
                          retrievalMatchesEditorialExpectation=(expected.issubset(ids) if expected else not ids))
            if not ids:
                record['status'] = 'NO_MATCH_NO_EXPLANATION_POST'
            elif found.get('explanationAllowed') is False:
                record['status'] = 'SCOPE_BLOCKED_NO_EXPLANATION_POST'
                record['scopeNotice'] = found.get('scopeNotice', '')
            elif found.get('explanationAllowed') is not True:
                raise EvaluationError('검색 응답에 설명 허용 여부가 없습니다.')
            else:
                before = time.perf_counter(); base['explanationPostAttempts'] += 1
                try:
                    response = call('POST', '/api/v3/evidence/explain', {'query':case['query'],
                                    'corpusVersion':suite['corpusVersion'], 'localConsent':True})
                finally:
                    record['explanationSeconds'] = round(time.perf_counter() - before, 4)
                if not isinstance(response, dict):
                    raise EvaluationError('설명 응답은 JSON 객체여야 합니다.')
                record['citationShapeAndMembershipOk'] = check_explanation(response, found)
                record['explanation'] = {key:response.get(key) for key in ('status','model','statements','factVerified','citationCheck','limitation')}
                record['status'] = 'NEEDS_HUMAN_REVIEW' if record['citationShapeAndMembershipOk'] else 'RESPONSE_CONTRACT_FAILED'
        except (ApiFailure, EvaluationError, KeyError, TypeError) as ex:
            record['status'] = 'REQUEST_OR_CONTRACT_FAILED'
            record['error'] = str(ex)[:160]
        base['results'].append(record)
    positives = [r for r in base['results'] if r['type'] == 'ANSWERABLE']
    negatives = [r for r in base['results'] if r['type'] == 'NO_MATCH']
    times = [r['explanationSeconds'] for r in base['results'] if 'explanationSeconds' in r]
    base['summary'] = {'answerableCases':len(positives),
                       'answerableRetrievalExpectationMet':sum(r.get('retrievalMatchesEditorialExpectation') is True for r in positives),
                       'noMatchCases':len(negatives), 'noMatchExpectationMet':sum(r.get('retrievalMatchesEditorialExpectation') is True for r in negatives),
                       'requestOrContractFailures':sum(r['status'] in ('REQUEST_OR_CONTRACT_FAILED','RESPONSE_CONTRACT_FAILED') for r in base['results']),
                       'explanationPostLatencyMedianSeconds':statistics.median(times) if times else None,
                       'citationShapeOrMembershipFailures':sum(r.get('citationShapeAndMembershipOk') is False for r in base['results']),
                       'correctAnswers':'NOT_SCORED', 'appropriateRefusals':'NOT_SCORED',
                       'warning':'예상 검색 ID·응답 형식만 자동 비교. 정답률/독립 성능/학습 효과가 아닙니다. 시간은 API 왕복 시간이며 모델 추론만의 시간이 아닙니다.'}
    base['status'] = 'LOCAL_API_RUN_REQUIRES_HUMAN_REVIEW'
    return base

def csv_cell(value):
    text = str(value)
    return "'" + text if text.lstrip().startswith(('=','+','-','@')) else text

def write_results(folder, suite, result):
    folder = Path(folder); folder.mkdir(parents=True, exist_ok=False)
    with (folder / 'results.json').open('x', encoding='utf-8') as out: json.dump(result, out, ensure_ascii=False, indent=2)
    with (folder / 'human-review.csv').open('x', encoding='utf-8-sig', newline='') as out:
        writer = csv.writer(out); writer.writerow(['id','query','review_guidance','answer_correct_PASS_FAIL_UNCLEAR','citation_support_PASS_FAIL_UNCLEAR','refusal_appropriate_PASS_FAIL_UNCLEAR','reviewer','notes'])
        for case in suite['cases']: writer.writerow([csv_cell(case['id']),csv_cell(case['query']),csv_cell(case['humanGuidance']),'','','','',''])

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('mode', choices=['plan','run'], nargs='?', default='plan')
    parser.add_argument('--suite', default=str(DEFAULT_SUITE)); parser.add_argument('--out', required=True)
    parser.add_argument('--port', type=int, default=8080); parser.add_argument('--ack-local-transfer', action='store_true')
    parser.add_argument('--case', action='append', dest='ids')
    args = parser.parse_args()
    try:
        if Path(args.out).exists(): raise EvaluationError('결과 폴더가 이미 있습니다. 덮어쓰지 않습니다.')
        suite = load_suite(args.suite)
        if args.ids:
            if not set(args.ids).issubset({c['id'] for c in suite['cases']}): raise EvaluationError('없는 평가 ID')
            suite['cases'] = [c for c in suite['cases'] if c['id'] in args.ids]
        result = evaluate(suite, LoopbackClient(args.port) if args.mode == 'run' else None,
                          args.mode == 'run', args.ack_local_transfer)
        write_results(args.out, suite, result)
        print(json.dumps({k:v for k,v in result.items() if k != 'results'}, ensure_ascii=False, indent=2))
    except (OSError, ValueError, EvaluationError) as ex:
        print('중단: ' + str(ex), file=sys.stderr); return 2
    return 0

if __name__ == '__main__': raise SystemExit(main())

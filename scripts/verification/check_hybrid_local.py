"""Compare actual local keyword/embedding retrieval, not a model fact-accuracy score."""
import argparse
import csv
import json
import urllib.parse
from pathlib import Path
from check_grounded_local import request

# Authored development examples, not an independent held-out benchmark.
CASES = [
 ("JAVA", "가상 스레드는 CPU 작업도 빨라지나요?", "J21-VTHREAD"),
 ("JAVA", "같은 해시를 가진 서로 다른 키를 어떻게 구분해?", "J21-HASH"),
 ("JAVA", "공유 변수를 증가시키다가 갱신이 사라지는 이유", "J21-JMM"),
 ("JAVA", "중간 단계만 만들었는데 아직 원소를 처리하지 않는 이유", "J21-STREAM"),
 ("SPRING", "생성자로 주입할 빈을 Qualifier로 고르는 방법", "S62-QUAL"),
 ("SPRING", "내 메서드가 자기 객체의 트랜잭션 메서드를 부를 때", "S62-PROXY"),
 ("MYSQL", "같은 트랜잭션에서 두 번 읽는데 다른 커밋이 안 보이는 이유", "M84-MVCC"),
 ("MYSQL", "상품별 순위를 매겨도 원래 행을 유지하는 방법", "M84-WINDOW"),
 ("MYSQL", "주문이 없어도 상품은 목록에 남기고 싶어", "M84-JOIN"),
 ("MYSQL", "EXPLAIN key와 possible_keys 차이", "M84-EXPLAIN"),
 ("MYSQL", "PostgreSQL 인덱스", None),
 ("JAVA", "오늘 저녁 메뉴", None),
 ("JAVA", "정수 연산에서 범위를 넘으면 예외를 내고 싶어", "J21-MATH"),
 ("JAVA", "스레드 풀의 대기열이 꽉 차면", "J21-POOL"),
 ("SPRING", "REQUIRES_NEW 독립 커밋", "S62-PROP"),
 ("SPRING", "JWT 토큰 서명을 확인하는 이유", "S65-JWT"),
 ("MYSQL", "같은 결제 키를 두 번 넣지 않도록 고유 인덱스", "M84-UNIQUE"),
 ("H2", "H2 HAVING 그룹 조건", "UNIT-sql-having"),
]
def run(out):
 records=[]
 for domain,q,expected in CASES:
  lex=request("/search?"+urllib.parse.urlencode({"domain":domain,"q":q}))
  hybrid=request("/hybrid/search",{"domain":domain,"question":q,"consentToEmbedding":True})
  lb,hb=lex.get("body",{}),hybrid.get("body",{})
  l=[x["id"] for x in lb.get("sources",[])]
  h=[x["card"]["id"] for x in hb.get("matches",[])]
  row={"domain":domain,"question":q,"expected":expected,"keywordIds":l,"hybridIds":h,"hybridMethod":hb.get("method"),"keyword":lex,"hybrid":hybrid}
  records.append(row)
  (out/"observations.json").write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding="utf-8")
 positive=[r for r in records if r["expected"]]
 # Exclude fallback/error from actual hybrid recall and explicitly report coverage.
 actual=[r for r in positive if r["hybridMethod"]=="HYBRID"]
 summary={"positiveCases":len(positive),"keywordHitsAt3":sum(r["expected"] in r["keywordIds"] for r in positive),"actualHybridCases":len(actual),"actualHybridHitsAt3":sum(r["expected"] in r["hybridIds"] for r in actual),"keywordNoExpectedReturnedCandidates":sum(bool(r["keywordIds"]) for r in records if r["expected"] is None),"hybridNoExpectedReturnedCandidates":sum(bool(r["hybridIds"]) for r in records if r["expected"] is None),"semanticFactAccuracy":"NOT_SCORED","notes":"Development cases; missing expected card is not necessarily incorrect. Actual HYBRID excludes fallback; review candidates manually."}
 (out/"summary.json").write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding="utf-8")
 with (out/"human-review.csv").open("w",encoding="utf-8-sig",newline="") as f:
  w=csv.writer(f);w.writerow(["question","retrieval_relevance_PASS_FAIL_UNCLEAR","coverage_PASS_FAIL_UNCLEAR","notes"])
  for r in records:w.writerow([r["question"],"UNCLEAR","UNCLEAR",""])
 print(json.dumps(summary,ensure_ascii=False))
def main():
 p=argparse.ArgumentParser();p.add_argument("--out",required=True);p.add_argument("--ack-local-transfer",action="store_true");a=p.parse_args()
 if not a.ack_local_transfer:p.error("review the fixed questions and acknowledge local embedding transfer")
 out=Path(a.out);out.mkdir(parents=True,exist_ok=False);run(out)
if __name__=="__main__":main()

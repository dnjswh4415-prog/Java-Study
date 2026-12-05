"""Run explicit, fixed local RAG checks; output is for human review, not a fact score."""
import argparse
import csv
import json
import time
import urllib.request
import urllib.error
import urllib.parse
from pathlib import Path

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise RuntimeError("redirect refused")

opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
BASE = "http://127.0.0.1:8080/api/workbench/grounded"
CASES = [
    ("JAVA", "가상 스레드는 CPU 작업도 빠르게 하나요?", "J21-VTHREAD"),
    ("JAVA", "volatile count++는 원자적인가요?", "J21-JMM"),
    ("SPRING", "생성자로 주입할 빈을 Qualifier로 고르는 이유", "S62-QUAL"),
    ("MYSQL", "EXPLAIN possible_keys와 key 차이", "M84-EXPLAIN"),
    ("MYSQL", "MVCC REPEATABLE READ와 READ COMMITTED 비교", "M84-MVCC"),
    ("MYSQL", "PostgreSQL 복합 인덱스", None),
    ("SPRING", "REQUIRES_NEW 전파 속성", "S62-PROP"),
    ("SPRING", "JWT 토큰 서명 검증", "S65-JWT"),
    ("MYSQL", "UNIQUE INDEX에서 NULL", "M84-UNIQUE"),
    ("JAVA", "Math.addExact 오버플로 검출", "J21-MATH"),
]
def request(path, body=None):
    req = urllib.request.Request(BASE + path, data=None if body is None else json.dumps(body).encode(), headers={"Content-Type":"application/json"})
    start = time.monotonic()
    try:
        with opener.open(req, timeout=150) as r:
            return {"http":r.status,"body":json.loads(r.read(100000)),"seconds":round(time.monotonic()-start,3)}
    except urllib.error.HTTPError as e:
        return {"http":e.code,"error":str(e),"seconds":round(time.monotonic()-start,3)}
    except Exception as e:
        return {"http":None,"error":str(e),"seconds":round(time.monotonic()-start,3)}
def main():
    p=argparse.ArgumentParser()
    p.add_argument("--out",required=True)
    p.add_argument("--ack-local-transfer",action="store_true")
    args=p.parse_args()
    if not args.ack_local_transfer:
        p.error("read the fixed questions, then explicitly acknowledge local transfer")
    out=Path(args.out);out.mkdir(parents=True,exist_ok=False)
    records=[]
    for domain,q,expected in CASES:
        sr=request("/search?"+urllib.parse.urlencode({"domain":domain,"q":q}))
        body=sr.get("body",{})
        ids=[c["id"] for c in body.get("sources",[])]
        row={"domain":domain,"question":q,"expected":expected,"retrieved":ids,"search":sr}
        if expected and expected in ids and body.get("status")=="MATCH":
            row["explain"]=request("/explain",{"domain":domain,"question":q,"corpusVersion":body["corpusVersion"],"consentToLocalAI":True})
        else:
            row["explain"]="NOT_CALLED"
        records.append(row)
        (out/"observations.json").write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding="utf-8")
    with (out/"human-review.csv").open("w",encoding="utf-8-sig",newline="") as f:
        w=csv.writer(f);w.writerow(["question","fact_accuracy_PASS_FAIL_UNCLEAR","evidence_entailment_PASS_FAIL_UNCLEAR","learning_value_PASS_FAIL_UNCLEAR","notes"])
        for r in records:w.writerow([r["question"],"UNCLEAR","UNCLEAR","UNCLEAR",""])
    checks={"cases":len(records),"explainAttempted":sum(isinstance(r["explain"],dict) for r in records),"explainHttp200":sum(isinstance(r["explain"],dict) and r["explain"].get("http")==200 for r in records),"factAccuracy":"NOT_SCORED"}
    (out/"summary.json").write_text(json.dumps(checks,ensure_ascii=False,indent=2),encoding="utf-8")
    print("Saved observations; actual answer quality requires human review.")
if __name__=="__main__":main()

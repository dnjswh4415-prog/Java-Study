"""Run fixed local-only expert learning evaluation. No paid API calls; no personal answers."""
import argparse,json,csv,time,urllib.request,urllib.error
from pathlib import Path
from check_grounded_local import opener
BASE="http://127.0.0.1:8080/api/workbench/experts"
def request(path,body=None):
 req=urllib.request.Request(BASE+path,data=None if body is None else json.dumps(body).encode(),headers={"Content-Type":"application/json"})
 start=time.monotonic()
 try:
  with opener.open(req,timeout=410) as r:return {"http":r.status,"body":json.loads(r.read(200000)),"seconds":round(time.monotonic()-start,3)}
 except urllib.error.HTTPError as e:return {"http":e.code,"seconds":round(time.monotonic()-start,3)}
 except Exception as e:return {"http":None,"error":type(e).__name__,"seconds":round(time.monotonic()-start,3)}
def main():
 p=argparse.ArgumentParser();p.add_argument("--out",required=True);p.add_argument("--ack-local-transfer",action="store_true");p.add_argument("--structured",action="store_true");a=p.parse_args()
 if not a.ack_local_transfer:p.error("explicit consent required for fixed local question and up to 3 model calls")
 out=Path(a.out);out.mkdir(parents=True,exist_ok=False)
 q={"question":"Spring 트랜잭션에서 동시 주문의 DB 잠금과 롤백을 어떻게 검증할까요?","queries":[{"domain":"SPRING","text":"transaction rollback"},{"domain":"MYSQL","text":"deadlock"}],"target":"s-transaction","complex":True}
 simple={**q,"complex":False}
 records={"status":request("/status"),"simple":request("/run",{"question":simple,"mode":"LOCAL","consent":False}),"plan":request("/plan",q)}
 body=records["plan"].get("body",{})
 if body.get("maxCalls") in (2,3) and records["status"].get("body",{}).get("localReady") is True:
  records["meeting"]=request("/run",{"question":q,"mode":"LOCAL","consent":True,"structuredReview":a.structured})
 else:records["meeting"]="NOT_CALLED"
 (out/"observations.json").write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding="utf-8")
 reply=records["meeting"].get("body",{}) if isinstance(records["meeting"],dict) else {}
 with (out/"review.csv").open("w",encoding="utf-8-sig",newline="") as f:
  w=csv.writer(f);w.writerow(["role","accuracy_PASS_FAIL_UNCLEAR","why_and_application_PASS_FAIL_UNCLEAR","testability_PASS_FAIL_UNCLEAR","notes"])
  for s in reply.get("stages",[]):w.writerow([s["role"],"UNCLEAR","UNCLEAR","UNCLEAR",""])
 if a.structured:
  findings=reply.get("findings",[])
  with (out/"structured-review.csv").open("w",encoding="utf-8-sig",newline="") as f:
   w=csv.writer(f);w.writerow(["role","quote","sourceId","evidenceQuote","modelVerdict","humanVerdict","notes"])
   for item in findings:w.writerow([item.get(k,"") for k in ("role","quote","sourceId","evidenceQuote","verdict")]+["UNREVIEWED",""])
  expected_roles=[r for r in body.get("roles",[]) if r.endswith("_EXPERT")]
  summary={"status":reply.get("status","NOT_OBSERVED"),"expected_roles":expected_roles,"observed_roles":[x.get("role") for x in findings],"attempted_calls":reply.get("attemptedCalls"),"semantic_accuracy":None,"notice":"Role coverage and parser acceptance only. Human review is needed."}
  (out/"structured-summary.json").write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding="utf-8")
 print("Saved actual local observations; model quality remains unscored until reviewed.")
if __name__=="__main__":main()

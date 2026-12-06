"""Explicit user-PC release checks. Fixed questions only; no secret collection."""
import argparse
import csv
import json
import subprocess
import sys
import threading
import time
from pathlib import Path
from check_local_environment import command
from check_expert_local import request as expert_request

HERE=Path(__file__).resolve().parent

def gpu():
    return command(["nvidia-smi","--query-gpu=name,memory.total,memory.used,utilization.gpu","--format=csv,noheader,nounits"])

def run(out, script, args):
    started=time.monotonic()
    p=subprocess.run([sys.executable,str(HERE/script),*args],capture_output=True,text=True,encoding="utf-8",errors="replace",check=False)
    return {"script":script,"exitCode":p.returncode,"seconds":round(time.monotonic()-started,2)}
    
def cloud_probe(out):
    # Uses the existing app's explicit consent and server-side global/provider budgets.
    # No key is read by this script; no private learner data is transmitted.
    q={"question":"Java virtual thread를 CPU 계산에 사용하면 왜 항상 빨라지지는 않을까요?","queries":[{"domain":"JAVA","text":"virtual thread"}],"target":None,"complex":True,"revisionRound":False}
    status=expert_request("/status")
    plan=expert_request("/plan",q)
    evidence={"status":status,"plan":plan,"run":"NOT_CALLED"}
    if status.get("body",{}).get("cloudReady") is True and status.get("body",{}).get("remaining",0)>=2 and plan.get("body",{}).get("maxCalls")==2:
        evidence["run"]=expert_request("/run",{"question":q,"mode":"CLOUD","consent":True})
    (out/"cloud-observations.json").write_text(json.dumps(evidence,ensure_ascii=False,indent=2),encoding="utf-8")
    result=evidence["run"]
    return {"status":result.get("body",{}).get("status","UNVERIFIED") if isinstance(result,dict) else "NOT_CALLED","actualFactAccuracy":"NOT_SCORED"}

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--out",type=Path,required=True)
    p.add_argument("--model",default="qwen3:4b")
    p.add_argument("--ack-local-transfer",action="store_true",help="Run fixed local embedding, grounded and expert questions")
    p.add_argument("--ack-paid-cloud",action="store_true",help="Explicitly authorize at most 2 paid GPT/Claude calls for one fixed question")
    a=p.parse_args()
    a.out.mkdir(parents=True,exist_ok=False)
    report={"checks":[],"localQuality":"NOT_SCORED","cloud":"NOT_REQUESTED","notice":"Actual model accuracy requires human review. Results may be blocked by daily limits or unavailable models."}
    stop=threading.Event()
    samples=[]
    def sample():
        # Bound memory and collect no process command lines or secrets.
        while not stop.is_set() and len(samples)<3600:
            samples.append({"time":round(time.time(),2),"gpu":gpu()})
            stop.wait(2)
    worker=threading.Thread(target=sample,daemon=True)
    worker.start()
    try:
        report["checks"].append(run(a.out,"check_local_environment.py",["--out",str(a.out/"environment.json"),"--model",a.model]))
        if a.ack_local_transfer:
            for file,folder in [("check_hybrid_local.py","hybrid"),("check_grounded_local.py","grounded"),("check_expert_local.py","experts")]:
                report["checks"].append(run(a.out,file,["--out",str(a.out/folder),"--ack-local-transfer"]))
        if a.ack_paid_cloud:
            report["cloud"]=cloud_probe(a.out)
    finally:
        stop.set();worker.join(timeout=20)
        (a.out/"gpu-observations.json").write_text(json.dumps(samples,ensure_ascii=False,indent=2),encoding="utf-8")
        (a.out/"release-observations.json").write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding="utf-8")
    print("Saved observations to",a.out,". Inspect the individual results; a script exit code is not a quality score.")
if __name__=="__main__":
    main()

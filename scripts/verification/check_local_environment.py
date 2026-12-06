"""Read-only local environment checks. No installation, model calls, DB writes or secrets."""
import json
import shutil
import subprocess
import urllib.request
import urllib.error
import argparse
from pathlib import Path

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs):
        raise RuntimeError("redirect refused")
OPENER=urllib.request.build_opener(urllib.request.ProxyHandler({}),NoRedirect())
def command(args):
    if not shutil.which(args[0]):
        return {"ok":False,"detail":"command not found"}
    try:
        p=subprocess.run(args,capture_output=True,text=True,timeout=15,check=False)
        return {"ok":p.returncode==0,"detail":(p.stdout+p.stderr)[:1200]}
    except Exception as e:
        return {"ok":False,"detail":str(e)}
def endpoint(url):
    try:
        with OPENER.open(url,timeout=5) as r:
            return {"ok":r.status==200,"data":json.loads(r.read(100000))}
    except Exception as e:
        return {"ok":False,"detail":str(e)}
def main():
    p=argparse.ArgumentParser();p.add_argument("--out",required=True);p.add_argument("--model",default="qwen3:4b");args=p.parse_args()
    out=Path(args.out)
    if out.exists():p.error("output already exists")
    java=command(["java","-version"]);java["java21"]=java["ok"] and 'version "21' in java["detail"]
    tags=endpoint("http://127.0.0.1:11434/api/tags")
    models=[x.get("name",x.get("model","")) for x in tags.get("data",{}).get("models",[])]
    report={"java":java,"maven":command(["mvn","-version"]),"docker":command(["docker","info","--format","{{.OSType}}"]),"mysqlImage":command(["docker","image","inspect","mysql:8.4.6","--format","{{.Id}}"]),"gpu":command(["nvidia-smi","--query-gpu=name,memory.total,memory.used,utilization.gpu,driver_version","--format=csv,noheader,nounits"]),"ollama":{"reachable":tags["ok"],"requestedModel":args.model,"modelInstalled":args.model in models,"embeddingInstalled":any(m in ("bge-m3","bge-m3:latest") for m in models),"modelNames":models,"running":command(["ollama","ps"])},"app":endpoint("http://127.0.0.1:8080/api/workbench/grounded/status"),"playground":endpoint("http://127.0.0.1:8080/api/workbench/mysql-playground/status"),"mysqlCoach":endpoint("http://127.0.0.1:8080/api/workbench/mysql-course/coach/status"),"notice":"Configuration and reachability only. No inference or database execution was performed."}
    out.parent.mkdir(parents=True,exist_ok=True)
    with out.open("x",encoding="utf-8") as f:json.dump(report,f,ensure_ascii=False,indent=2)
    print("Saved environment observations:",out)
if __name__=="__main__":main()

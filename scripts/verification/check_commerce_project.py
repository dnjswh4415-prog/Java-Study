"""Run fixed project contract tests and report Surefire observations; no arbitrary commands."""
import argparse
import json
import math
import os
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]
PROJECT=ROOT/"labs"/"commerce-api"
def collect(report_dir,engine):
 expected="com.example.commerce."+("MysqlCommerceContractTest" if engine=="MYSQL" else "CommerceContractTest")
 cases=[]
 for file in sorted(report_dir.glob("TEST-*.xml")):
  if file.stat().st_size>5_000_000:
   raise ValueError("report too large")
  root=ET.parse(file).getroot()
  if root.get("name")!=expected:continue
  for c in root.findall("testcase"):
   status="SKIP" if c.find("skipped") is not None else "FAIL" if c.find("failure") is not None or c.find("error") is not None else "PASS"
   seconds=float(c.get("time","0"))
   if not math.isfinite(seconds) or seconds<0:raise ValueError("bad duration")
   cases.append({"name":c.get("name",""),"className":c.get("classname",""),"status":status,"seconds":seconds})
 return cases
def main():
 p=argparse.ArgumentParser();p.add_argument("--engine",choices=["H2","MYSQL"],required=True);p.add_argument("--out",required=True);p.add_argument("--ack-disposable-db",action="store_true");a=p.parse_args()
 if a.engine=="MYSQL" and not a.ack_disposable_db:p.error("MySQL test resets dedicated course_commerce lab data; acknowledge explicitly")
 out=Path(a.out).resolve()
 if out.exists():p.error("output already exists")
 maven=shutil.which("mvn.cmd" if os.name=="nt" else "mvn")
 if not maven:p.error("Maven not found")
 env=os.environ.copy()
 # Do not inherit datasource/profile overrides from a developer shell.
 for k in list(env):
  if k.startswith(("SPRING_DATASOURCE_","SPRING_PROFILES_","SPRING_CONFIG_")) or k in ("SPRING_APPLICATION_JSON","LAB_ADMIN_PASSWORD","MYSQL_SMOKE"):env.pop(k,None)
 if a.engine=="MYSQL":env["MYSQL_SMOKE"]="true"
 name="MysqlCommerceContractTest" if a.engine=="MYSQL" else "CommerceContractTest"
 report_dir=PROJECT/"target"/"contract-report"
 if report_dir.exists():shutil.rmtree(report_dir)
 cmd=[maven,"-B","-f",str(PROJECT/"pom.xml"),"-Dtest="+name,"-Dsurefire.reportsDirectory="+str(report_dir),"test"]
 result=subprocess.run(cmd,cwd=ROOT,env=env,check=False)
 # Surefire plugin property is not guaranteed across arbitrary changes; fixed pom config sets it.
 cases=collect(report_dir,a.engine)
 if not cases:
  print("No fresh contract report. Build/infrastructure failure or test reporting changed; not scored.",file=sys.stderr);return result.returncode or 2
 report={"schema":"commerce-contract-report-v1","engine":a.engine,"tests":len(cases),"passed":sum(c["status"]=="PASS" for c in cases),"failed":sum(c["status"]=="FAIL" for c in cases),"skipped":sum(c["status"]=="SKIP" for c in cases),"cases":cases,"notice":"Local Surefire results only; not a verified source attestation or proof of production correctness."}
 out.parent.mkdir(parents=True,exist_ok=True)
 with out.open("x",encoding="utf-8") as f:json.dump(report,f,ensure_ascii=False,indent=2)
 print("Saved:",out)
 return result.returncode or (1 if report["failed"] or report["skipped"] else 0)
if __name__=="__main__":raise SystemExit(main())

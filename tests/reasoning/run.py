"""Run each workload in a fresh Java process. Store timings and partial output on timeout."""
from pathlib import Path
import os
import subprocess
import sys
import time
import psutil
from prepare import WORK, RES, HERE

java = Path(os.environ["JAVA_HOME"]) / "bin/java"
factories = {"hermit":"org.semanticweb.HermiT.ReasonerFactory","elk":"org.semanticweb.elk.owlapi.ElkReasonerFactory","openllet":"openllet.owlapi.OpenlletReasonerFactory"}
profiles = ["bian-vocabulary","omg-commons","omg-lcc","omg-mvf","fibo","karabakom-root","ontology","semantic"]
def run(name,scope):
    external = name in factories or name in ("profiles","metadata")
    provider = "hermit" if name in ("profiles","metadata") else name if external else "jena"
    cp = str(WORK) + os.pathsep + (WORK/provider/"cp").read_text().strip()
    jp = "OwlProbe" if external else "JenaProbe"
    out = WORK / (name+"-"+scope+".log")
    start=time.monotonic()
    with out.open("w") as log, out.with_suffix(".err").open("w") as err:
        proc=subprocess.Popen([str(java),"-Xmx2g","-XX:ActiveProcessorCount=4","-cp",cp,jp,str(WORK),str(RES),scope,factories.get(name,name)],stdout=log,stderr=err)
        stat=psutil.Process(proc.pid)
        peak=cpu=0
        while proc.poll() is None:
            try:
                peak=max(peak,stat.memory_info().rss)
                ts=stat.cpu_times()
                cpu=max(cpu,ts.user+ts.system)
            except psutil.NoSuchProcess: pass
            if time.monotonic()-start>120:
                proc.kill()
                proc.wait()
                print("TIMEOUT",file=log)
                break
            time.sleep(.1)
        print("process",proc.returncode,round(time.monotonic()-start,3),round(peak/1048576,1),round(cpu,3),sep="\t",file=log)
if __name__=="__main__":
    for name in sys.argv[1:]:
        if name == "profiles":
            scopes = profiles
        elif name in ("metadata","microDiscovery"):
            scopes = ["ontology","semantic"]
        else:
            scopes = ["fixture","fixtureConflict","fixtureRestricted","ontology","semantic"]
        for scope in scopes:
            run(name,scope)



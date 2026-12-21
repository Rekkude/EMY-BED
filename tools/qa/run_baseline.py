import subprocess,threading,time,os,sys
from pathlib import Path
base=Path(__file__).parent.resolve()
started=threading.Event(); connected=threading.Event()
def read(proc,lines,path,flag=None,marker=None):
    with open(path,"w") as f:
        for l in proc.stdout:
            f.write(l);f.flush()
            if marker and marker in l:flag.set()
            if any(s in l for s in ["PASS","FAIL","Done (","Exception","Error","CLIENTS_CONNECTED","NEXO","joined the game"]):print(l.strip(),flush=True)
            lines.append(l)
s=subprocess.Popen(["java","-Xms512m","-Xmx1800m","-jar","../purpur-1.21.4.jar","--nogui"],cwd=base/"server-baseline",stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
sl=[];threading.Thread(target=read,args=(s,sl,base/"baseline-server.log",started,"Done ("),daemon=True).start()
def cmd(c):s.stdin.write(c+"\n");s.stdin.flush()
b=None
try:
    assert started.wait(90),"server startup timeout"
    cmd("rx studio validate baseline")
    b=subprocess.Popen(["node","baseline.cjs"],cwd=base/"client-qa",stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
    bl=[];thread=threading.Thread(target=read,args=(b,bl,base/"baseline-client.log",connected,"CLIENTS_CONNECTED"));thread.start()
    assert connected.wait(35),"client connect timeout"
    cmd("clear QA_A");cmd("clear QA_B");cmd("give QA_A minecraft:diamond 3");cmd("give QA_B minecraft:diamond 5")
    rc=b.wait(90);thread.join(3)
    assert rc==0,"client QA failed"
    assert any("BASELINE PASS" in l for l in bl)
    cmd("rx list");time.sleep(1)
    journal=base/"server-baseline/plugins/RECODEX_BedWars/arenas/baseline.journal"
    assert not journal.exists(),"journal not cleared"
    sessions=base/"server-baseline/plugins/RECODEX_BedWars/sessions"
    assert not list(sessions.glob("*.yml")),"session snapshots retained"
    print("PASS journal and sessions cleared",flush=True)
finally:
    if b and b.poll() is None:b.terminate()
    try:cmd("stop");s.wait(35)
    except Exception:s.kill()

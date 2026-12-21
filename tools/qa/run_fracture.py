import subprocess,threading,time
from pathlib import Path
base=Path(__file__).parent.resolve()
started=threading.Event();connected=threading.Event();created=threading.Event()
s=subprocess.Popen(["java","-Xms512m","-Xmx1800m","-jar","../purpur-1.21.4.jar","--nogui"],cwd=base/"server-v02",stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
lock=threading.Lock()
def cmd(c):
 with lock:s.stdin.write(c+"\n");s.stdin.flush()
def read(proc,lines,path,client=False):
 with open(path,"w") as f:
  for l in proc.stdout:
   f.write(l);f.flush();lines.append(l)
   if not client:
    if "Done (" in l:started.set()
    if "Arena lista: /rx join fracture" in l or "fracture · FRACTURE · WAITING" in l:created.set()
   else:
    if "CLIENTS_CONNECTED" in l:connected.set()
    if l.startswith("QA_CMD "):cmd(l.strip()[7:])
   if any(x in l for x in ["PASS","FAIL","QA_","Exception","Error","Done (","Arena lista","Poder activo","FASE ","Nucleo","RECODEX]"]):print(l.strip(),flush=True)
sl=[];threading.Thread(target=read,args=(s,sl,base/"v02-server.log"),daemon=True).start()
b=None
try:
 assert started.wait(90),"startup timeout"
 if (base/"server-v02/plugins/RECODEX_BedWars/arenas/fracture.yml").exists():cmd("rx list")
 else:cmd("rx studio fracture fracture")
 assert created.wait(30),"creation timeout"
 cmd("rx studio validate fracture")
 cmd("tick rate 40")
 b=subprocess.Popen(["node","fracture.cjs"],cwd=base/"client-qa",stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
 bl=[];th=threading.Thread(target=read,args=(b,bl,base/"v02-client.log",True));th.start()
 assert connected.wait(35),"client connect timeout"
 cmd("clear FQA_A");cmd("clear FQA_B");cmd("give FQA_A minecraft:diamond 3");cmd("give FQA_B minecraft:diamond 5")
 rc=b.wait(180);th.join(3);assert rc==0,"client test failed"
 assert any("FRACTURE PASS" in l for l in bl)
 cmd("rx list");cmd("rxqa resetcheck");time.sleep(2)
 assert any("QA_PASS_RESET GEOMETRY" in l for l in sl)
 assert not (base/"server-v02/plugins/RECODEX_BedWars/arenas/fracture.journal").exists()
 assert not list((base/"server-v02/plugins/RECODEX_BedWars/sessions").glob("*.yml"))
 print("PASS geometry, journal and sessions reset",flush=True)
finally:
 if b and b.poll() is None:b.terminate()
 try:cmd("stop");s.wait(35)
 except Exception:s.kill()

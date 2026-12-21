import subprocess,threading,time,os
from pathlib import Path
base=Path(__file__).parent.resolve();directory=base/"server-crash"
def start(tag):
 lines=[];ready=threading.Event()
 proc=subprocess.Popen(["java","-Xms512m","-Xmx1800m","-jar","../purpur-1.21.4.jar","--nogui"],cwd=directory,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
 def read():
  with open(base/("crash-"+tag+".log"),"w") as f:
   for l in proc.stdout:
    lines.append(l);f.write(l);f.flush()
    if "Done (" in l:ready.set()
    if "QA_" in l or "RECODEX]" in l or "NEXO]" in l or "Saved the game" in l:print(l.strip(),flush=True)
 threading.Thread(target=read,daemon=True).start()
 assert ready.wait(75),"startup timeout"
 return proc,lines
def cmd(s,c):s.stdin.write(c+"\n");s.stdin.flush()
def bot(s,phase):
 flags={"connected":threading.Event(),"crash":threading.Event(),"pass":threading.Event()}
 proc=subprocess.Popen(["node","crash.cjs",phase],cwd=base/"client-qa",stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
 def read():
  with open(base/("crash-"+phase+"-client.log"),"w") as f:
   for l in proc.stdout:
    f.write(l);f.flush();print(l.strip(),flush=True)
    if "CLIENTS_CONNECTED" in l:flags["connected"].set()
    if "CRASH_READY" in l:flags["crash"].set()
    if "PASS crash recovery" in l:flags["pass"].set()
    if l.startswith("QA_CMD "):cmd(s,l.strip()[7:])
 threading.Thread(target=read,daemon=True).start()
 return proc,flags
s=None;b=None
try:
 s,lines=start("before");cmd(s,"tick rate 180");cmd(s,"difficulty peaceful")
 b,flags=bot(s,"before");assert flags["connected"].wait(30)
 for c in ["clear CQA_A","clear CQA_B","give CQA_A diamond 3","give CQA_B diamond 5"]:cmd(s,c)
 assert flags["crash"].wait(60),"carrier not ready"
 cmd(s,"save-all flush")
 for i in range(100):
  if any("Saved the game" in l for l in lines):break
  time.sleep(.1)
 else:raise AssertionError("flush not acknowledged")
 p=directory/"plugins/RECODEX_BedWars"
 assert len(list((p/"sessions").glob("*.yml")))==2
 assert (p/"arenas/fracture.journal").exists()
 s.kill();s.wait(15);b.terminate();b.wait(10);s=b=None
 print("PASS forced termination while carrier active, snapshots/journal present",flush=True)
 s,lines=start("after");cmd(s,"rxqa resetcheck");cmd(s,"execute in minecraft:rx_fracture if block 42 121 2 minecraft:air if block -42 121 2 minecraft:air run say QA_WOOL_RESET")
 time.sleep(2)
 assert any("QA_PASS_RESET GEOMETRY" in l for l in lines),"geometry recovery failed"
 assert any("QA_WOOL_RESET" in l for l in lines),"placed block recovery failed"
 assert not (p/"arenas/fracture.journal").exists()
 b,flags=bot(s,"recover");assert flags["pass"].wait(35),"player restore failed";b.wait(15)
 assert not list((p/"sessions").glob("*.yml"))
 print("CRASH PASS map and snapshots restored after restart",flush=True)
finally:
 if b and b.poll() is None:b.terminate()
 if s and s.poll() is None:
  try:cmd(s,"stop");s.wait(30)
  except:s.kill()

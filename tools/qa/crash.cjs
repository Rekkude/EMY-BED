const mineflayer=require('mineflayer'),assert=require('node:assert/strict')
const sleep=ms=>new Promise(r=>setTimeout(r,ms))
const wait=async(fn,ms=25000)=>{const start=Date.now();while(Date.now()-start<ms){if(fn())return;await sleep(100)}throw Error('timeout')}
const phase=process.argv[2]
const bots=['CQA_A','CQA_B'].map(username=>{const b=mineflayer.createBot({host:'127.0.0.1',port:25577,version:'1.21.4',username,auth:'offline',physicsEnabled:false});b.logs=[];b.ready=false;b.once('spawn',()=>b.ready=true);b.on('messagestr',m=>{b.logs.push(m);console.log(username,m)});b.on('error',e=>console.log(username,e.message));return b})
const [a,b]=bots
;(async()=>{
 await wait(()=>bots.every(x=>x.ready));console.log('CLIENTS_CONNECTED')
 if(phase==='recover'){
  await wait(()=>bots.every(x=>x.inventory.items().some(i=>i.name==='diamond')))
  assert.equal(a.inventory.items().filter(i=>i.name==='diamond').reduce((n,i)=>n+i.count,0),3);assert.equal(b.inventory.items().filter(i=>i.name==='diamond').reduce((n,i)=>n+i.count,0),5)
  assert.ok(bots.every(x=>!x.inventory.items().some(i=>i.name==='stone_sword')))
  console.log('PASS crash recovery original inventories');bots.forEach(x=>x.quit());setTimeout(()=>process.exit(0),500);return
 }
 await wait(()=>bots.every(x=>x.inventory.items().some(i=>i.name==='diamond')))
 a.chat('/rx join fracture');b.chat('/rx join fracture')
 await wait(()=>a.logs.some(m=>m.includes('FASE FRACTURE')),50000)
 console.log('QA_CMD rxqa place '+a.username);await wait(()=>a.logs.some(m=>m.includes('QA_PLACE_PASS')))
 console.log('QA_CMD rxqa spot '+a.username+' 0');await wait(()=>a.logs.some(m=>m.includes('QA_SPOT_0')))
 console.log('QA_CMD rxqa touch '+a.username+' 0');await wait(()=>a.logs.some(m=>m.includes('QA_TOUCH_CARRIED')))
 console.log('CRASH_READY');await sleep(60000)
})().catch(e=>{console.error('FAIL CRASH',e);process.exit(1)})

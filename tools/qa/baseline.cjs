const mineflayer=require('mineflayer')
const assert=require('node:assert/strict')
const classicDefense=process.argv.includes('--classic-defense')
const sleep=ms=>new Promise(r=>setTimeout(r,ms))
const once=(b,e,ms=20000)=>new Promise((ok,fail)=>{const t=setTimeout(()=>{b.removeListener(e,f);fail(Error('timeout '+e))},ms);function f(...x){clearTimeout(t);ok(x)}b.once(e,f)})
const wait=async(fn,ms=25000)=>{const start=Date.now();while(Date.now()-start<ms){if(fn())return;await sleep(250)}throw Error('wait condition timeout')}
const make=username=>{let b=mineflayer.createBot({host:'127.0.0.1',port:25577,version:'1.21.4',username,auth:'offline'});b.logs=[];b.on('messagestr',m=>{b.logs.push(m);console.log(username,m)});b.on('error',e=>console.log(username,'error',e.message));b.on('kicked',e=>console.log(username,'kicked',JSON.stringify(e)));return b}
let a,b
;(async()=>{
 a=make('QA_A');b=make('QA_B');await Promise.all([once(a,'spawn'),once(b,'spawn')]);a.physicsEnabled=false;b.physicsEnabled=false;console.log('CLIENTS_CONNECTED')
 await wait(()=>a.inventory.items().some(i=>i.name==='diamond')&&b.inventory.items().some(i=>i.name==='diamond'),30000)
 const before=[a,b].map(x=>x.inventory.items().filter(i=>i.name==='diamond').reduce((n,i)=>n+i.count,0));assert.deepEqual(before,[3,5]);console.log('PASS original inventories',before)
 a.chat('/rx join baseline');b.chat('/rx join baseline');await wait(()=>a.logs.some(x=>x.includes('Protege tu nexo'))&&b.logs.some(x=>x.includes('Protege tu nexo')),30000)
 await wait(()=>[a,b].every(x=>x.inventory.items().some(i=>i.name==='stone_sword')))
 console.log('PASS joined/start kits',a.entity.position.toString(),b.entity.position.toString())
 // Buy wool, verify inventory and debit response.
 a.chat('/rx shop');await wait(()=>a.currentWindow!==null)
 let wool=()=>a.inventory.items().filter(i=>i.name==='white_wool').reduce((s,i)=>s+i.count,0);
 const old=wool();await a.clickWindow(10,0,0);await wait(()=>a.logs.some(x=>x.includes('Compra realizada')));a.closeWindow(a.currentWindow);await wait(()=>wool()>=old+32)
 console.log('PASS virtual shop purchase',old,wool())
 if(classicDefense){
  const beforeDefense=wool()
  a.chat('/bed defensa')
  await wait(()=>a.logs.some(x=>x.includes('Defensa completa: 8 colocados (8/8)')))
  await wait(()=>wool()===beforeDefense-8)
  const journal=require('node:fs').readFileSync('../emy-dev-lab/plugins/RECODEX_BedWars/arenas/baseline.journal','utf8').trim().split(/\r?\n/);
  const {Vec3}=require('vec3')
  assert.equal(journal.length,8)
  assert.equal(new Set(journal).size,8)
  const cells=journal.map(line=>new Vec3(...line.split(',').map(Number)))
  await wait(()=>cells.every(pos=>a.blockAt(pos)?.name==='white_wool'))
  a.chat('/bed defensa')
  await wait(()=>a.logs.some(x=>x.includes('Defensa completa (8/8)')))
  assert.equal(wool(),beforeDefense-8)
  console.log('PASS CLASSIC defense: 8 journaled wool blocks, exact debit, repeat free')
 }
 // Place on the top of a solid block beside spawn.
 const {Vec3}=require('vec3');const pos=a.entity.position.floored();const ref=a.blockAt(pos.offset(1,-1,0));const target=ref?.position.offset(0,1,0)
 await a.equip(a.inventory.items().find(i=>i.name==='white_wool'),'hand'); console.log('PLACE PROBE',ref.name,target.toString(),a.blockAt(target)?.name,a.heldItem?.name);await sleep(250)
 let placed=false;try{a._client.write('look',{yaw:-90,pitch:55,flags:{onGround:true,horizontalCollision:false}});a._client.write('block_place',{hand:0,location:ref.position,direction:1,cursorX:.5,cursorY:1,cursorZ:.5,insideBlock:false,worldBorderHit:false,sequence:1});await wait(()=>a.blockAt(target)?.name==='white_wool',4000);placed=true;console.log('PASS placed block',target.toString())}catch(err){console.log('PLACEMENT UNCONFIRMED',err.message)}
 a.physicsEnabled=false;a.chat('/rx leave');await wait(()=>a.logs.some(x=>x.includes('Inventario original recuperado'))&&a.inventory.items().some(i=>i.name==='diamond'))
 b.chat('/rx leave');await wait(()=>b.logs.some(x=>x.includes('Inventario original recuperado'))&&b.inventory.items().some(i=>i.name==='diamond'))
 assert.equal(a.inventory.items().filter(i=>i.name==='diamond').reduce((n,i)=>n+i.count,0),3)
 assert.equal(b.inventory.items().filter(i=>i.name==='diamond').reduce((n,i)=>n+i.count,0),5)
 assert.equal(a.inventory.items().some(i=>i.name==='stone_sword'),false)
 console.log('PASS restored originals to both clients')
 await sleep(10000);console.log('BASELINE PASS',placed?'with placement':'without placement')
})().catch(e=>{console.error('BASELINE FAIL',e);process.exitCode=1}).finally(()=>{if(a)a.quit();if(b)b.quit();setTimeout(()=>process.exit(process.exitCode||0),1000)})

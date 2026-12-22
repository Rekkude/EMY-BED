// QA-only smoke: two Mineflayer bots join preview2, wait for LIVE, open the shop and inspect offers.
const { once } = require('node:events')
const mineflayer = require('mineflayer')
const bots = []
const sleep = ms => new Promise(r => setTimeout(r, ms))
async function until(fn, label, ms = 90000) {
  const end = Date.now() + ms
  while (Date.now() < end) { if (fn()) return; await sleep(100) }
  throw new Error('Timeout: ' + label)
}
async function connect(name) {
  const bot = mineflayer.createBot({ username: name, version: '1.21.4', host: '127.0.0.1', port: 25577, auth: 'offline', physicsEnabled: false })
  bots.push(bot); bot.lines = []
  bot.on('messagestr', text => bot.lines.push(text))
  bot.on('kicked', r => console.log('KICKED', name, JSON.stringify(r)))
  await once(bot, 'spawn'); bot.chat('/bed jugar preview2'); return bot
}
async function main() {
  const a = await connect('BotQA_A'), b = await connect('BotQA_B')
  await until(() => a.lines.some(l => l.includes('Protege')), 'arena start A')
  await until(() => b.lines.some(l => l.includes('Protege')), 'arena start B')
  console.log('QA_BOT_LIVE', a.lines.filter(l => l.includes('Protege')).pop())
  await sleep(1500)
  a.chat('/bed tienda')
  await until(() => a.currentWindow && a.currentWindow.inventoryStart === 54, 'shop window', 15000)
  const w = a.currentWindow
  const counts = w.slots.slice(0, 54).filter(i => i).length
  const prod = [10, 12, 14, 16, 27, 28, 29, 30, 31, 36, 37, 38, 39, 40].filter(s => w.slots[s]).length
  console.log('QA_BOT_SHOP slots=' + counts + ' products=' + prod + '/14 window=' + w.type)
  if (prod !== 14) throw new Error('Expected 14 built-in offers, got ' + prod)
  a.closeWindow(w)
  await sleep(800)
  for (const bot of bots) bot.chat('/bed salir')
  await until(() => bots.every(bot => bot.lines.some(l => l.includes('Inventario original recuperado'))), 'inventory restored', 20000)
  console.log('QA_BOT_SMOKE_OK')
}
main().catch(e => { console.error('FAIL', e.message); for (const bot of bots) console.log(bot.username, 'lines:', bot.lines.slice(-12).join(' | ')); process.exitCode = 1 }).finally(() => bots.forEach(b => b.quit()))

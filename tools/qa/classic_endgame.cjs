const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')
const bots = []
const pause = () => new Promise(resolve => setTimeout(resolve, 100))
async function waitFor(predicate, label) {
  for (let i = 0; i < 260; i++) {
    if (predicate()) return
    await pause()
  }
  throw new Error('Timeout: ' + label)
}

async function join(name) {
  const bot = mineflayer.createBot({ username: name, host: '127.0.0.1', port: 25579,
    auth: 'offline', version: '1.21.4', physicsEnabled: false })
  bots.push(bot)
  bot.messages = []
  bot.on('messagestr', text => bot.messages.push(text))
  await once(bot, 'spawn')
  bot.chat('/bed join recovery')
  return bot
}

async function main() {
  const a = await join('EndgameQA_A')
  const b = await join('EndgameQA_B')
  await waitFor(() => a.messages.some(text => text.includes('Protege tu nexo')), 'start')
  console.log('QA_CMD rxqa endgameclock EndgameQA_A 779')
  await waitFor(() => a.messages.some(text => text.includes('camas quedan destruidas')), 'collapse')
  await waitFor(() => a.findBlocks({ matching: block => block.name.endsWith('_bed'), maxDistance: 12 }).length === 0, 'local bed removed')
  console.log('QA_CMD rxqa endgameclock EndgameQA_A 869')
  await waitFor(() => a.messages.some(text => text.includes('Fase final')), 'final phase')
  await waitFor(() => a.health < 20, 'border damage at base')
  assert.ok(b.health > 0)
  console.log('QA_CMD rxqa endgameclock EndgameQA_A 899')
  await waitFor(() => a.messages.some(text => text.includes('Fin sin ganador')), 'draw')
  await waitFor(() => a.messages.some(text => text.includes('Inventario original recuperado')), 'inventory restoration')
  console.log('QA_PASS_ENDGAME')
}
main().catch(error => { console.error(error); process.exitCode = 1 })
  .finally(() => bots.forEach(bot => bot.quit()))


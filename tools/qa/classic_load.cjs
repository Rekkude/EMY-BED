const { once } = require('node:events')
const mineflayer = require('mineflayer')
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const n = Number(process.argv[2])
const bots = []
const timeout = setTimeout(() => process.exit(1), 90000)

async function waitFor(test, label) {
  const end = Date.now() + 22000
  while (Date.now() < end) {
    if (test()) return
    await sleep(100)
  }
  throw new Error(label)
}

async function connect(arena, team) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: 25580, version: '1.21.4',
    auth: 'offline', username: 'LoadQA_' + arena + '_' + team, physicsEnabled: false
  })
  bots.push(bot)
  bot.messages = []
  bot.on('messagestr', message => bot.messages.push(message))
  await once(bot, 'spawn')
  bot.chat('/bed jugar load' + arena)
  return bot
}

async function main() {
  for (let arena = 1; arena <= n; arena++) await Promise.all([connect(arena, 1), connect(arena, 2)])
  await waitFor(() => bots.every(bot => bot.inventory.items().some(item => item.name === 'stone_sword')), 'kits')
  for (const bot of bots) bot.chat('/bed defensa')
  await waitFor(() => bots.every(bot => bot.messages.some(msg => msg.includes('colocados'))), 'defenses')
  console.log('STAGE_READY')
  await sleep(18000)
  console.log('STAGE_END')
  for (const bot of bots) bot.chat('/bed salir')
  await waitFor(() => bots.every(bot => bot.messages.some(msg => msg.includes('Inventario original recuperado'))), 'snapshots')
  console.log('STAGE_RESTORED')
}

main().catch(error => {console.error(error);process.exitCode=1}).finally(() => {
  clearTimeout(timeout)
  for (const bot of bots) bot.quit()
})

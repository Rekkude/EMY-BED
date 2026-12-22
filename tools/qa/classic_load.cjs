const { once } = require('node:events')
const mineflayer = require('mineflayer')
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const n = Number(process.argv[2])
const bots = []
const seconds = Number(process.argv[3] || 60)
const timeout = setTimeout(() => process.exit(1), (seconds + 120) * 1000)

async function waitFor(test, label) {
  const origins = bots.map(bot => bot.entity.position.clone())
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
  bot.on('kicked', reason => { console.error('KICKED', reason); process.exitCode = 1 })
  await once(bot, 'spawn')
  bot.chat('/bed jugar load' + arena)
  return bot
}

async function main() {
  for (let arena = 1; arena <= n; arena++) await Promise.all([connect(arena, 1), connect(arena, 2)])
  await waitFor(() => bots.every(bot => bot.inventory.items().some(item => item.name === 'stone_sword')), 'kits')
  for (const bot of bots) { bot.chat('/bed defensa'); await sleep(100) }
  await waitFor(() => bots.every(bot => bot.messages.some(msg => msg.includes('colocados'))), 'defenses')
  console.log('STAGE_READY')
  const origins = bots.map(bot => bot.entity.position.clone())
  const end = Date.now() + seconds * 1000
  let round = 0
  while (Date.now() < end) {
    // Controlled protocol movement, not a physics/player skill simulation.
    for (let step = 0; step < 10; step++) {
      bots.forEach((bot, index) => {
        const origin = origins[index], offset = .3 * Math.sin((round * 10 + step) * Math.PI / 10)
        bot._client.write('position', { x: origin.x + offset, y: origin.y, z: origin.z,
          onGround: true, flags: { onGround: true, hasHorizontalCollision: false } })
      })
      await sleep(50)
    }
    if (round % 8 === 0) {
      for (const bot of bots) bot.chat('/bed tienda')
      await sleep(400)
      for (const bot of bots) {
        if (bot.currentWindow?.slots[10]) await bot.clickWindow(10, 0, 0)
        if (bot.currentWindow) bot.closeWindow(bot.currentWindow)
      }
    }
    await sleep(550); round++
  }
  console.log('LOAD_ACTIONS movementCycles=' + round + ' successfulPurchases=' + bots.reduce((n,b) => n+b.messages.filter(x=>x.includes('Compra realizada')).length,0))
  console.log('STAGE_END')
  for (const bot of bots) bot.chat('/bed salir')
  await waitFor(() => bots.every(bot => bot.messages.some(msg => msg.includes('Inventario original recuperado'))), 'snapshots')
  console.log('STAGE_RESTORED')
}

main().catch(error => {console.error(error);process.exitCode=1}).finally(() => {
  clearTimeout(timeout)
  for (const bot of bots) bot.quit()
})

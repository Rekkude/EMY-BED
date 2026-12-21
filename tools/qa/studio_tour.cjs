const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')

const bot = mineflayer.createBot({
  host: '127.0.0.1', port: 25577, version: '1.21.4',
  auth: 'offline', username: 'TourQA', physicsEnabled: false
})
const messages = []
bot.on('messagestr', line => { messages.push(line); console.log(line) })
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
async function waitFor(check, label) {
  const deadline = Date.now() + 15000
  while (Date.now() < deadline) {
    if (check()) return
    await sleep(100)
  }
  throw new Error('Timeout: ' + label)
}
async function command(text, response) {
  const from = messages.length
  bot.chat(text)
  await waitFor(() => messages.slice(from).some(line => line.includes(response)), response)
}
async function run() {
  const deadline = setTimeout(() => process.exit(1), 90000)
  try {
    await once(bot, 'spawn')
    bot.chat('/gamemode spectator')
    await waitFor(() => bot.game.gameMode === 'spectator', 'spectator mode')
    await command('/bed studio edit tourlab', 'Studio: tourlab')
    await command('/bed studio2 session tourlab', 'bloqueo exclusivo adquirido')
    await command('/bed studio2 pos1', 'pos1=')
    await command('/bed studio2 pos2', 'pos2=')
    await command('/bed studio2 selection', 'preview=')
    await command('/bed studio2 release', 'Sesion de edicion liberada')
    const origin = bot.entity.position.clone()
    await command('/bed studio tour tourlab', 'Recorrido iniciado')
    await waitFor(() => bot.entity.position.distanceTo(origin) > 6, 'camera moved')
    await command('/bed studio tour tourlab', 'Recorrido cancelado')
    await waitFor(() => bot.entity.position.distanceTo(origin) < 0.25, 'camera restored on cancel')
    await command('/bed studio tour tourlab', 'Recorrido iniciado')
    await waitFor(() => messages.some(line => line.includes('Recorrido finalizado')), 'camera finished')
    await waitFor(() => bot.entity.position.distanceTo(origin) < 0.25, 'camera restored on finish')
    assert.equal(bot.game.gameMode, 'spectator')
    await command('/bed studio exit tourlab', 'Fuera del Studio')
    console.log('PASS Studio session, selection, tour cancel, completion and position restoration')
  } finally {
    clearTimeout(deadline)
    bot.quit()
  }
}
run().catch(error => { console.error(error); process.exitCode = 1 })

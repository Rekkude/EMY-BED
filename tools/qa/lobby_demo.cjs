const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')

// Lobby + prelobby HUD E2E in the isolated 25579 lab (Purpur 1.21.4):
// lobby sidebar/BossBar on login, arena switch on join, lobby restore on leave.
const PORT = Number(process.env.EMY_LAB_PORT || 25579)
const ARENA = process.env.EMY_ARENA || 'endgame2'
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const bots = []

async function waitFor(check, label, timeout = 20000) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    if (check()) return
    await sleep(100)
  }
  throw new Error('Timeout: ' + label)
}

async function connect(username) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: PORT, version: '1.21.4',
    auth: 'offline', physicsEnabled: false, username
  })
  bots.push(bot)
  bot.messages = []
  bot.scores = []
  bot.bossBars = []
  bot.objectives = []
  bot.on('messagestr', text => { bot.messages.push(text); console.log(username, text) })
  bot._client.on('packet', (data, meta) => {
    if (meta.name === 'scoreboard_score') bot.scores.push(data)
    else if (meta.name === 'boss_bar') bot.bossBars.push(data)
    else if (meta.name === 'scoreboard_objective') bot.objectives.push(data)
  })
  await once(bot, 'spawn')
  return bot
}

const sidebar = bot => bot.scores.map(packet => String(packet.itemName)).join('\n')
const bars = bot => JSON.stringify(bot.bossBars)

async function main() {
  let a = await connect('LobbyQA_A')
  await sleep(2500)
  assert.ok(a.objectives.some(o => String(o.name) === 'nexo'), 'sidebar objective on login')
  assert.ok(sidebar(a).includes('Jugadores:'), 'lobby online count')
  assert.ok(sidebar(a).includes('/bed'), 'lobby command hints')
  assert.ok(bars(a).includes('EMY-BED'), 'lobby BossBar identity')
  console.log('QA_PASS_LOBBY_HUD')

  const b = await connect('LobbyQA_B')
  a.chat('/bed jugar ' + ARENA)
  await sleep(300)
  b.chat('/bed jugar ' + ARENA)
  await waitFor(() => [a, b].every(bot => bot.messages.some(m => m.includes('Esperando jugadores'))), 'arena join')
  await sleep(1500)
  assert.ok(sidebar(a).includes(ARENA), 'prelobby sidebar shows arena')
  await waitFor(() => bars(a).includes('CLASSIC'), 'prelobby BossBar shows mode', 15000)
  console.log('QA_PASS_PRELOBBY_HUD')

  a.chat('/bed salir')
  b.chat('/bed salir')
  await waitFor(() => [a, b].every(bot => bot.messages.some(m => m.includes('Inventario original recuperado'))), 'leave arena')
  const ended = once(a, 'end')
  a.quit()
  await ended
  await sleep(500)
  a = await connect('LobbyQA_A')
  await sleep(2500)
  assert.ok(sidebar(a).includes('Jugadores:') || sidebar(a).includes('Comandos:'), 'lobby HUD restored')
  console.log('QA_PASS_LOBBY_DEMO')
}

const watchdog = setTimeout(() => { console.error('Lobby demo watchdog'); process.exit(1) }, 120000)
main().catch(error => { console.error(error); process.exitCode = 1 }).finally(() => {
  clearTimeout(watchdog)
  for (const bot of bots) { try { bot.quit() } catch (ignored) {} }
  setTimeout(() => process.exit(), 2000)
})


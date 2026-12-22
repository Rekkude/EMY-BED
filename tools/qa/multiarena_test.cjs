const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')
const { Vec3 } = require('vec3')

// Two simultaneous TEST arenas in the isolated 25579 lab: endgame2 (CLASSIC)
// and recovery (CLASSIC). Verifies independent timers, isolated nexus events,
// independent finalization, reconnect during TEST and full restore.
// QA_CMD lines are forwarded to the server console by the Python runner.
const PORT = Number(process.env.EMY_LAB_PORT || 25579)
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const bots = []

async function waitFor(check, label, timeout = 30000) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    if (check()) return
    await sleep(80)
  }
  throw new Error('Timeout: ' + label)
}

const has = (bot, text) => bot.messages.some(line => line.includes(text))
const seen = (bot, text) => bot.messages.filter(line => line.includes(text)).length

async function connect(username) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: PORT, version: '1.21.4',
    auth: 'offline', physicsEnabled: false, username
  })
  bots.push(bot)
  bot.messages = []
  bot.scores = []
  bot.on('messagestr', text => { bot.messages.push(text); console.log(username, text) })
  bot._client.on('scoreboard_score', packet => bot.scores.push(packet))
  await once(bot, 'spawn')
  return bot
}

async function joinArena(bot, arena) {
  const deadline = Date.now() + 25000
  while (Date.now() < deadline) {
    bot.messages.length = 0
    bot.chat('/bed jugar ' + arena)
    await sleep(1200)
    if (has(bot, 'Esperando jugadores') || has(bot, 'Protege tu nexo')) return
  }
  throw new Error('No se pudo entrar a ' + arena + ' con ' + bot.username)
}

async function probe(bot, action, detail = '') {
  const marker = 'QA_' + action.toUpperCase()
  const before = seen(bot, marker)
  console.log('QA_CMD rxqa ' + action + ' ' + bot.username + (detail ? ' ' + detail : ''))
  await waitFor(() => seen(bot, marker) > before, action + ' ' + detail, 8000)
}

function timer(bot) {
  const times = bot.scores
    .map(packet => String(packet.itemName).match(/Tiempo:\s*\u00a7f(\d+):(\d+)/))
    .filter(Boolean)
  if (!times.length) return -1
  const last = times[times.length - 1]
  return Number(last[1]) * 60 + Number(last[2])
}

async function main() {
  const a = await connect('MultiQA_A')
  const b = await connect('MultiQA_B')
  const c = await connect('MultiQA_C')
  const d = await connect('MultiQA_D')
  await joinArena(a, 'endgame2')
  await joinArena(b, 'endgame2')
  await joinArena(c, 'recovery')
  await joinArena(d, 'recovery')

  console.log('QA_CMD bed test iniciar endgame2')
  await waitFor(() => [a, b].every(bot => has(bot, 'Partida TEST iniciada')), 'endgame2 TEST')
  await waitFor(() => [a, b].every(bot => has(bot, 'Protege tu nexo')), 'endgame2 kit')
  await sleep(2500)
  console.log('QA_CMD bed test iniciar recovery')
  await waitFor(() => [c, d].every(bot => has(bot, 'Partida TEST iniciada')), 'recovery TEST')
  await waitFor(() => [c, d].every(bot => has(bot, 'Protege tu nexo')), 'recovery kit')
  await sleep(1200)

  const tEndgame = timer(a)
  const tRecovery = timer(c)
  console.log('QA_MULTI_TIMERS endgame2=' + tEndgame + ' recovery=' + tRecovery)
  assert.ok(tEndgame > tRecovery && tRecovery >= 0, 'independent timers: ' + tEndgame + ' vs ' + tRecovery)
  const sidebar = bot => bot.scores.map(packet => String(packet.itemName)).join('\n')
  assert.ok(sidebar(a).includes('endgame2') && !sidebar(a).includes('recovery'), 'A sees only endgame2')
  assert.ok(sidebar(c).includes('recovery') && !sidebar(c).includes('endgame2'), 'C sees only recovery')
  console.log('QA_PASS_MULTI_ISOLATION')

  // Nexus destruction in endgame2 must not reach recovery.
  await probe(a, 'tp', '46.5 121 -2.5')
  await a.equip(a.inventory.items().find(item => item.name === 'stone_sword'), 'hand')
  await waitFor(() => a.blockAt(new Vec3(46, 121, -4))?.name === 'red_bed', 'enemy bed visible', 8000)
  await a.dig(a.blockAt(new Vec3(46, 121, -4)), true).catch(error => console.log('dig ended:', error.message))
  await waitFor(() => has(a, 'Nexo del equipo 2 destruido'), 'endgame2 nexus event', 15000)
  assert.equal(seen(c, 'Nexo del equipo 2 destruido'), 0, 'recovery must not see endgame2 nexus event')
  assert.equal(seen(d, 'Nexo del equipo 2 destruido'), 0, 'recovery must not see endgame2 nexus event')
  console.log('QA_PASS_MULTI_EVENTS')

  console.log('QA_CMD bed test fin endgame2')
  await waitFor(() => [a, b].every(bot => has(bot, 'Inventario original recuperado')), 'endgame2 restore', 30000)
  await sleep(1500)
  assert.equal(seen(c, 'Inventario original recuperado'), 0, 'recovery still running after endgame2 ends')
  assert.equal(seen(d, 'Inventario original recuperado'), 0, 'recovery still running after endgame2 ends')
  await probe(c, 'state')
  console.log('QA_PASS_MULTI_INDEPENDENT_FINISH')

  // Reconnect during the still-running recovery TEST.
  const ended = once(c, 'end')
  c.quit()
  await ended
  await sleep(500)
  const c2 = await connect('MultiQA_C')
  await waitFor(() => has(c2, 'Partida recuperada'), 'recovery reconnect', 15000)
  console.log('QA_PASS_MULTI_RECONNECT')

  console.log('QA_CMD bed test fin recovery')
  await waitFor(() => [c2, d].every(bot => has(bot, 'Inventario original recuperado')), 'recovery restore', 30000)
  console.log('QA_PASS_MULTIARENA_TEST')
}

const watchdog = setTimeout(() => { console.error('Multiarena watchdog'); process.exit(1) }, 240000)
main().catch(error => { console.error(error); process.exitCode = 1 }).finally(() => {
  clearTimeout(watchdog)
  for (const bot of bots) { try { bot.quit() } catch (ignored) {} }
  setTimeout(() => process.exit(), 2000)
})

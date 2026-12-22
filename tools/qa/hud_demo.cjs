const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')

// In-game HUD verification against the running demo host (Purpur 1.21.4).
// Two protocol bots join demo_classic_2 and we inspect the real packets:
// sidebar rows (scoreboard_score), BossBar, ActionBar and chat.
const PORT = Number(process.env.EMY_HOST_PORT || 25565)
const ARENA = process.env.EMY_ARENA || 'demo_classic_2'
const bots = []
const SUFFIX = process.env.EMY_QA_SUFFIX || ''
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

async function waitFor(check, label, timeout = 30000) {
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
  bot.objectives = []
  bot.bossBars = []
  bot.titles = []
  bot.actionBars = []
  bot.on('messagestr', text => { bot.messages.push(text); console.log(username, text) })
  bot._client.on('packet', (data, meta) => {
    if (meta.name === 'scoreboard_score') bot.scores.push(data)
    else if (meta.name === 'scoreboard_objective') bot.objectives.push(data)
    else if (meta.name === 'boss_bar') bot.bossBars.push(data)
    else if (meta.name === 'set_title_text') bot.titles.push(data)
    else if (meta.name === 'action_bar') bot.actionBars.push(data)
  })
  await once(bot, 'spawn')
  return bot
}

async function main() {
  const a = await connect('HudQA_A' + SUFFIX)
  const b = await connect('HudQA_B' + SUFFIX)
  a.chat('/bed jugar ' + ARENA)
  await sleep(200)
  b.chat('/bed jugar ' + ARENA)
  await waitFor(() => [a, b].every(bot => bot.messages.some(m => m.includes('Protege tu nexo'))), 'match started')
  await sleep(3000)

  const scoreText = bot => bot.scores.map(s => String(s.itemName)).join('\n')
  assert.ok(a.objectives.some(o => String(o.name) === 'nexo'), 'sidebar objective nexo present')
  assert.ok(scoreText(a).includes('CLASSIC'), 'sidebar shows CLASSIC identity')
  assert.ok(scoreText(a).includes('Tiempo'), 'sidebar shows match clock')
  assert.ok(scoreText(a).includes('E1') && scoreText(a).includes('E2'), 'sidebar shows team board')
  assert.ok(scoreText(a).includes('Gen'), 'sidebar shows generator progress')
  assert.ok(a.bossBars.length > 0, 'CLASSIC BossBar packets present')
  assert.ok(a.bossBars.some(packet => JSON.stringify(packet).includes('CLASSIC')), 'BossBar carries CLASSIC label')
  assert.ok(a.actionBars.length > 0, 'ActionBar packet on match start')
  console.log('HUD_SIDEBAR_ROWS=' + a.scores.length)
  console.log('HUD_BOSSBAR_PACKETS=' + a.bossBars.length)
  console.log('HUD_ACTIONBAR_PACKETS=' + a.actionBars.length)

  // The BossBar must not spam identical packets every tick (dedup in CarrierFeedback).
  const before = a.bossBars.length
  await sleep(6000)
  const during = a.bossBars.length - before
  console.log('HUD_BOSSBAR_6S=' + during)
  assert.ok(during <= 12, 'BossBar updates are deduplicated (<= 4/s): ' + during)
  assert.ok(a.bossBars.some(packet => JSON.stringify(packet).includes('restantes')), 'BossBar switched from countdown to live timer')

  a.chat('/bed salir')
  b.chat('/bed salir')
  await waitFor(() => [a, b].every(bot => bot.messages.some(m => m.includes('Inventario original recuperado'))), 'inventories restored', 20000)
  console.log('HUD_INVENTORIES_RESTORED')
  console.log('QA_PASS_HUD_DEMO')
}

const watchdog = setTimeout(() => { console.error('HUD demo watchdog'); process.exit(1) }, 120000)
main().catch(error => { console.error(error); process.exitCode = 1 }).finally(() => {
  clearTimeout(watchdog)
  for (const bot of bots) { try { bot.quit() } catch (ignored) {} }
})







const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')
const { performance } = require('node:perf_hooks')
const active = new Set()
const startText = 'Protege tu nexo'
const command = text => console.log('QA_CMD ' + text)
const elapsed = player => (performance.now() - player.start) / 1000
const count = bot => bot.inventory.items().filter(i => i.name === 'diamond').reduce((n, i) => n + i.count, 0)

async function waitFor(predicate, label, seconds = 20) {
  const deadline = performance.now() + 1000 * seconds
  while (performance.now() < deadline) {
    if (predicate()) return
    await new Promise(resolve => setTimeout(resolve, 100))
  }
  throw new Error('Timeout: ' + label)
}

async function connect(player) {
  const bot = mineflayer.createBot({ username: player.name, host: '127.0.0.1', port: 25579,
    auth: 'offline', version: '1.21.4', physicsEnabled: false })
  player.bot = bot
  active.add(bot)
  bot.on('end', () => active.delete(bot))
  bot.on('messagestr', text => {
    if (text.includes(startText)) player.start = performance.now()
    if (text.includes('camas quedan destruidas')) player.collapse = elapsed(player)
    if (text.includes('El borde de la arena')) player.shrink = elapsed(player)
    if (text.includes('Fase final')) player.final = elapsed(player)
    if (text.includes('Fin sin ganador')) player.draw = elapsed(player)
    player.messages.push(text)
  })
  bot._client.on('initialize_world_border', packet => player.borders.push(packet.newDiameter))
  bot._client.on('world_border_size', packet => player.borders.push(packet.diameter))
  let previous = 20
  bot.on('health', () => {
    if (bot.health < previous) player.hits.push(performance.now())
    previous = bot.health
  })
  await once(bot, 'spawn')
}

function timed(actual, expected, label) {
  assert.ok(Math.abs(actual - expected) <= 8, label + ': ' + actual)
}

async function main() {
  const players = ['A', 'B', 'C', 'D'].map((suffix, i) => ({
    name: 'NormalEnd' + suffix, arena: i < 2 ? 'recovery' : 'endgame2',
    diamonds: i + 1, messages: [], borders: [], hits: []
  }))
  const [a, b, c, d] = players
  await Promise.all(players.map(connect))
  for (const p of players) command('give ' + p.name + ' diamond ' + p.diamonds)
  await waitFor(() => players.every(p => count(p.bot) === p.diamonds), 'fixture inventory')
  for (const p of players) p.bot.chat('/bed join ' + p.arena)
  await waitFor(() => players.every(p => p.start), 'both countdowns')
  console.log('QA_NORMAL_STARTED')
  await waitFor(() => players.every(p => p.collapse), 'natural collapse', 820)
  for (const p of players) timed(p.collapse, 780, p.name + ' collapse')
  assert.ok(players.every(p => !p.bot.findBlocks({
    matching: block => block.name.endsWith('_bed'), maxDistance: 10
  }).length), 'beds still visible')
  console.log('QA_NORMAL_COLLAPSE ' + [a.collapse, c.collapse].join(' '))
  for (const p of [a, b, c]) command('rxqa endgamecenter ' + p.name)
  await waitFor(() => [a, b, c].every(p => p.messages.some(m => m.includes('QA_CENTER'))), 'center')
  await waitFor(() => players.every(p => p.shrink), 'natural shrink', 42)
  for (const p of players) timed(p.shrink, 810, p.name + ' shrink')
  await waitFor(() => a.borders.some(size => size > 32 && size < 127), 'visible shrinking border')
  const disconnected = once(a.bot, 'end')
  a.bot.quit()
  await disconnected
  await new Promise(resolve => setTimeout(resolve, 600))
  await connect(a)
  await waitFor(() => a.messages.some(m => m.includes('Partida recuperada')), 'live reconnect')
  assert.equal(count(a.bot), 0, 'original inventory prematurely restored')
  console.log('QA_NORMAL_RECONNECTED')
  await waitFor(() => d.messages.some(m => m.includes('Eliminado')), 'border final kill', 75)
  assert.ok(d.hits.length >= 4, 'multiple damage pulses')
  for (let i = 1; i < d.hits.length; i++) {
    const interval = d.hits[i] - d.hits[i - 1]
    assert.ok(interval >= 700 && interval <= 1800, 'damage cadence: ' + interval)
  }
  assert.equal(a.hits.length + b.hits.length + c.hits.length, 0, 'border damaged center players')
  assert.ok(c.messages.some(m => m.includes('Victoria del equipo')), 'winner missing')
  console.log('QA_NORMAL_FINAL_KILL pulses=' + d.hits.length +
    ' intervalsMs=' + d.hits.slice(1).map((time, i) => Math.round(time - d.hits[i])).join(','))
  await waitFor(() => a.draw && b.draw, 'natural draw', 110)
  for (const p of [a, b]) {
    timed(p.final, 870, p.name + ' final')
    timed(p.draw, 900, p.name + ' draw')
    assert.ok(p.borders.includes(32), 'final diameter missing')
  }
  console.log('QA_NORMAL_DRAW ' + a.draw)
  await waitFor(() => players.every(p => count(p.bot) === p.diamonds &&
    p.messages.some(m => m.includes('Inventario original recuperado'))), 'original inventories')
  assert.ok(players.every(p => p.borders.at(-1) > 128), 'personal border not cleared')
  console.log('QA_PASS_ENDGAME_NORMAL')
}

const watchdog = setTimeout(() => {
  console.error('Global Endgame timeout')
  process.exit(1)
}, 980000)
main().catch(error => { console.error(error); process.exitCode = 1 })
  .finally(() => { clearTimeout(watchdog); active.forEach(bot => bot.quit()) })

const assert = require('node:assert/strict')
const { once } = require('node:events')
const mineflayer = require('mineflayer')
const phase = process.argv[2]
const bots = []
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))
const cmd = text => console.log('QA_CMD ' + text)
const hits = (bot, text) => bot.lines.filter(line => line.includes(text))

async function until(check, label, limit = 22000) {
  const deadline = Date.now() + limit
  while (Date.now() < deadline) {
    if (check()) return
    await delay(50)
  }
  throw new Error('Timeout: ' + label)
}

async function player(username, arena) {
  const bot = mineflayer.createBot({ username, host: '127.0.0.1', port: 25579,
    version: '1.21.4', auth: 'offline', physicsEnabled: false })
  bots.push(bot)
  bot.lines = []
  bot.on('messagestr', text => bot.lines.push(text))
  await once(bot, 'spawn')
  if (arena) bot.chat('/bed join ' + arena)
  return bot
}

async function sample(bot, expected) {
  const previous = hits(bot, 'QA_INC_SAMPLE').length
  cmd('rxqa incsample ' + bot.username)
  await until(() => hits(bot, 'QA_INC_SAMPLE').length > previous, 'sample')
  const line = hits(bot, 'QA_INC_SAMPLE').at(-1)
  assert.ok(line.includes('mobs=' + expected + ' other=0'), line)
  console.log(line)
}

async function main() {
  if (phase === 'restarted') {
    const bot = await player('IncQA_A')
    await sample(bot, 0)
    console.log('QA_PASS_INC_RESTART')
    return
  }
  const a = await player('IncQA_A', 'breathqa')
  await delay(250)
  const b = await player('IncQA_B', 'breathqa')
  await delay(250)
  const c = await player('IncQA_C', 'breathqa')
  const [x] = await Promise.all([player('IncQA_X', 'endgame2'), player('IncQA_Y', 'endgame2')])
  const probe = (bot, action) => cmd('rxqa incursion ' + bot.username + ' ' + action)
  await sample(a, 0)
  await until(() => hits(a, 'Protege tu nexo').length && hits(x, 'Protege tu nexo').length, 'two matches')
  if (phase === 'control') {
    await delay(10800)
  } else {
    await until(() => hits(a, 'Incursion inminente').length, 'warning')
    await until(() => hits(a, 'Incursion activa: 2').length, 'global budget and active wave')
    await delay(800)
  }
  for (let i = 0; i < 8; i++) {
    await sample(a, phase === 'control' ? 0 : 2)
    await delay(1000)
  }
  if (phase === 'control') {
    console.log('QA_PASS_INC_CONTROL')
    return
  }
  if (phase === 'restart') {
    console.log('QA_INC_RESTART_READY')
    await once(a, 'end')
    return
  }
  for (const kind of ['silverfish', 'wither_skeleton'])
    cmd('execute in minecraft:rx_breathqa run data merge entity @e[type=minecraft:' + kind + ',limit=1] {NoAI:1b}')
  await delay(300)
  probe(a, 'center')
  await until(() => hits(a, 'QA_INC_CENTER').length, 'neutral combat location')
  cmd('rxqa breath IncQA_A prime IncQA_B')
  await until(() => a.health === 4, 'controlled health')
  a.setControlState('sneak', true)
  await until(() => hits(a, 'Concentracion:').length, 'Inner Regen started')
  probe(a, 'hit')
  await until(() => a.health < 4, 'native incursion damage')
  await delay(3200)
  assert.ok(a.health < 4 && a.food === 20, 'damage interrupted Inner Regen')
  a.setControlState('sneak', false)
  cmd('rxqa breath IncQA_B bed IncQA_A')
  await until(() => hits(b, 'QA_BREATH_BED').length, 'bed removed')
  cmd('rxqa breath IncQA_A lethal IncQA_B')
  await until(() => hits(a, 'Derribado').length, 'Last Breath downed')
  probe(a, 'guard IncQA_X IncQA_B')
  await until(() => hits(a, 'QA_INC_GUARDED').length, 'downed, foreign, base and block protection')
  probe(c, 'center')
  await until(() => hits(c, 'QA_INC_CENTER').length, 'killer in neutral zone')
  probe(c, 'kill')
  await until(() => hits(c, 'QA_INC_KILLED').length, 'limited reward')
  const rewards = hits(c, 'Incursion: +').map(line => Number(line.match(/Incursion: \+(\d+)/)[1]))
  assert.equal(rewards.reduce((sum, value) => sum + value, 0), 4, 'shared reward cap is four credits')
  await sample(a, 0)
  await until(() => hits(a, 'Incursion en retirada').length, 'retreat', 35000)
  await sample(a, 0)
  a.chat('/bed leave')
  await until(() => hits(a, 'Inventario original recuperado').length, 'arena recovery')
  console.log('QA_PASS_INC_ACTIVE')
}

main().catch(error => { console.error(error); process.exitCode = 1 })
  .finally(() => bots.filter(bot => !bot._client.ended).forEach(bot => bot.quit()))

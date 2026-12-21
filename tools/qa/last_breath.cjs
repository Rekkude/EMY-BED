const assert = require('node:assert/strict')
const { once } = require('node:events')
const { performance } = require('node:perf_hooks')
const mineflayer = require('mineflayer')
const bots = []
const command = text => console.log('QA_CMD ' + text)
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))

async function until(check, label, ms = 20000) {
  const end = performance.now() + ms
  while (performance.now() < end) {
    if (check()) return
    await delay(50)
  }
  throw new Error('Timeout: ' + label)
}

async function connect(name) {
  const bot = mineflayer.createBot({ username: name, version: '1.21.4', auth: 'offline',
    host: '127.0.0.1', port: 25579, physicsEnabled: false })
  bots.push(bot)
  bot.messages = []
  bot.on('messagestr', text => bot.messages.push(text))
  await once(bot, 'spawn')
  return bot
}

const heard = (bot, text) => bot.messages.filter(message => message.includes(text)).length

async function main() {
  if (process.argv.includes('--verify-restart')) {
    const victim = await connect('BreathQA_A')
    await until(() => victim.inventory.items().some(i => i.name === 'diamond' && i.count === 2), 'restart restores original inventory')
    victim.chat('/bed join breathqa')
    await until(() => heard(victim, 'Esperando jugadores'), 'fresh match after restart')
    assert.equal(heard(victim, 'Derribado'), 0)
    victim.chat('/bed leave')
    await until(() => victim.inventory.items().some(i => i.name === 'diamond' && i.count === 2), 'fresh match exit restores inventory')
    console.log('QA_PASS_BREATH_RESTART')
    return
  }
  const [victim, enemy, helper] = await Promise.all(['BreathQA_A', 'BreathQA_B', 'BreathQA_C'].map(connect))
  for (const bot of [victim, enemy, helper]) {
    command('clear ' + bot.username)
    command('give ' + bot.username + ' diamond 2')
    await until(() => bot.inventory.items().some(i => i.name === 'diamond' && i.count === 2), 'original inventory seeded')
    bot.chat('/bed join breathqa')
    await delay(400)
  }
  await until(() => heard(victim, 'Protege tu nexo'), 'match start')
  const probe = (bot, action, other) => command('rxqa breath ' + bot.username + ' ' + action + ' ' + other.username)
  probe(enemy, 'bed', victim)
  await until(() => heard(enemy, 'QA_BREATH_BED'), 'bed removed')
  await delay(4200) // Let the existing match-start shield expire.
  probe(victim, 'lethal', enemy)
  await until(() => heard(victim, 'Derribado'), 'knockdown')
  probe(victim, 'guard', enemy)
  await until(() => heard(victim, 'QA_BREATH_GUARDED'), 'downed attack, placement and drop denied')
  victim.chat('/bed tienda')
  await until(() => heard(victim, 'Tienda disponible'), 'downed shop denied')
  victim.chat('/bed join recovery')
  await until(() => heard(victim, 'Sal del studio/partida'), 'downed arena switch denied')
  if (process.argv.includes('--prepare-restart')) {
    console.log('QA_BREATH_RESTART_READY')
    await once(victim, 'end')
    return
  }
  const matchItems = () => victim.inventory.items().map(i => [i.name, i.count]).sort()
  const previous = matchItems()
  probe(helper, 'near', victim)
  await until(() => heard(helper, 'QA_BREATH_NEAR') && helper.players[victim.username]?.entity, 'helper near')
  const rescue = () => helper.activateEntity(helper.players[victim.username].entity)
  rescue()
  await until(() => heard(helper, 'Rescatando') === 1, 'interactive rescue started')
  probe(helper, 'hit', enemy)
  await delay(3200)
  assert.equal(heard(victim, 'Rescatado'), 0, 'damage interrupted rescue')
  probe(helper, 'prime', enemy)
  await until(() => helper.health === 4 && heard(helper, 'QA_REGEN_PRIMED'), 'prime helper concentration')
  helper.setControlState('sneak', true)
  await until(() => heard(helper, 'Concentracion:'), 'helper concentrating')
  rescue()
  await until(() => heard(helper, 'Rescatando') === 2, 'interactive retry')
  const start = performance.now()
  await until(() => heard(victim, 'Rescatado con 1 HP'), 'revived')
  const rescueMs = Math.round(performance.now() - start)
  assert.ok(rescueMs >= 2700 && rescueMs <= 3300, 'rescue duration: ' + rescueMs)
  assert.equal(victim.health, 1)
  await delay(250)
  assert.equal(helper.health, 4, 'rescue cancelled healing')
  assert.equal(helper.food, 20, 'rescue did not charge hunger')
  assert.equal(helper.entity.effects[helper.registry.effectsByName.Slowness.id], undefined, 'concentration slow expired')
  helper.setControlState('sneak', false)
  console.log('QA_PASS_RESCUE_REGEN_OVERLAP')
  assert.deepEqual(matchItems(), previous)
  probe(victim, 'lethal', enemy)
  await until(() => heard(victim, 'Eliminado'), 'second death final')
  assert.equal(heard(victim, 'Derribado'), 1)
  victim.chat('/bed leave')
  await until(() => victim.inventory.items().some(i => i.name === 'diamond' && i.count === 2), 'original inventory restored')
  console.log('QA_PASS_LAST_BREATH rescueMs=' + rescueMs)
}

main().catch(error => { console.error(error); process.exitCode = 1 })
  .finally(() => bots.forEach(bot => bot.quit()))

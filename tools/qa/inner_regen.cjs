const assert = require('node:assert/strict')
const { once } = require('node:events')
const { performance } = require('node:perf_hooks')
const mineflayer = require('mineflayer')
const bots = []
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))
const command = text => console.log('QA_CMD ' + text)

async function until(check, label, ms = 20000) {
  const deadline = performance.now() + ms
  while (performance.now() < deadline) {
    if (check()) return
    await delay(50)
  }
  throw new Error('Timeout: ' + label)
}

async function connect(username, join = true) {
  const bot = mineflayer.createBot({ username, host: '127.0.0.1', port: 25579,
    auth: 'offline', version: '1.21.4', physicsEnabled: false })
  bots.push(bot)
  bot.messages = []
  bot.on('messagestr', message => bot.messages.push(message))
  await once(bot, 'spawn')
  if (join) bot.chat('/bed join breathqa')
  return bot
}

async function main() {
  const [player, enemy] = await Promise.all(['RegenQA_A', 'RegenQA_B'].map(name => connect(name)))
  const heard = text => player.messages.filter(message => message.includes(text)).length
  await until(() => heard('Protege tu nexo'), 'match start')
  await delay(4000)
  command('rxqa breath RegenQA_A prime RegenQA_B')
  await until(() => player.health === 4 && heard('QA_REGEN_PRIMED'), 'controlled health and vanilla denied')
  await delay(3200)
  assert.equal(player.health, 4, 'vanilla did not heal while idle')
  assert.equal(player.food, 20)
  const pulses = []
  let lastHealth = player.health
  player.on('health', () => {
    if (player.health > lastHealth) pulses.push([performance.now(), player.health, player.food])
    lastHealth = player.health
  })
  const slowId = player.registry.effectsByName.Slowness.id
  let slow = false
  player._client.on('entity_effect', packet => {
    if (packet.entityId === player.entity.id && packet.effectId === slowId && packet.amplifier === 1) slow = true
  })
  const crouch = flag => player.setControlState('sneak', flag)
  const start = performance.now()
  crouch(true)
  await until(() => heard('Concentracion:') === 1, 'modern Shift input')
  console.log('QA_REGEN_STARTED')
  await until(() => pulses.length === 5, 'five paid pulses')
  assert.ok(slow, 'Slowness II emitted')
  assert.ok(pulses[0][0] - start >= 2700 && pulses[0][0] - start <= 3400, 'three second concentration')
  assert.deepEqual(pulses.map(([, hp, food]) => [hp, food]), [[6, 18], [8, 16], [10, 14], [12, 12], [14, 10]])
  const intervals = pulses.slice(1).map(([at], i) => Math.round(at - pulses[i][0]))
  assert.ok(intervals.every(ms => ms >= 1800 && ms <= 2200), 'two-second cadence: ' + intervals)
  console.log('QA_REGEN_PAID intervalsMs=' + intervals.join(','))
  await delay(2200)
  assert.equal(pulses.length, 5, 'five-heart cap')
  crouch(false)
  await delay(150)
  crouch(true)
  await delay(400)
  assert.equal(heard('Concentracion:'), 1, 'cooldown blocks restart')
  crouch(false)
  await delay(5700)
  crouch(true)
  await until(() => heard('Concentracion:') === 2, 'restart after cooldown')
  const { x, y, z } = player.entity.position
  player._client.write('position', { x: x + 0.25, y, z, flags: { onGround: true } })
  await delay(3300)
  assert.equal(pulses.length, 5, 'movement interrupts concentration')
  crouch(false)
  await delay(4900)
  crouch(true)
  await until(() => heard('Concentracion:') === 3, 'restart after movement')
  command('rxqa breath RegenQA_A hit RegenQA_B')
  await until(() => player.health < 14, 'actual damage received')
  await delay(3300)
  assert.equal(pulses.length, 5, 'damage interrupts concentration')
  assert.equal(player.food, 10, 'cancelled attempts are not charged')
  crouch(false)
  await delay(4900)
  const legacyShift = flag => command('rxqa breath RegenQA_A legacyshift RegenQA_B ' + flag)
  legacyShift(true)
  await until(() => heard('Concentracion:') === 4 && player.entity.effects[slowId], 'legacy Shift and slow')
  legacyShift(false)
  await delay(3300)
  assert.equal(pulses.length, 5, 'legacy release cancelled healing')
  assert.equal(player.entity.effects[slowId], undefined, 'legacy release clears slow')
  await delay(4900)
  legacyShift(true)
  await until(() => heard('Concentracion:') === 5 && player.entity.effects[slowId], 'legacy starts again')
  command('rxqa breath RegenQA_A lethal RegenQA_B')
  await until(() => heard('Nexo activo') && player.health === 20 && !player.entity.effects[slowId], 'defeat clears slow and concentration')
  legacyShift(false)
  await delay(8400)
  command('rxqa breath RegenQA_A prime RegenQA_B')
  await until(() => player.health === 4 && heard('QA_REGEN_PRIMED') === 2, 'prime for disconnect')
  legacyShift(true)
  await until(() => heard('Concentracion:') === 6 && player.entity.effects[slowId], 'active concentration before quit')
  const disconnected = once(player, 'end')
  player.quit()
  await disconnected
  const returned = await connect(player.username, false)
  assert.equal(returned.health, 20, 'original health restored on reconnect')
  assert.equal(returned.food, 20, 'original hunger restored on reconnect')
  assert.equal(returned.entity.effects[slowId], undefined, 'no slow after reconnect')
  console.log('QA_PASS_REGEN_CLEANUP')
  console.log('QA_PASS_INNER_REGEN firstMs=' + Math.round(pulses[0][0] - start) + ' intervalsMs=' + intervals.join(','))
}

main().catch(error => { console.error(error); process.exitCode = 1 })
  .finally(() => bots.filter(bot => !bot._client.ended).forEach(bot => bot.quit()))

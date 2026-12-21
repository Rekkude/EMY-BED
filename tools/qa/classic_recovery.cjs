const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')
const bots = new Set()
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

async function waitFor(check, label, timeout = 25000) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    if (check()) return
    await sleep(100)
  }
  throw new Error('Timeout: ' + label)
}

async function connect(username) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: 25579, version: '1.21.4',
    auth: 'offline', physicsEnabled: false, username
  })
  bots.add(bot)
  bot.messages = []
  bot.on('messagestr', text => { bot.messages.push(text); console.log(username, text) })
  await once(bot, 'spawn')
  return bot
}

async function disconnect(bot) {
  const ended = once(bot, 'end')
  bot.quit()
  await ended
  bots.delete(bot)
  await sleep(500)
}

const count = (bot, item) => bot.inventory.items()
  .filter(stack => stack.name === item).reduce((sum, stack) => sum + stack.count, 0)
const command = text => console.log('QA_CMD ' + text)

async function main() {
  let [a, b] = await Promise.all(['RecoveryQA_A', 'RecoveryQA_B'].map(connect))
  if (process.argv[2] === 'after') {
    await waitFor(() => count(a, 'diamond') === 3 && count(b, 'diamond') === 5, 'original inventories after process kill')
    assert.equal(count(a, 'stone_sword') + count(b, 'stone_sword'), 0)
    console.log('PASS crash originals and no match kit')
    return
  }
  command('clear RecoveryQA_A')
  command('clear RecoveryQA_B')
  command('give RecoveryQA_A diamond 3')
  command('give RecoveryQA_B diamond 5')
  await waitFor(() => count(a, 'diamond') === 3 && count(b, 'diamond') === 5, 'seed originals')
  a.chat('/bed jugar recovery')
  await waitFor(() => a.messages.some(text => text.includes('Equipo 1')), 'first team')
  b.chat('/bed jugar recovery')
  await waitFor(() => count(a, 'stone_sword') === 1 && count(b, 'stone_sword') === 1, 'match started')
  const position = a.entity.position.clone()
  a.chat('/bed defensa')
  await waitFor(() => a.messages.some(text => text.includes('Defensa completa:')), 'journaled defense')
  const wool = count(a, 'white_wool')
  assert.equal(wool, 24)
  await disconnect(a)
  a = await connect('RecoveryQA_A')
  await waitFor(() => a.messages.some(text => text.includes('Partida recuperada')), 'reattach')
  assert.equal(count(a, 'diamond'), 0)
  assert.equal(count(a, 'stone_sword'), 1)
  assert.equal(count(a, 'white_wool'), wool)
  assert.ok(a.entity.position.distanceTo(position) < 0.25)
  console.log('PASS reconnect preserves team state, position and exact match inventory')

  if (process.argv[2] === 'expiry') {
    await disconnect(b)
    await waitFor(() => a.messages.some(text => text.includes('Victoria del equipo 1')), 'disconnect expiry', 40000)
    b = await connect('RecoveryQA_B')
    await waitFor(() => count(b, 'diamond') === 5, 'expired original inventory')
    assert.equal(count(b, 'stone_sword'), 0)
    console.log('PASS reconnect expiry forfeits and restores original inventory')
    return
  }
  console.log('CRASH_READY')
  await sleep(60000)
}

const watchdog = setTimeout(() => process.exit(1), 115000)
main().catch(error => { console.error(error); process.exitCode = 1 }).finally(() => {
  clearTimeout(watchdog)
  for (const bot of bots) bot.quit()
})

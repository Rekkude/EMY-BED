const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')

// Menu navigation + TEST mode E2E for the isolated 25579 lab (Purpur 1.21.4).
// QA-only: lines starting with QA_CMD are forwarded to the server console by
// the Python runner, so no RCON or extra plugin is needed.
const PORT = Number(process.env.EMY_LAB_PORT || 25579)
const ARENA = process.env.EMY_ARENA || 'endgame2'
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
const bots = []

async function waitFor(check, label, timeout = 20000) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    if (check()) return
    await sleep(80)
  }
  throw new Error('Timeout: ' + label)
}

const has = (bot, text) => bot.messages.some(line => line.includes(text))

async function connect(username) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: PORT, version: '1.21.4',
    auth: 'offline', physicsEnabled: false, username
  })
  bots.push(bot)
  bot.messages = []
  bot.on('messagestr', text => { bot.messages.push(text); console.log(username, text) })
  await once(bot, 'spawn')
  return bot
}

async function click(bot, slot) {
  assert.ok(bot.currentWindow, 'menu open before clicking slot ' + slot)
  await bot.clickWindow(slot, 0, 0).catch(error => console.log('click', slot, 'ignored:', error.message))
  await sleep(250)
}

async function main() {
  const a = await connect('MenuQA_A')
  a.chat('/bed')
  await waitFor(() => a.currentWindow && a.currentWindow.inventoryStart === 27, 'main menu')
  assert.ok(a.currentWindow.slots[10], 'Jugar button present')
  await click(a, 10)
  await waitFor(() => a.currentWindow && a.currentWindow.slots[13] && a.currentWindow.slots[16], 'mode menu')
  await click(a, 10)
  await waitFor(() => a.currentWindow && a.currentWindow.inventoryStart === 54, 'classic arena menu')
  const arenaButtons = a.currentWindow.slots.slice(0, 45).filter(Boolean).length
  assert.ok(arenaButtons > 0, 'arena list has entries: ' + arenaButtons)
  await click(a, 45)
  await waitFor(() => a.currentWindow && a.currentWindow.inventoryStart === 54, 'refreshed arena menu')
  await click(a, 49)
  await waitFor(() => a.currentWindow && a.currentWindow.slots[13], 'back to modes')
  await click(a, 22)
  await waitFor(() => a.currentWindow && a.currentWindow.slots[14], 'back to main')
  await click(a, 14)
  await waitFor(() => a.currentWindow && a.currentWindow.slots[10], 'preferences menu')
  const before = JSON.stringify(a.currentWindow.slots[10])
  await click(a, 10)
  await waitFor(() => JSON.stringify(a.currentWindow.slots[10]) !== before, 'visual profile cycled')
  await click(a, 26)
  await waitFor(() => a.currentWindow && a.currentWindow.slots[10], 'back from preferences')
  await click(a, 26)
  await waitFor(() => a.currentWindow === null, 'menu closed')
  console.log('QA_PASS_MENU_NAV')

  a.chat('/bed jugar ' + ARENA)
  await waitFor(() => has(a, 'Esperando jugadores'), 'joined arena')
  await sleep(3000)
  assert.ok(!has(a, 'Protege tu nexo'), 'one player must not start a normal match')
  a.chat('/bed test iniciar ' + ARENA)
  await waitFor(() => has(a, 'Sin permiso'), 'test command is admin-only')
  console.log('QA_CMD bed test iniciar ' + ARENA)
  await waitFor(() => has(a, 'Partida TEST iniciada'), 'test match started', 30000)
  await waitFor(() => has(a, 'Protege tu nexo'), 'test kit delivered', 10000)
  assert.equal(a.inventory.items().filter(i => i.name === 'stone_sword').length, 1, 'test kit sword')
  console.log('QA_PASS_TEST_START')
  console.log('QA_CMD bed test fin ' + ARENA)
  await waitFor(() => has(a, 'Inventario original recuperado'), 'inventory restored', 30000)
  console.log('QA_PASS_TEST_FINISH')
  await sleep(4000)

  // Two-player TEST with reconnect.
  const b = await connect('MenuQA_B')
  const reset = (...list) => list.forEach(bot => { bot.messages.length = 0 })
  const joinArena = async bot => {
    const deadline = Date.now() + 25000
    while (Date.now() < deadline) {
      bot.messages.length = 0
      bot.chat('/bed jugar ' + ARENA)
      await sleep(1200)
      if (has(bot, 'Esperando jugadores') || has(bot, 'Protege tu nexo')) return
    }
    throw new Error('No se pudo entrar a ' + ARENA)
  }
  reset(a, b)
  await joinArena(a)
  await joinArena(b)
  console.log('QA_CMD bed test iniciar ' + ARENA)
  await waitFor(() => [a, b].every(bot => has(bot, 'Partida TEST iniciada')), 'two-player TEST', 30000)
  await waitFor(() => [a, b].every(bot => has(bot, 'Protege tu nexo')), 'two-player TEST kit', 10000)
  console.log('QA_PASS_TEST_TWO_START')
  const quitPosition = b.entity.position.clone()
  const ended = once(b, 'end')
  b.quit()
  await ended
  await sleep(500)
  const b2 = await connect('MenuQA_B')
  await waitFor(() => has(b2, 'Partida recuperada'), 'TEST reconnect', 15000)
  await waitFor(() => b2.entity.position.distanceTo(quitPosition) < 0.5, 'TEST reconnect position', 5000)
  console.log('QA_PASS_TEST_RECONNECT')
  reset(a, b2)
  console.log('QA_CMD bed test fin ' + ARENA)
  await waitFor(() => [a, b2].every(bot => has(bot, 'Inventario original recuperado')), 'two-player restore', 30000)
  console.log('QA_PASS_TEST_TWO_FINISH')
  await sleep(4000)

  // Natural FINISHED path during TEST: the last member leaves; stats must stay untouched.
  reset(a)
  await joinArena(a)
  console.log('QA_CMD bed test iniciar ' + ARENA)
  await waitFor(() => has(a, 'Partida TEST iniciada'), 'natural TEST start', 30000)
  a.chat('/bed salir')
  await waitFor(() => has(a, 'Inventario original recuperado'), 'natural finish restore', 20000)
  console.log('QA_PASS_TEST_NATURAL')
  console.log('QA_PASS_MENU_DEMO')
}

const watchdog = setTimeout(() => { console.error('Menu demo watchdog'); process.exit(1) }, 280000)
main().catch(error => { console.error(error); process.exitCode = 1 }).finally(() => {
  clearTimeout(watchdog)
  for (const bot of bots) { try { bot.quit() } catch (ignored) {} }
  setTimeout(() => process.exit(), 2000)
})


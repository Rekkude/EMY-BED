const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')

// Dynamic permission audit in the isolated 25579 lab. The QA probe grants and
// revokes recodex.bedwars.admin at runtime (like an external permission provider)
// so the plugin's real checks are exercised for player, admin and console paths.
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
const seen = (bot, text) => bot.messages.filter(line => line.includes(text)).length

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

async function expectMessage(bot, text, label) {
  const before = seen(bot, text)
  await waitFor(() => seen(bot, text) > before, label, 8000)
}

async function joinArena(bot) {
  const deadline = Date.now() + 25000
  while (Date.now() < deadline) {
    bot.messages.length = 0
    bot.chat('/bed jugar ' + ARENA)
    await sleep(1200)
    if (has(bot, 'Esperando jugadores') || has(bot, 'Protege tu nexo')) return
  }
  throw new Error('No se pudo entrar a ' + ARENA)
}

async function main() {
  const a = await connect('PermQA_A')

  // Player without admin: GUI and TEST command are denied.
  a.chat('/bed admin')
  await expectMessage(a, 'Sin permiso', 'admin menu denied')
  a.chat('/bed jugar ' + ARENA)
  await waitFor(() => has(a, 'Esperando jugadores'), 'joined arena')
  a.chat('/bed test iniciar ' + ARENA)
  await expectMessage(a, 'Sin permiso', 'test command denied')

  // Runtime grant, equivalent to an external permission provider.
  console.log('QA_CMD rxqa perm PermQA_A recodex.bedwars.admin true')
  await sleep(1200)
  a.chat('/bed admin')
  await waitFor(() => a.currentWindow && a.currentWindow.inventoryStart === 27, 'admin menu granted', 10000)
  a.closeWindow(a.currentWindow)
  console.log('QA_PASS_PERMISSION_MENU')

  a.chat('/bed test iniciar ' + ARENA)
  await expectMessage(a, 'Partida TEST iniciada', 'admin test start')
  console.log('QA_PASS_PERMISSION_TEST_START')

  console.log('QA_CMD bed test fin ' + ARENA)
  await expectMessage(a, 'Inventario original recuperado', 'test finished')

  // Native fallback: no external provider installed.
  a.chat('/bed permisos info')
  await expectMessage(a, 'EMY-BED nativo', 'native provider reported')
  a.chat('/bed permisos grant PermQA_A recodex.bedwars.test')
  await expectMessage(a, 'Concedido', 'native grant')
  console.log('QA_CMD rxqa perm PermQA_A recodex.bedwars.admin false')
  await sleep(1200)
  await joinArena(a)
  a.chat('/bed test iniciar ' + ARENA)
  await expectMessage(a, 'Partida TEST iniciada', 'native permission start')
  console.log('QA_PASS_PERMISSION_NATIVE')
  console.log('QA_CMD bed test fin ' + ARENA)
  await expectMessage(a, 'Inventario original recuperado', 'native test finished')

  console.log('QA_CMD rxqa perm PermQA_A recodex.bedwars.admin true')
  await sleep(1200)
  a.chat('/bed permisos revoke PermQA_A recodex.bedwars.test')
  await expectMessage(a, 'Revocado', 'native revoke')
  console.log('QA_CMD rxqa perm PermQA_A recodex.bedwars.admin false')
  await sleep(1200)
  a.chat('/bed test iniciar ' + ARENA)
  await expectMessage(a, 'Sin permiso', 'test command revoked')
  a.chat('/bed admin')
  await expectMessage(a, 'Sin permiso', 'admin menu revoked')
  console.log('QA_PASS_PERMISSIONS')
}

const watchdog = setTimeout(() => { console.error('Permissions watchdog'); process.exit(1) }, 120000)
main().catch(error => { console.error(error); process.exitCode = 1 }).finally(() => {
  clearTimeout(watchdog)
  for (const bot of bots) { try { bot.quit() } catch (ignored) {} }
  setTimeout(() => process.exit(), 2000)
})


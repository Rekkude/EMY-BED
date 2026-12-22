const assert = require('node:assert/strict')
const { once } = require('node:events')
const mineflayer = require('mineflayer')
const bots = []
const sleep = ms => new Promise(r => setTimeout(r, ms))
async function until(fn, label, ms = 22000) {
  const deadline = Date.now() + ms
  while (Date.now() < deadline) { if (fn()) return; await sleep(50) }
  throw new Error('Timeout: ' + label)
}
async function connect(name) {
  const bot = mineflayer.createBot({ username: name, version: '1.21.4', host: '127.0.0.1', port: 25579, auth: 'offline', physicsEnabled: false })
  bots.push(bot); bot.lines = []; bot.packets = []
  bot.on('messagestr', text => bot.lines.push(text))
  bot._client.on('packet', (data, meta) => { if (['boss_bar', 'sound_effect', 'scoreboard_score'].includes(meta.name)) bot.packets.push(meta.name) })
  await once(bot, 'spawn'); bot.chat('/bed join endgame2'); return bot
}
async function fixture(bot, action, detail = '') {
  const marker = 'QA_PREVIEW_' + action.toUpperCase()
  const n = bot.lines.filter(l => l.includes(marker)).length
  console.log('QA_CMD rxqa preview ' + bot.username + ' ' + action + ' ' + detail)
  await until(() => bot.lines.filter(l => l.includes(marker)).length > n, action + ' ' + detail)
}
async function main() {
  const a = await connect('PreviewQA_A'), b = await connect('PreviewQA_B')
  await until(() => a.lines.some(l => l.includes('Protege tu nexo')), 'start')
  await fixture(a, 'fund'); a.chat('/bed tienda')
  await until(() => a.currentWindow?.inventoryStart === 54, 'shop opens')
  await a.clickWindow(0, 0, 0)
  const products = [[27, 'oak_planks', 16], [28, 'end_stone', 12], [29, 'glass', 4], [30, 'obsidian', 4],
    [31, 'ladder', 8], [36, 'iron_pickaxe', 1], [37, 'iron_axe', 1], [38, 'shears', 1], [39, 'bow', 1], [40, 'arrow', 8]]
  for (const [slot, name, quantity] of products) {
    await fixture(a, 'fund'); await sleep(250)
    await a.clickWindow(slot, 0, 0)
    await until(() => a.currentWindow.slots.slice(54).some(i => i?.name === name && i.count === quantity), 'purchase ' + name)
  }
  await fixture(a, 'invalid')
  await until(() => !a.currentWindow.slots[27] && !a.currentWindow.slots[39], 'invalid config hides offers')
  await fixture(a, 'valid')
  await until(() => a.currentWindow.slots[27] && a.currentWindow.slots[39], 'valid offers recover')
  await fixture(a, 'rollback')
  console.log('QA_PASS_PREVIEW_CATALOG_10')
  a.closeWindow(a.currentWindow)
  for (const facing of ['NORTH', 'SOUTH', 'EAST', 'WEST']) for (const material of ['WHITE_WOOL', 'OAK_PLANKS', 'END_STONE', 'GLASS', 'OBSIDIAN']) {
    await sleep(100); await fixture(a, 'defense', material + ' ' + facing)
  }
  console.log('QA_PASS_PREVIEW_DEFENSE_20')
  await fixture(a, 'context'); await until(() => a.currentWindow?.inventoryStart === 9, 'context menu packet')
  a.closeWindow(a.currentWindow)
  await fixture(a, 'bow', b.username)
  await sleep(500)
  await a.lookAt(b.entity.position.offset(0, 1.2, 0), true)
  a.activateItem(); await sleep(1200); a.deactivateItem()
  await until(() => b.health < 20, 'native bow damage')
  console.log('QA_PASS_PREVIEW_NATIVE_BOW health=' + b.health)
  await sleep(2200); await fixture(a, 'cleanup')
  assert.ok(a.packets.includes('boss_bar'), 'BossBar packet')
  assert.ok(a.packets.includes('sound_effect'), 'native sound packet')
  assert.ok(a.packets.includes('scoreboard_score'), 'sidebar packet')
  for (const bot of bots) bot.chat('/bed salir')
  await until(() => bots.every(bot => bot.lines.some(l => l.includes('Inventario original recuperado'))), 'restored')
  console.log('QA_PREVIEW_COMPLETE')
}
main().catch(e => { console.error(e); process.exitCode = 1 }).finally(() => bots.forEach(b => b.quit()))

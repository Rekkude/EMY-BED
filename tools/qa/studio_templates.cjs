const mineflayer = require('mineflayer')
const { once } = require('node:events')
const { Vec3 } = require('vec3')
const bot = mineflayer.createBot({host: '127.0.0.1', port: 25577, version: '1.21.4',
  auth: 'offline', username: 'TourQA', physicsEnabled: false})
const lines = []
bot.on('messagestr', text => { lines.push(text); console.log(text) })
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
async function wait(check, label) {
  const end = Date.now() + 12000
  while (Date.now() < end) {
    if (check()) return
    await sleep(100)
  }
  throw new Error('Timeout: ' + label)
}
async function cmd(text, marker) {
  const offset = lines.length
  bot.chat(text)
  await wait(() => lines.slice(offset).some(line => line.includes(marker)), marker)
}
async function menu(slot, marker) {
  bot.chat('/bed studio wizard templateqa')
  await wait(() => bot.currentWindow, 'editor menu')
  const offset = lines.length
  await bot.clickWindow(slot, 0, 0)
  if (marker) await wait(() => lines.slice(offset).some(line => line.includes(marker)), marker)
}
async function run() {
  try {
    await once(bot, 'spawn')
    if (bot.game.gameMode !== 'creative') {
      bot.chat('/gamemode creative')
      await wait(() => bot.game.gameMode === 'creative', 'creative')
    }
    await cmd('/bed studio edit templateqa', 'Studio: templateqa')
    bot.chat('/setblock 2 121 2 minecraft:stone')
    await wait(() => bot.blockAt(new Vec3(2,121,2))?.name === 'stone', 'capture fixture')
    bot.chat('/tp @s 2.5 121 2.5 0 0')
    await wait(() => bot.entity.position.distanceTo(new Vec3(2.5,121,2.5)) < .2, 'fixture position')
    await menu(40, 'pos1=')
    await menu(41, 'pos2=')
    await cmd('/bed studio2 capture qa_island', 'Capturada: 1')
    await cmd('/bed studio2 save', 'Plantilla guardada')
    await menu(46)
    await wait(() => bot.currentWindow?.slots[0]?.name === 'book', 'template list')
    const offset = lines.length
    await bot.clickWindow(0,0,0)
    await wait(() => lines.slice(offset).some(line => line.includes('Plantilla cargada')), 'load from menu')
    await menu(42,'Vista previa: 1')
    await menu(43,'Plantilla aplicada: 1')
    await wait(() => bot.blockAt(new Vec3(2,121,5))?.name === 'stone', 'world updated')
    await menu(44,'Aplicacion deshecha')
    await wait(() => bot.blockAt(new Vec3(2,121,5))?.name === 'air', 'undo restored air')
    await menu(42,'Vista previa: 1')
    await menu(43,'Plantilla aplicada: 1')
    await menu(53,'Publicada:')
    console.log('PASS template capture, save, menu load, preview, apply, undo and publish')
  } finally {
    bot.quit()
  }
}
const timeout = setTimeout(() => process.exit(1), 130000)
run().catch(error => {console.error(error);process.exitCode=1}).finally(() => clearTimeout(timeout))

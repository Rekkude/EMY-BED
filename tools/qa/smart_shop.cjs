const assert = require('node:assert/strict')
const { once } = require('node:events')
const mineflayer = require('mineflayer')
const bots = []
const delay = ms => new Promise(resolve => setTimeout(resolve, ms))
const mode = process.argv[2]
const arena = mode === 'classic' ? 'endgame2' : 'breathqa'
const windowSize = 27

async function until(check, label, ms = 18000) {
  const deadline = Date.now() + ms
  while (Date.now() < deadline) {
    if (check()) return
    await delay(50)
  }
  throw new Error('Timeout: ' + label)
}

async function connect(username, join = true) {
  const bot = mineflayer.createBot({ username, version: '1.21.4', host: '127.0.0.1',
    port: 25579, auth: 'offline', physicsEnabled: false })
  bots.push(bot)
  bot.lines = []
  bot.on('messagestr', text => bot.lines.push(text))
  await once(bot, 'spawn')
  if (join) bot.chat('/bed join ' + arena)
  return bot
}

const probe = (bot, action, detail = '') => console.log('QA_CMD rxqa shop ' + bot.username + ' ' + action + (detail ? ' ' + detail : ''))
const matches = (bot, text) => bot.lines.filter(line => line.includes(text))
const count = (bot, material) => {
  const origin = bot.currentWindow
  const stacks = origin ? origin.slots.slice(windowSize, windowSize + 36) : bot.inventory.items()
  return stacks.filter(i => i?.name === material).reduce((a, i) => a + i.count, 0)
}

async function fixture(bot, action, detail) {
  const marker = 'QA_SHOP_' + action.toUpperCase()
  const before = matches(bot, marker).length
  probe(bot, action, detail)
  await until(() => matches(bot, marker).length > before, action)
}

async function credits(bot) {
  const marker = 'QA_SHOP_CREDITS_'
  const before = matches(bot, marker).length
  probe(bot, 'credits')
  await until(() => matches(bot, marker).length > before, 'credit balance')
  return Number(matches(bot, marker).at(-1).split(marker)[1])
}

async function main() {
  const shopper = await connect('ShopQA_A')
  await connect('ShopQA_B')
  await until(() => matches(shopper, 'Protege tu nexo').length, 'match start')
  await fixture(shopper, mode === 'classic' ? 'full' : 'empty')
  const open = async () => {
    shopper.chat('/bed tienda')
    await until(() => shopper.currentWindow?.inventoryStart === windowSize, 'shop opens')
  }
  const click = async (slot, button = 0, kind = 0) => {
    await delay(230)
    assert.ok(shopper.currentWindow.slots[slot], 'slot ' + slot)
    await shopper.clickWindow(slot, button, kind)
  }
  const paid = async (slot, button = 0, kind = 0) => {
    const before = matches(shopper, 'Compra realizada').length
    await click(slot, button, kind)
    await until(() => matches(shopper, 'Compra realizada').length > before, 'purchase receipt')
  }

  await open()
  if (mode === 'classic') {
    await click(0)
    const window = shopper.currentWindow
    await fixture(shopper, 'indicators', 'single')
    const failed = matches(shopper, 'Inventario lleno').length
    await click(10)
    await until(() => matches(shopper, 'Inventario lleno').length > failed, 'full inventory denies')
    assert.equal(count(shopper, 'iron_ingot'), 5)
    assert.equal(count(shopper, 'white_wool'), 0)

    await fixture(shopper, 'exact')
    await paid(10)
    await until(() => count(shopper, 'white_wool') === 32, 'payment slot reused')
    assert.equal(count(shopper, 'iron_ingot'), 0)

    await fixture(shopper, 'merge')
    await paid(10)
    await until(() => count(shopper, 'white_wool') === 64, 'merge delivery')
    assert.equal(count(shopper, 'iron_ingot'), 1)
    await fixture(shopper, 'funded')
    await paid(10, 0, 1)
    await until(() => count(shopper, 'white_wool') === 128, 'shift bulk x4')
    assert.equal(count(shopper, 'iron_ingot'), 8)
    const denied = matches(shopper, 'Recursos insuficientes').length
    await click(10, 0, 1)
    await until(() => matches(shopper, 'Recursos insuficientes').length > denied, 'unaffordable bulk')
    assert.equal(count(shopper, 'iron_ingot'), 8)
    assert.equal(count(shopper, 'white_wool'), 128)

    await paid(8)
    await until(() => count(shopper, 'iron_ingot') === 4, 'restock debits')
    assert.equal(count(shopper, 'white_wool'), 160)
    await delay(230)
    await fixture(shopper, 'double')
    assert.equal(count(shopper, 'white_wool'), 160)
    await fixture(shopper, 'funded')
    await delay(230)
    const before = matches(shopper, 'Compra realizada').length
    await fixture(shopper, 'spam')
    await until(() => count(shopper, 'white_wool') === 32, 'single delivery under funded spam')
    assert.equal(matches(shopper, 'Compra realizada').length - before, 1)
    assert.equal(count(shopper, 'iron_ingot'), 20)
    await fixture(shopper, 'indicators', 'bulk')
    await click(3)
    await until(() => !shopper.currentWindow.slots[12], 'favorites filter')
    if (shopper.currentWindow.slots[10]) {
      await click(10, 1)
      await until(() => !shopper.currentWindow.slots[10], 'favorite removed')
    }
    await click(0)
    await until(() => shopper.currentWindow.slots[12], 'all products')
    await click(10, 1)
    await click(3)
    await until(() => shopper.currentWindow.slots[10] && !shopper.currentWindow.slots[12], 'favorite saved and filtered')
    assert.equal(shopper.currentWindow, window, 'same open inventory window')
    console.log('QA_PASS_SMART_SHOP_CLASSIC')
  } else {
    await until(() => shopper.currentWindow.slots[10] && !shopper.currentWindow.slots[12], 'last category restored after restart')
    const balance = await credits(shopper)
    await paid(10)
    await until(() => count(shopper, 'white_wool') === 32, 'BLITZ delivery')
    assert.equal(await credits(shopper), balance - 6)
    const closed = once(shopper, 'end')
    shopper.quit()
    await closed
    await delay(500)
    const back = await connect(shopper.username, false)
    await delay(300)
    assert.equal(count(back, 'white_wool'), 0, 'reconnect did not retain purchased match stock')
    assert.equal(back.currentWindow, null, 'stale shop closed on reconnect')
    console.log('QA_PASS_SMART_SHOP_BLITZ')
  }
}
main().catch(error => { console.error(error); process.exitCode = 1 })
  .finally(() => bots.filter(bot => !bot._client.ended).forEach(bot => bot.quit()))

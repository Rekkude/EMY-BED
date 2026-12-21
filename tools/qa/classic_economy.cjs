const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')

const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))
async function waitFor(check, label, timeout = 25000) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    if (check()) return
    await sleep(100)
  }
  throw new Error('Timeout: ' + label)
}

function connect(username) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: Number(process.env.EMY_LAB_PORT || 25577), version: '1.21.4',
    auth: 'offline', username, physicsEnabled: false
  })
  bot.messages = []
  bot.effects = 0
  bot.sidebarEntries = new Set()
  bot.bars = []
  bot.on('messagestr', message => {
    bot.messages.push(message)
    console.log(username, message)
  })
  bot._client.on('sound_effect', () => bot.effects++)
  bot._client.on('scoreboard_score', packet => bot.sidebarEntries.add(JSON.stringify(packet)))
  bot._client.on('boss_bar', packet => bot.bars.push(packet))
  return bot
}

const a = connect('CoinQA_A')
const b = connect('CoinQA_B')
const count = (bot, name) => bot.inventory.items().filter(item => item.name === name)
  .reduce((total, item) => total + item.count, 0)

async function run() {
  const deadline = setTimeout(() => { console.error('Currency QA timed out'); process.exit(1) }, 115000)
  try {
    await Promise.all([once(a, 'spawn'), once(b, 'spawn')])
    a.chat('/bed jugar currency')
    b.chat('/bed jugar currency')
    await waitFor(() => count(a, 'stone_sword') === 1 && count(b, 'stone_sword') === 1, 'kits')
    await waitFor(() => count(a, 'iron_ingot') >= 4 && count(b, 'gold_ingot') >= 1, 'base drops and pickup')
    const iron = count(a, 'iron_ingot')
    const wool = count(a, 'white_wool')
    a.chat('/bed tienda')
    await waitFor(() => a.currentWindow, 'shop')
    await a.clickWindow(10, 0, 0)
    await waitFor(() => a.messages.some(line => line.includes('Compra realizada')), 'purchase')
    a.closeWindow(a.currentWindow)
    await waitFor(() => count(a, 'white_wool') === wool + 32, 'purchase receives wool')
    assert.equal(count(a, 'iron_ingot'), iron - 4)
    console.log('PASS generated base iron and gold, wool bought with four collected ingots')
    await waitFor(() => [...a.sidebarEntries].some(line => line.includes('Recursos fisicos')), 'physical economy sidebar')
    assert.ok(a.effects > 0, 'no sound packet received')
    console.log('PASS sidebar and sound packets')
    if (process.argv.includes('--bossbar')) {
      assert.ok(a.bars.some(packet => packet.action === 0), 'no boss bar added')
      console.log('PASS boss bar added')
    }
    if (!process.argv.includes('--base-only')) {
      await sleep(24000)
      console.log('CONSOLE rxqa currency CoinQA_A')
      await waitFor(() => a.messages.some(line => line.includes('QA_DROPS_') &&
        line.includes('DIAMOND') && line.includes('EMERALD')), 'rare generators')
      console.log('PASS diamond and emerald item entities')
    }
    a.chat('/bed salir')
    b.chat('/bed salir')
    await waitFor(() => [a,b].every(bot => bot.messages.some(line => line.includes('Inventario original recuperado'))), 'restoration')
    if (process.argv.includes('--bossbar')) {
      await waitFor(() => a.bars.some(packet => packet.action === 1), 'boss bar removed')
      console.log('PASS boss bar removed')
    }
    console.log('PASS inventory restoration')
  } finally {
    clearTimeout(deadline)
    a.quit()
    b.quit()
  }
}

run().catch(error => { console.error(error); process.exitCode = 1 })

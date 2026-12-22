const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')
const { Vec3 } = require('vec3')

// End-to-end CLASSIC integration on the existing isolated lab (localhost:25579).
// Covers lobby join, kit, real beds, physical iron, SmartShop purchase, Smart
// Defense shell, reconnect, friendly-fire guard, combat reconnect lock, real bed
// destruction, elimination/victory and original-inventory restoration.
const PORT = Number(process.env.EMY_LAB_PORT || 25579)
const ARENA = process.env.EMY_ARENA || 'endgame2'
const bots = new Set()
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

async function waitFor(check, label, timeout = 25000) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    if (check()) return
    await sleep(80)
  }
  throw new Error('Timeout: ' + label)
}

const count = (bot, name) => bot.inventory.items()
  .filter(item => item.name === name).reduce((total, item) => total + item.count, 0)
const cmd = text => console.log('QA_CMD ' + text)
const has = (bot, text) => bot.messages.some(line => line.includes(text))
const seenCount = (bot, text) => bot.messages.filter(line => line.includes(text)).length

async function connect(username) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: PORT, version: '1.21.4',
    auth: 'offline', physicsEnabled: false, username
  })
  bots.add(bot)
  bot.messages = []
  bot.sidebarPackets = []
  bot.actionBars = []
  bot.titles = []
  bot.sounds = 0
  bot.on('messagestr', text => { bot.messages.push(text); console.log(username, text) })
  bot._client.on('sound_effect', () => bot.sounds++)
  bot._client.on('scoreboard_score', packet => bot.sidebarPackets.push(JSON.stringify(packet)))
  bot._client.on('action_bar', packet => bot.actionBars.push(JSON.stringify(packet)))
  bot._client.on('set_title_text', packet => bot.titles.push(JSON.stringify(packet)))
  await once(bot, 'spawn')
  return bot
}

async function disconnect(bot) {
  if (bot._client.ended) { bots.delete(bot); return }
  const ended = once(bot, 'end')
  bot.quit()
  await ended
  bots.delete(bot)
  await sleep(500)
}

async function probe(bot, action, detail = '') {
  const marker = 'QA_' + action.toUpperCase()
  const before = seenCount(bot, marker)
  cmd('rxqa ' + action + ' ' + bot.username + (detail ? ' ' + detail : ''))
  await waitFor(() => seenCount(bot, marker) > before, action + ' ' + detail)
}

async function checkBed(bot, foot, head, facing) {
  await waitFor(() => bot.blockAt(foot)?.name === 'red_bed' && bot.blockAt(head)?.name === 'red_bed',
    'bed blocks ' + foot, 8000)
  for (const [pos, part] of [[foot, 'foot'], [head, 'head']]) {
    const block = bot.blockAt(pos)
    assert.equal(block.name, 'red_bed', 'bed ' + part + ' at ' + pos)
    assert.equal(block.getProperties().part, part)
    assert.equal(block.getProperties().facing, facing)
  }
}

async function main() {
  let a = await connect('IntQA_A')
  const b = await connect('IntQA_B')
  const c = await connect('IntQA_C')
  const players = [a, b, c]
  cmd('clear IntQA_A')
  cmd('clear IntQA_B')
  cmd('clear IntQA_C')
  cmd('give IntQA_A diamond 3')
  cmd('give IntQA_B diamond 5')
  cmd('give IntQA_C diamond 2')
  await waitFor(() => count(a, 'diamond') === 3 && count(b, 'diamond') === 5 && count(c, 'diamond') === 2,
    'seed original inventories', 15000)

  for (const bot of players) { bot.chat('/bed join ' + ARENA); await sleep(150) }
  await waitFor(() => players.every(bot => has(bot, 'Protege tu nexo')), 'match started', 30000)
  assert.ok(has(a, 'Equipo 1') && has(c, 'Equipo 1') && has(b, 'Equipo 2'), 'team assignment')
  for (const bot of players) {
    assert.equal(count(bot, 'stone_sword'), 1, 'kit sword')
    assert.equal(count(bot, 'white_wool'), 32, 'kit wool')
    assert.equal(count(bot, 'diamond'), 0, 'match inventory hides originals')
  }
  console.log('QA_INTEGRATION_STARTED')

  // Real beds for both teams. endgame2: team 1 foot (-46,121,4) facing EAST,
  // team 2 foot (46,121,-4) facing WEST.
  await checkBed(a, new Vec3(-46, 121, 4), new Vec3(-45, 121, 4), 'east')
  await checkBed(b, new Vec3(46, 121, -4), new Vec3(45, 121, -4), 'west')
  console.log('QA_INTEGRATION_BEDS')

  // Move the second team-1 player away from the generator pickup radius and
  // the first player off the generator once enough physical iron is collected.
  await probe(c, 'tp', '-38.5 121 4.5')
  await waitFor(() => count(a, 'iron_ingot') >= 4, 'physical iron generator', 30000)
  await probe(a, 'tp', '-37.5 121 8.5')
  await sleep(300)
  const ironBefore = count(a, 'iron_ingot')
  assert.ok(ironBefore >= 4, 'collected iron before shop: ' + ironBefore)
  a.chat('/bed tienda')
  await waitFor(() => a.currentWindow?.inventoryStart === 54, 'shop window', 12000)
  await sleep(230)
  await a.clickWindow(10, 0, 0)
  await waitFor(() => has(a, 'Compra realizada'), 'wool purchase', 6000)
  a.closeWindow(a.currentWindow)
  await waitFor(() => count(a, 'white_wool') === 64, 'wool delivered', 6000)
  await waitFor(() => count(a, 'iron_ingot') === ironBefore - 4, 'exact physical price', 6000)
  await waitFor(() => a.sidebarPackets.length > 0, 'classic sidebar packets', 6000)
  assert.ok(a.sounds > 0, 'purchase sound packet')
  console.log('QA_INTEGRATION_SHOP iron=' + ironBefore + '->' + count(a, 'iron_ingot') + ' wool=' + count(a, 'white_wool'))

  // Automatic defense shell around the real own bed.
  a.chat('/bed defensa')
  await waitFor(() => has(a, 'Defensa 8/8: 8 colocados'), 'automatic defense', 8000)
  await waitFor(() => a.blockAt(new Vec3(-46, 122, 4))?.name === 'white_wool'
    && a.blockAt(new Vec3(-45, 122, 4))?.name === 'white_wool'
    && a.blockAt(new Vec3(-44, 121, 4))?.name === 'white_wool'
    && a.blockAt(new Vec3(-47, 121, 4))?.name === 'white_wool'
    && a.blockAt(new Vec3(-46, 121, 5))?.name === 'white_wool'
    && a.blockAt(new Vec3(-45, 121, 5))?.name === 'white_wool'
    && a.blockAt(new Vec3(-46, 121, 3))?.name === 'white_wool'
    && a.blockAt(new Vec3(-45, 121, 3))?.name === 'white_wool', 'defense shell blocks', 8000)
  assert.equal(count(a, 'white_wool'), 56, 'exact defense cost')
  const fullBefore = seenCount(a, 'Defensa completa (8/8)')
  a.chat('/bed defensa')
  await waitFor(() => seenCount(a, 'Defensa completa (8/8)') > fullBefore, 'duplicate defense denied', 6000)
  assert.equal(count(a, 'white_wool'), 56, 'duplicate defense costs nothing')
  console.log('QA_INTEGRATION_DEFENSE')

  // Reconnect outside combat: team state, position and match inventory persist.
  const quitPosition = a.entity.position.clone()
  await disconnect(a)
  a = await connect('IntQA_A')
  await waitFor(() => has(a, 'Partida recuperada'), 'live reconnect', 10000)
  await waitFor(() => a.entity.position.distanceTo(quitPosition) < 0.5, 'live reconnect position', 5000)
  assert.equal(count(a, 'diamond'), 0, 'live reconnect keeps snapshot pending')
  assert.equal(count(a, 'stone_sword'), 1, 'live reconnect keeps kit')
  assert.equal(count(a, 'white_wool'), 56, 'live reconnect keeps purchased and remaining wool')
  const afterReconnect = seenCount(a, 'Defensa completa (8/8)')
  a.chat('/bed defensa')
  await waitFor(() => seenCount(a, 'Defensa completa (8/8)') > afterReconnect,
    'team state after reconnect', 6000)
  console.log('QA_INTEGRATION_RECONNECT')

  // Friendly fire is rejected and does not lower health.
  const cHealth = c.health
  await probe(a, 'strike', 'IntQA_C 2')
  await sleep(500)
  assert.equal(c.health, cHealth, 'friendly fire rejected')
  assert.ok(c.health > 0 && a.health > 0, 'both teammates alive')
  console.log('QA_INTEGRATION_FRIENDLY_FIRE')

  // Combat lock: C damages B and immediately quits. The 8 s combat lock must
  // forfeit the reconnect; the original inventory returns on the next login.
  await probe(c, 'strike', 'IntQA_B 2')
  await waitFor(() => b.health < 20, 'combat damage', 4000)
  await disconnect(c)
  const backC = await connect('IntQA_C')
  await waitFor(() => count(backC, 'diamond') === 2, 'combat forfeit restores original inventory', 8000)
  await sleep(1000)
  assert.ok(!has(backC, 'Partida recuperada'), 'combat quit must not reconnect')
  assert.equal(count(backC, 'diamond'), 2, 'original inventory restored')
  assert.equal(count(backC, 'stone_sword'), 0, 'combat forfeit drops match kit')
  assert.ok(a.health > 0 && b.health > 0, 'remaining match alive after forfeit')
  await waitFor(() => count(a, 'stone_sword') === 1 && count(a, 'diamond') === 0
    && count(a, 'white_wool') === 56, 'A still in match with match kit', 6000)
  assert.equal(count(b, 'stone_sword'), 1, 'B still in match with kit')
  assert.equal(count(b, 'diamond'), 0, 'B original diamonds still hidden')
  console.log('QA_INTEGRATION_COMBAT_LOCK')
  await disconnect(backC)

  // Break the enemy bed (both halves) through the real protocol dig path.
  const enemyFoot = new Vec3(46, 121, -4)
  const enemyHead = new Vec3(45, 121, -4)
  await probe(a, 'tp', '46.5 121 -2.5')
  await waitFor(() => a.blockAt(enemyFoot)?.name === 'red_bed', 'enemy bed visible', 8000)
  await a.equip(a.inventory.items().find(item => item.name === 'stone_sword'), 'hand')
  const destroyedBefore = seenCount(a, 'Nexo del equipo 2 destruido')
  await a.dig(a.blockAt(enemyFoot), true).catch(error => console.log('dig ended:', error.message))
  await waitFor(() => seenCount(a, 'Nexo del equipo 2 destruido') > destroyedBefore,
    'enemy bed destroyed broadcast', 12000)
  await waitFor(() => a.blockAt(enemyFoot)?.name === 'air' && a.blockAt(enemyHead)?.name === 'air',
    'both bed halves removed', 6000)
  console.log('QA_INTEGRATION_BED_BREAK')

  // Destroyed bed means the next death eliminates B and ends the match.
  await probe(a, 'strike', 'IntQA_B 100')
  await waitFor(() => has(b, 'Eliminado.'), 'elimination', 6000)
  await waitFor(() => has(a, 'Victoria del equipo 1'), 'victory broadcast', 6000)
  await waitFor(() => has(a, 'Inventario original recuperado') && has(b, 'Inventario original recuperado'),
    'original inventories restored', 20000)
  await waitFor(() => count(a, 'diamond') === 3 && count(b, 'diamond') === 5
    && count(a, 'stone_sword') + count(b, 'stone_sword') === 0
    && count(a, 'white_wool') + count(b, 'white_wool') === 0, 'restored inventory contents', 8000)
  assert.ok(a.titles.some(packet => packet.includes('Victoria')), 'victory title packet')
  assert.ok(b.titles.some(packet => packet.includes('Derrota')), 'defeat title packet')
  console.log('QA_INTEGRATION_VICTORY')
  console.log('QA_PASS_CLASSIC_INTEGRATION')
}

const watchdog = setTimeout(() => { console.error('Classic integration watchdog'); process.exit(1) }, 160000)
main().catch(error => { console.error(error); process.exitCode = 1 }).finally(() => {
  clearTimeout(watchdog)
  for (const bot of bots) {
    try { bot.quit() } catch (ignored) {}
  }
})

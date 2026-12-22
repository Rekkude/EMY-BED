const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')
const { Vec3 } = require('vec3')

// Real functional CLASSIC test on Paper 1.8.8 (legacy API, Mineflayer protocol 1.8.8)
// in the isolated build/legacy-188-lab server. Windows arenas have no BlockData beds
// and no physical economy on 1.8.8, so this exercises virtual-credit CLASSIC,
// SmartShop (positive/negative/cooldown/conservation), reconnect, combat lock,
// placement journal, beacon-nexus destruction, elimination/victory, inventory
// restore and reset, and documents the Smart Defense / real-bed incompatibilities.
const PORT = Number(process.env.EMY_LAB_PORT || 25583)
const ARENA = process.env.EMY_ARENA || 'legacyqa'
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

const clean = text => text.replace(/§./g, '')
const woolCount = bot => bot.inventory.items().filter(item => item.name === 'white_wool' || item.name === 'wool').reduce((total, item) => total + item.count, 0)
const isWool = block => block && (block.name === 'white_wool' || block.name === 'wool')
const count = (bot, name) => bot.inventory.items()
  .filter(item => item.name === name).reduce((total, item) => total + item.count, 0)
const cmd = text => console.log('QA_CMD ' + text)
const has = (bot, text) => bot.messages.some(line => line.includes(text))
const seenCount = (bot, text) => bot.messages.filter(line => line.includes(text)).length
const lastWith = (bot, text) => {
  const found = bot.messages.filter(line => line.includes(text))
  return found.length ? found[found.length - 1] : ''
}

async function connect(username) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: PORT, version: '1.8.8',
    auth: 'offline', physicsEnabled: false, username
  })
  bots.add(bot)
  bot.messages = []
  bot.titles = []
  bot.sounds = 0
  bot.on('messagestr', raw => {
    const text = clean(raw)
    bot.messages.push(text)
    console.log(username, text)
  })
  bot._client.on('title', packet => bot.titles.push(JSON.stringify(packet)))
  bot._client.on('sound_effect', () => bot.sounds++)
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
  const before = bot.messages.filter(line => line.includes(marker)).length
  cmd('rxqal ' + action + ' ' + bot.username + (detail ? ' ' + detail : ''))
  await waitFor(() => bot.messages.filter(line => line.includes(marker)).length > before,
    action + ' ' + detail, 8000)
  return lastWith(bot, marker)
}

async function credits(bot) { return Number((await probe(bot, 'credits')).split('QA_CREDITS_')[1]) }
async function state(bot) {
  const parts = (await probe(bot, 'state')).split('QA_STATE_')[1].split('_')
  return { state: parts[0], seconds: Number(parts[1]), credits: Number(parts[2]), placed: Number(parts[3]),
    anchor0: parts[4] === 'true', anchor1: parts[5] === 'true' }
}

async function openShop(bot) {
  if (bot.currentWindow) bot.closeWindow(bot.currentWindow)
  bot.chat('/bed tienda')
  await waitFor(() => bot.currentWindow !== null, 'shop window', 12000)
  await sleep(230)
}

async function main() {
  const a = await connect('LegQA_A')
  const b = await connect('LegQA_B')
  const c = await connect('LegQA_C')
  const players = [a, b, c]
  cmd('clear LegQA_A')
  cmd('clear LegQA_B')
  cmd('clear LegQA_C')
  cmd('give LegQA_A diamond 3')
  cmd('give LegQA_B diamond 5')
  cmd('give LegQA_C diamond 2')
  await waitFor(() => count(a, 'diamond') === 3 && count(b, 'diamond') === 5 && count(c, 'diamond') === 2,
    'seed original inventories', 15000)

  for (const bot of players) { bot.chat('/bed join ' + ARENA); await sleep(150) }
  await waitFor(() => players.every(bot => has(bot, 'Protege tu nexo')), 'match started', 35000)
  assert.ok(has(a, 'Equipo 1') && has(c, 'Equipo 1') && has(b, 'Equipo 2'), 'team assignment')
  for (const bot of players) {
    assert.equal(count(bot, 'stone_sword'), 1, 'kit sword')
    assert.equal(woolCount(bot), 32, 'kit wool')
    assert.equal(count(bot, 'diamond'), 0, 'match inventory hides originals')
  }
  console.log('QA_LEGACY_STARTED')

  // Base generator credits: every 3 s within 6 blocks of own base generator.
  const s0 = await state(a)
  assert.equal(s0.state, 'LIVE', 'arena live')
  assert.ok(s0.credits >= 12, 'starting credits: ' + s0.credits)
  console.log('QA_LEGACY_GENERATOR credits=' + s0.credits + ' seconds=' + s0.seconds)

  // SmartShop positive purchase with virtual credits: WOOL x32 costs 6 credits.
  await openShop(a)
  const pre = await credits(a)
  const woolBefore = woolCount(a)
  console.log('QA_LEGACY_SHOP_WINDOW slots=' + a.currentWindow.slots.length + ' credits=' + pre)
  await a.clickWindow(10, 0, 0).catch(error => console.log('click ignored:', error.message))
  await waitFor(() => has(a, 'Compra realizada'), 'wool purchase', 6000)
  await waitFor(() => woolCount(a) === woolBefore + 32, 'wool delivered', 6000)
  const postWool = await credits(a)
  assert.ok(pre >= 6, 'funds before wool')
  assert.equal(woolCount(a), 64, 'wool after purchase')
  assert.ok(postWool <= pre - 6 + 2, 'credits debited exactly (allowing one 3 s base tick): ' + pre + ' -> ' + postWool)
  console.log('QA_LEGACY_SHOP_BUY credits=' + pre + '->' + postWool + ' wool=' + woolBefore + '->' + woolCount(a))

  // SmartShop negative: SWORD costs 18 credits and must be rejected without delivery.
  const beforeDenied = seenCount(a, 'Recursos insuficientes')
  const creditsDenied = await credits(a)
  assert.ok(creditsDenied < 18, 'insufficient credits for sword: ' + creditsDenied)
  await a.clickWindow(12, 0, 0).catch(error => console.log('click ignored:', error.message))
  await waitFor(() => seenCount(a, 'Recursos insuficientes') > beforeDenied, 'insufficient funds reply', 6000)
  await sleep(300)
  assert.equal(count(a, 'iron_sword'), 0, 'no sword on failed purchase')
  console.log('QA_LEGACY_SHOP_DENIED credits=' + creditsDenied)

  // SmartShop shift-click bulk x4 when only single is affordable: must be denied.
  const bulkBefore = seenCount(a, 'Recursos insuficientes')
  const creditsBulk = await credits(a)
  if (creditsBulk < 24) {
    await a.clickWindow(10, 0, 1).catch(error => console.log('click ignored:', error.message))
    await waitFor(() => seenCount(a, 'Recursos insuficientes') > bulkBefore, 'bulk denied reply', 6000)
    await sleep(300)
    assert.equal(woolCount(a), 64, 'bulk denied no wool')
    assert.ok(await credits(a) <= creditsBulk + 2, 'bulk denied no debit (allowing base tick)')
    console.log('QA_LEGACY_SHOP_BULK_DENIED credits=' + creditsBulk)
  } else {
    console.log('QA_LEGACY_SHOP_BULK_SKIPPED credits=' + creditsBulk)
  }

  // SmartShop anti-duplication / conservation: two protocol clicks back-to-back.
  const deadline = Date.now() + 15000
  let ready = await credits(a)
  while (ready < 12 && Date.now() < deadline) { await sleep(400); ready = await credits(a) }
  assert.ok(ready >= 12, 'enough credits for rapid clicks: ' + ready)
  const sBefore = await state(a)
  const woolRapid = woolCount(a)
  const boughtBefore = seenCount(a, 'Compra realizada')
  await Promise.allSettled([
    a.clickWindow(10, 0, 0).catch(error => console.log('rapid click 1:', error.message)),
    a.clickWindow(10, 0, 0).catch(error => console.log('rapid click 2:', error.message))
  ])
  await sleep(900)
  const sAfter = await state(a)
  const bought = seenCount(a, 'Compra realizada') - boughtBefore
  const woolDelta = woolCount(a) - woolRapid
  const accrued = 2 * (Math.floor(sAfter.seconds / 3) - Math.floor(sBefore.seconds / 3))
  console.log('QA_LEGACY_SHOP_RAPID clicks=' + bought + ' woolDelta=' + woolDelta + ' credits=' +
    sBefore.credits + '->' + sAfter.credits + ' seconds=' + sBefore.seconds + '->' + sAfter.seconds)
  assert.ok(bought >= 1, 'at least one purchase')
  assert.equal(woolDelta, 32 * bought, 'wool delivered matches purchases only')
  assert.equal(sAfter.credits, sBefore.credits - 6 * bought + accrued, 'exact credit conservation')
  assert.ok(bought === 1, 'cooldown blocks the immediate duplicate click')
  if (a.currentWindow) a.closeWindow(a.currentWindow)
  await sleep(200)

  // Smart Defense is unavailable on legacy: real beds require Bukkit BlockData (absent in 1.8.8).
  a.chat('/bed defensa')
  await waitFor(() => has(a, 'Defensa disponible cerca de tu cama en CLASSIC.'), 'legacy defense unavailable', 6000)
  a.chat('/bed defensa menu')
  await waitFor(() => has(a, 'Acercate a tu cama activa en CLASSIC'), 'legacy defense menu unavailable', 6000)
  console.log('QA_LEGACY_DEFENSE_UNAVAILABLE')

  // Place a block inside the arena through the real protocol (journal + reset check).
  await probe(a, 'tp', '-40.5 121 3.5')
  await sleep(400)
  const woolItem = a.inventory.items().find(item => item.name === 'white_wool' || item.name === 'wool')
  await a.equip(woolItem, 'hand')
  const ground = a.blockAt(new Vec3(-40, 120, 3))
  assert.ok(ground && ground.name !== 'air', 'expected generated island floor at (-40,120,3): ' + ground?.name)
  await a.placeBlock(ground, new Vec3(0, 1, 0))
  await waitFor(() => isWool(a.blockAt(new Vec3(-40, 121, 3))), 'placed block visible', 8000)
  await sleep(300)
  const placedState = await state(a)
  assert.equal(placedState.placed, 1, 'journal recorded exactly one placed block')
  console.log('QA_LEGACY_PLACED placed=' + placedState.placed)

  // Reconnect outside combat keeps match state, position and match inventory.
  const quitPosition = a.entity.position.clone()
  await disconnect(a)
  const a2 = await connect('LegQA_A')
  await waitFor(() => has(a2, 'Partida recuperada'), 'live reconnect', 10000)
  await waitFor(() => a2.entity.position.distanceTo(quitPosition) < 0.5, 'live reconnect position', 5000)
  assert.equal(count(a2, 'diamond'), 0, 'live reconnect keeps snapshot pending')
  assert.equal(count(a2, 'stone_sword'), 1, 'live reconnect keeps kit')
  console.log('QA_LEGACY_RECONNECT')

  // Friendly fire is rejected.
  const cHealth = c.health
  await probe(a2, 'strike', 'LegQA_C 2')
  await sleep(600)
  assert.equal(c.health, cHealth, 'friendly fire rejected')
  console.log('QA_LEGACY_FRIENDLY_FIRE')

  // Combat lock: C damages B and quits immediately; next login restores originals.
  await probe(c, 'strike', 'LegQA_B 2')
  await waitFor(() => b.health < 20, 'combat damage', 4000)
  await disconnect(c)
  const backC = await connect('LegQA_C')
  await waitFor(() => count(backC, 'diamond') === 2, 'combat forfeit restores original inventory', 8000)
  await sleep(1000)
  assert.ok(!has(backC, 'Partida recuperada'), 'combat quit must not reconnect')
  assert.equal(count(backC, 'stone_sword'), 0, 'combat forfeit drops match kit')
  assert.equal(woolCount(backC), 0, 'combat forfeit drops match wool')
  assert.ok(a2.health > 0 && b.health > 0, 'remaining match alive after forfeit')
  console.log('QA_LEGACY_COMBAT_LOCK')
  await disconnect(backC)

  // Destroy the enemy BEACON nexus via the real protocol dig path.
  await probe(a2, 'tp', '46.5 121 -1.5')
  await sleep(400)
  const enemyAnchor = new Vec3(46, 121, -3)
  await waitFor(() => a2.blockAt(enemyAnchor)?.name === 'beacon', 'enemy beacon visible', 8000)
  await a2.equip(a2.inventory.items().find(item => item.name === 'stone_sword'), 'hand')
  const destroyedBefore = seenCount(a2, 'Nexo del equipo 2 destruido')
  await a2.dig(a2.blockAt(enemyAnchor), true).catch(error => console.log('dig ended:', error.message))
  await waitFor(() => seenCount(a2, 'Nexo del equipo 2 destruido') > destroyedBefore,
    'enemy nexus destroyed broadcast', 15000)
  const afterNexus = await state(a2)
  assert.equal(afterNexus.anchor1, false, 'team 2 anchor inactive')
  console.log('QA_LEGACY_NEXUS_DESTROYED anchor1=' + afterNexus.anchor1)

  // With anchor down, a lethal strike eliminates B and ends the match for team 1.
  await probe(a2, 'strike', 'LegQA_B 100')
  await waitFor(() => has(b, 'Eliminado.'), 'elimination', 6000)
  await waitFor(() => has(a2, 'Victoria del equipo 1'), 'victory broadcast', 6000)
  await waitFor(() => has(a2, 'Inventario original recuperado') && has(b, 'Inventario original recuperado'),
    'original inventories restored', 20000)
  await waitFor(() => count(a2, 'diamond') === 3 && count(b, 'diamond') === 5
    && count(a2, 'stone_sword') + count(b, 'stone_sword') === 0
    && woolCount(a2) + woolCount(b) === 0, 'restored inventory contents', 8000)
  console.log('QA_LEGACY_TITLES ' + JSON.stringify(a2.titles.concat(b.titles)))
  console.log('QA_LEGACY_VICTORY')
  console.log('QA_PASS_LEGACY_CLASSIC')
}

const watchdog = setTimeout(() => { console.error('Legacy classic watchdog'); process.exit(1) }, 180000)
main().catch(error => { console.error(error); process.exitCode = 1 }).finally(() => {
  clearTimeout(watchdog)
  for (const bot of bots) {
    try { bot.quit() } catch (ignored) {}
  }
})




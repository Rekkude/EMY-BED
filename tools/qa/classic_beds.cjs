const mineflayer = require('mineflayer')
const assert = require('node:assert/strict')
const { once } = require('node:events')
const { Vec3 } = require('vec3')
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms))

async function waitFor(check, label, timeout = 20000) {
  const deadline = Date.now() + timeout
  while (Date.now() < deadline) {
    if (check()) return
    await sleep(100)
  }
  throw new Error('Timeout: ' + label)
}

function connect(username) {
  const bot = mineflayer.createBot({
    host: '127.0.0.1', port: 25577, version: '1.21.4',
    auth: 'offline', username, physicsEnabled: false
  })
  bot.messages = []
  bot.on('messagestr', message => {
    bot.messages.push(message)
    console.log(username, message)
  })
  return bot
}

const a = connect('FQA_BedA')
const b = connect('FQA_BedB')
const ownFoot = new Vec3(34, 121, 31)
const ownHead = new Vec3(33, 121, 31)
const enemyFoot = new Vec3(-34, 121, -31)
const enemyHead = new Vec3(-33, 121, -31)

async function checkBed(bot, foot, head, facing) {
  await waitFor(() => bot.blockAt(foot)?.name === 'red_bed' &&
    bot.blockAt(head)?.name === 'red_bed', 'bed visible')
  assert.equal(bot.blockAt(foot).getProperties().part, 'foot')
  assert.equal(bot.blockAt(head).getProperties().part, 'head')
  assert.equal(bot.blockAt(foot).getProperties().facing, facing)
  assert.equal(bot.blockAt(head).getProperties().facing, facing)
}

async function run() {
  const deadline = setTimeout(() => { console.error('Classic bed QA timed out'); process.exit(1) }, 100000)
  try {
    await Promise.all([once(a, 'spawn'), once(b, 'spawn')])
    a.chat('/bed jugar realbeds')
    await waitFor(() => a.messages.some(line => line.includes('Equipo 1')), 'team one')
    b.chat('/bed jugar realbeds')
    await waitFor(() => [a,b].every(bot => bot.inventory.items().some(item => item.name === 'stone_sword')), 'kits')
    await checkBed(a, ownFoot, ownHead, 'west')
    await checkBed(b, enemyFoot, enemyHead, 'east')
    console.log('PASS both oriented two-block beds')

    await a.dig(a.blockAt(ownHead), true)
    await waitFor(() => a.messages.some(line => line.includes('Nexo propio')), 'own bed denial')
    await checkBed(a, ownFoot, ownHead, 'west')
    console.log('PASS own bed denial')
    if (process.argv.includes('--hybrid')) {
      const wool = () => a.inventory.items().filter(item => item.name === 'white_wool')
        .reduce((sum, item) => sum + item.count, 0)
      const beforeDefense = wool()
      await a.equip(a.inventory.items().find(item => item.name === 'white_wool'), 'hand')
      await a._placeBlockWithOptions(a.blockAt(ownHead.offset(0, -1, -1)), new Vec3(0, 1, 0), { forceLook: true, swingArm: 'right' })
      await waitFor(() => a.blockAt(ownHead.offset(0, 0, -1))?.name === 'white_wool', 'manual wool beside bed')
      await waitFor(() => wool() === beforeDefense - 1, 'manual wool debit')
      a.chat('/bed defensa')
      await waitFor(() => a.messages.some(line => line.includes('Defensa completa: 7 colocados (8/8)')), 'automatic complement')
      await waitFor(() => wool() === beforeDefense - 8, 'hybrid wool debit')
      console.log('PASS hybrid defense: one manual, seven automatic, eight wool spent')
    }
    const breakFoot = process.argv.includes('--foot')
    const target = breakFoot ? enemyFoot : enemyHead
    const position = breakFoot ? new Vec3(-35.5,121,-30.5) : new Vec3(-31.5,121,-28.5)
    console.log('CONSOLE rxqa bedspot FQA_BedA ' + position.x + ' ' + position.z)
    await waitFor(() => a.messages.some(line => line.includes('QA_BEDSPOT')), 'enemy position', 30000)
    await checkBed(a, enemyFoot, enemyHead, 'east')
    await waitFor(() => a.entity.position.distanceTo(position) < .25, 'attack position')
    await a.equip(a.inventory.items().find(item => item.name === 'stone_sword'), 'hand')
    await a.dig(a.blockAt(target), true, breakFoot ? new Vec3(-1,0,0) : undefined)
    await waitFor(() => a.messages.some(line => line.includes('Nexo del equipo 2 destruido')), 'destroy announcement')
    await waitFor(() => [enemyHead, enemyFoot].every(pos => a.blockAt(pos)?.name === 'air'), 'both halves removed')
    console.log('PASS enemy ' + (breakFoot ? 'foot' : 'head') + ' break removes both halves')
    console.log('CONSOLE kill FQA_BedB')
    await waitFor(() => a.messages.some(line => line.includes('Victoria del equipo 1')), 'victory', 30000)
    await waitFor(() => a.messages.some(line => line.includes('Inventario original recuperado')), 'reset')
    console.log('PASS defeat and match victory')
  } finally {
    clearTimeout(deadline)
    a.quit()
    b.quit()
  }
}

run().catch(error => { console.error(error); process.exitCode = 1 })

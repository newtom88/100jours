// Deux faux joueurs sur un vrai serveur. Lancé par GitHub Actions, sur un serveur jetable.
const mineflayer = require('mineflayer')
const { Vec3 } = require('vec3')
const { execFileSync } = require('child_process')
const fs = require('fs')

const LOG = 'server/logs/latest.log'
const sleep = ms => new Promise(done => setTimeout(done, ms))
const results = []
function check (name, ok, detail = '') {
  results.push(!!ok)
  console.log(`${ok ? 'OK    ' : 'ERREUR'} ${name}${ok ? '' : ' : ' + String(detail).slice(0, 400)}`)
}
/** Tape une commande dans la console et rend ce qu'elle a affiché. */
async function cmd (command, wait = 1200) {
  const from = fs.statSync(LOG).size
  execFileSync('./100jours.sh', ['cmd', command])
  await sleep(wait)
  return fs.readFileSync(LOG).subarray(from).toString()
}
const bloc = async (x, y, z, type) => /Test passed|réussi/i.test(await cmd(`execute if block ${x} ${y} ${z} ${type}`))

async function join (name) {
  const bot = mineflayer.createBot({ host: '127.0.0.1', port: 25568, username: name, auth: 'offline', version: '26.1' })
  bot.heard = []; bot.bar = ''
  bot.on('messagestr', t => bot.heard.push(t))
  bot._client.on('action_bar', p => { bot.bar = require('prismarine-chat')(bot.registry).fromNotch(p.text).toString() })
  bot.on('error', e => console.log(name, 'erreur', e.message))
  bot.on('kicked', r => console.log(name, 'expulsé', JSON.stringify(r)))
  await new Promise((done, fail) => { bot.once('spawn', done); setTimeout(() => fail(new Error(name + " n'est pas entré")), 60000) })
  await sleep(4000)
  return bot
}
/** Eau réelle du joueur, de 0 à 100. */
async function eau (bot) { const m = (await cmd('desert eau ' + bot.username, 700)).match(/: (\d+)\s*$/m); return m ? +m[1] : -1 }
async function niveau (nom, n) { await cmd(`desert eau ${nom} ${n}`, 1500) }
/** Nombre de gorgées lu dans les données de l'objet en main. */
async function gorgees (nom) { const m = (await cmd(`data get entity ${nom} SelectedItem`)).match(/Gourde \((\d)\/6\)/); return m ? +m[1] : -1 }

async function main () {
  // ── La carte
  for (const [x, z] of [[609, -1144], [616, -1100], [3885, 0], [0, 3709], [0, -4], [0, 20], [0, -24], [20, -4], [-20, -4], [1200, -1144]]) await cmd(`forceload add ${x} ${z}`, 300)
  await sleep(12000)
  check('coffre du temple', await bloc(609, 68, -1144, 'chest'))
  const temple = await cmd('data get block 609 68 -1144 Items')
  check('trident et livre dans le temple', /trident/.test(temple) && /written_book/.test(temple), temple)
  check('bassin du temple', await bloc(615, 67, -1144, 'water'))
  const est = await cmd('data get block 3885 99 0 Items')
  check('clé dans le port est', /tripwire_hook/.test(est), est)
  check('cloche de la Bonde', await bloc(0, -32, -4, 'bell'))
  check('serrures de la Bonde', await bloc(0, -32, -24, 'lodestone') && await bloc(20, -32, -4, 'lodestone'))
  check('bordure de 10 000', /10,?000/.test(await cmd('worldborder get')))

  // ── Le départ
  const a = await join('Essai_Un'); const b = await join('Essai_Deux')
  await cmd('op Essai_Un'); await cmd('gamerule spawn_mobs false')
  await cmd('desert demarrer', 5000)
  check('jour 1', /Jour 1 /.test(await cmd('desert statut')))
  check('les joueurs sont à l\'épave', [a, b].every(p => Math.hypot(p.entity.position.x + 2355, p.entity.position.z - 2381) < 12), a.entity.position + ' ' + b.entity.position)
  check('barre de soif', /Eau \|{20}.*Air \d+°.*Corps \d+,\d°/.test(a.bar), a.bar)
  const depart = await cmd(`execute as Essai_Un at @s run locate biome minecraft:desert`)
  check('biome désert', /desert/.test(depart), depart)

  // ── Boire
  await cmd('clear @a'); await niveau('Essai_Un', 30)
  let n = await eau(a); check('régler la jauge', n >= 28 && n <= 30, n)
  await cmd('give Essai_Un potion[potion_contents={potion:"minecraft:water"}]')
  await a.equip(a.inventory.items()[0], 'hand'); await a.consume().catch(() => {}); await sleep(2500)
  n = await eau(a); check('boire une bouteille (+28)', n >= 54 && n <= 58, n)

  await cmd('clear @a'); a.chat('/desert gourde'); await sleep(1500); await niveau('Essai_Un', 30)
  await a.equip(a.inventory.items()[0], 'hand'); await sleep(500)
  await a.look(0, 0.9, true); a.activateItem(); await sleep(2500)
  check('boire à la gourde', (n = await eau(a)) >= 71 && n <= 75 && await gorgees('Essai_Un') === 5, n)
  // La première source, à côté du départ
  a.chat('/desert tp source_1'); await sleep(5000)
  await cmd('execute as Essai_Un in minecraft:overworld run tp Essai_Un -2213.5 86.2 2248.5'); await sleep(3000)
  await a.lookAt(new Vec3(-2216.5, 85.5, 2248.5), true); await sleep(1200)
  a.activateItem(); await sleep(2000)
  check('remplir la gourde à la source', await gorgees('Essai_Un') === 6, await cmd('data get entity Essai_Un SelectedItem'))

  await niveau('Essai_Deux', 0); const vie = b.health; await sleep(9000)
  check('mourir de soif', b.health < vie, `${vie} -> ${b.health}`)
  await niveau('Essai_Deux', 100)

  // ── Tempête et carnet
  await cmd('desert tempete 1', 4000)
  check('tempête', /tempête : oui/.test(await cmd('desert statut')))
  await cmd('desert calme', 2500)
  check('fin de tempête', /tempête : non/.test(await cmd('desert statut')))
  a.chat('/desert tp atlantide'); await sleep(7000)
  check('découverte d\'Atlantide', /atlantide/.test(fs.readFileSync('server/plugins/Desert/partie.yml', 'utf8')))
  b.chat('/carnet'); b.chat('/desert statut'); await sleep(1500)
  check('/desert réservé aux admins', !b.heard.some(t => /clés posées/.test(t)))

  // ── Les quatre clés, la cloche, la mer
  await cmd('desert jour 96', 2000)
  check('jour 96', /Jour 96 /.test(await cmd('desert statut')))
  await cmd('clear Essai_Un')
  const socles = [[0, -24], [20, -4], [0, 16], [-20, -4]]
  for (let n = 0; n < 4; n++) {
    const [x, z] = socles[n]
    await cmd(`tp Essai_Un ${x + (x ? 0 : 1.5) + 0.5} -32 ${z + (x ? 1.5 : 0) + 0.5}`, 2500)
    a.chat(`/desert cle ${n + 1}`); await sleep(1200)
    const cle = a.inventory.items().find(i => i.name === 'tripwire_hook')
    if (!cle) { check('clé ' + (n + 1), false, 'pas reçue'); continue }
    await a.equip(cle, 'hand'); await sleep(400)
    const s = a.blockAt(new Vec3(x, -32, z)); if (s) await a.activateBlock(s).catch(e => console.log(e.message))
    await sleep(1200)
  }
  check('quatre clés posées', /clés posées : 4\/4/.test(await cmd('desert statut')))
  check('Atlantide à sec avant', await bloc(616, 90, -1100, 'air'))
  await cmd('tp Essai_Un 2.5 -32 -3.5', 2500)
  const cloche = a.blockAt(new Vec3(0, -32, -4))
  await a.activateBlock(cloche).catch(() => {}); await sleep(1000)
  check('la cloche demande confirmation', a.heard.some(t => /Accroupis-toi/.test(t)), a.heard.slice(-5))
  a.setControlState('sneak', true); await sleep(600); await a.activateBlock(cloche).catch(() => {}); await sleep(1500); a.setControlState('sneak', false)
  await cmd('gamemode creative @a'); await cmd('tp @a 616 130 -1144', 3000)
  await sleep(62000)
  check('la mer monte', /mer : de retour/.test(await cmd('desert statut')))
  check('la Bonde est sous l\'eau', await bloc(10, -30, -4, 'water'))
  for (let i = 0; i < 45 && !/^mer: 95$/m.test(fs.readFileSync('server/plugins/Desert/partie.yml', 'utf8')); i++) await sleep(5000)
  await sleep(4000)
  check('Atlantide sous la mer', await bloc(616, 90, -1100, 'water') && await bloc(616, 95, -1100, 'water'))
  check('la mer s\'arrête à 95', await bloc(616, 96, -1100, 'air'))
  // Un endroit jamais visité : il doit se remplir en se chargeant
  await cmd('forceload add 1400 -900', 9000)
  check('les nouveaux chunks se remplissent', await bloc(1400, 95, -900, 'water'))
  // Vitesse de la prégénération
  await cmd('desert pregenerer', 60000); await cmd('desert pregenerer stop', 3000)
  const fait = +(fs.readFileSync('server/plugins/Desert/partie.yml', 'utf8').match(/suivant: (\d+)/) || [0, 0])[1]
  check('prégénération', fait > 500, fait)
  console.log(`Prégénération : ${fait} chunks sur 391876 en 60 s, soit ${(391876 / fait / 60).toFixed(1)} h pour toute la carte`)
  console.log(execFileSync('du', ['-sh', 'server/world']).toString())
  a.quit(); b.quit()
}
main().catch(e => check('déroulement', false, e.stack)).finally(() => {
  console.log(`${results.filter(Boolean).length} / ${results.length} réussis`)
  process.exit(results.every(Boolean) && results.length > 20 ? 0 : 1)
})

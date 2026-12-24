#!/usr/bin/env node
// Runs the balance simulator: node balance/run.js [--set name=value,...] [--sweep name=from..to] [--tune] [--list word]
// Prints the report, says what changed since the last run, and writes build/balance/{report.txt,index.html}.
'use strict';
const fs = require('fs'), path = require('path');
const Balance = require('./model.js');
const read = f => JSON.parse(fs.readFileSync(path.join(__dirname, f), 'utf8'));
const args = process.argv.slice(2);
const option = name => { const i = args.indexOf('--' + name); return i < 0 ? null : args[i + 1] && !args[i + 1].startsWith('--') ? args[i + 1] : ''; };
for (const a of args.filter(a => a.startsWith('--'))) if (!['--set', '--sweep', '--tune', '--list', '--out'].includes(a)) { console.error('No such option: ' + a); process.exit(2); }

const game = read('game.json'), measured = Balance.counted(read('measured.json'), read('ruins.json')), settings = read('settings.json');
const knobs = Balance.knobs(game, settings), v = Balance.values(knobs);
const set = (id, value) => {
  if (!(id in v)) { console.error(`No number called "${id}". Look for it with --list WORD.`); process.exit(2); }
  if (!isFinite(value)) { console.error(`"${id}" needs a number.`); process.exit(2); }
  v[id] = value;
};
if (option('list') !== null) {
  for (const [id, k] of Object.entries(knobs)) if ((id + k.what).toLowerCase().includes(option('list').toLowerCase())) console.log(`${id.padEnd(28)} ${String(k.value).padStart(8)}  ${k.from.padEnd(5)}  ${k.what}`);
  process.exit(0);
}
if (option('set')) for (const one of option('set').split(',')) { const [id, x] = one.split('='); set(id.trim(), parseFloat(x)); }

const show = (x, unit = '') => !isFinite(x) ? 'never' : (Math.abs(x) >= 100 ? Math.round(x).toLocaleString('en-US') : Math.abs(x) >= 10 ? x.toFixed(0) : x.toFixed(1)) + (unit && unit !== '%' && unit !== '×' ? ' ' : '') + unit;
const goals = s => Balance.check(s.metrics, settings.goals);

if (option('sweep')) {
  const m = option('sweep').match(/^([^=]+)=([\d.]+?)\.\.([\d.]+)$/);
  if (!m) { console.error('Use --sweep name=from..to'); process.exit(2); }
  console.log(m[1].padEnd(12) + settings.goals.map(g => g.metric.padStart(15)).join(''));
  for (let i = 0; i <= 8; i++) {
    set(m[1], +m[2] + (m[3] - m[2]) * i / 8);
    console.log(String(+v[m[1]].toPrecision(4)).padEnd(12) + goals(Balance.simulate(v, game, measured, settings, {players: 300})).map(g => ((g.state === 'ok' ? '' : '!') + show(g.is)).padStart(15)).join(''));
  }
  process.exit(0);
}

const lines = [], say = (s = '') => lines.push(s);
let found = null;
if (option('tune') !== null) {
  found = Balance.tune(v, game, measured, settings, {progress: (step, round, cost) => console.error(`  steps of ×${step}, round ${round + 1}: ${cost.toFixed(3)} off`)});
  Object.assign(v, found.changes);
}
const s = Balance.simulate(v, game, measured, settings);
say(`${s.careers} careers of ${s.hours} hours, worked out from rules of thumb. Numbers marked "guess" by --list are not the game's.`);
if (found) {
  say(); say('To meet the goals, change:');
  for (const [id, x] of Object.entries(found.changes)) say(`  ${id.padEnd(28)} ${String(knobs[id].value).padStart(8)} -> ${x}`);
  if (!Object.keys(found.changes).length) say('  nothing');
}
say(); say('Goals');
for (const g of goals(s)) say(`  ${g.state === 'ok' ? 'ok  ' : g.state === 'low' ? 'LOW ' : 'HIGH'} ${g.says.padEnd(62)} ${show(g.is, g.unit).padStart(12)}   want ${g.low} to ${g.high}`);
say(); say('What a layer is worth                 coins/h of    coins/h with    minutes per    hours until');
say('                                      searching      the way there     artifact      picked clean');
for (const w of s.worthIt) say(`  ${w.name.padEnd(30)} ${show(w.search).padStart(12)} ${show(w.hour).padStart(15)} ${show(w.artifactEvery).padStart(14)} ${show(w.runs).padStart(15)}`);
say(); say('Ruins                                    in the       near one      come upon     artifacts       worth of');
say('                                          layer       way down     first time        in one     one, coins');
for (const l of s.layers) if (l.ruin.near) say(`  ${l.name.padEnd(30)} ${show(l.ruin.near).padStart(12)} ${l.ruin.met.toFixed(1).padStart(14)} ${(l.ruin.met * v['ruins.seen']).toFixed(1).padStart(14)} ${l.ruin.artifacts.toFixed(2).padStart(13)} ${show(l.ruin.worth).padStart(14)}`);
say(); say('A career, half of players (and from the lowest to the highest tenth)');
for (const h of [2, 5, 10, 20, 40, 60].filter(h => h <= s.hours)) {
  const p = c => { const x = s.curves[c][h - 1]; return `${show(x.mid)} (${show(x.low)}–${show(x.high)})`; };
  say(`  ${String(h).padStart(3)} h   earned ${p('earned').padEnd(26)} artifacts ${p('kinds').padEnd(18)} layers known ${p('deep')}`);
}
say(); say('Artifacts          found each    of players who ever find one');
for (const k of [...s.byKind].sort((a, b) => b.each - a.each)) say(`  ${k.name.padEnd(20)} ${k.each.toFixed(1).padStart(6)} ${Math.round(k.have).toString().padStart(6)}%   ${k.rarity.toLowerCase()}`);
say(); say('Also');
const m = s.metrics;
say(`  a trip brings ${show(m.tripEarly)} early and ${show(m.tripLate)} late; the bag is full on ${show(m.fullBags, '%')} of trips; one death in ${show(m.deadHours)} h; no money for gear on ${show(m.brokeTrips, '%')} of trips`);
say(`  every artifact but the one-of-a-kind ones owned after: ${show(m.allKinds, 'h')}; anything one-of-a-kind ever found by ${show(m.legendaryEver, '%')} of players; the Boiler known after: ${show(m.bottomAt, 'h')}`);
say(`  ruins opened: ${show(m.ruinsEach)}; of all artifacts found, ${show(m.ruinsShare, '%')} were in one`);
for (const t of s.byType) say(`  ${t.name.padEnd(8)} earned ${show(t.earned).padStart(8)}   artifacts ${String(t.kinds).padStart(2)}   layers ${String(t.deep).padStart(2)}   deaths ${t.deaths}`);

const out = option('out') || path.join(__dirname, '..', 'build', 'balance');
fs.mkdirSync(out, {recursive: true});
const lastFile = path.join(out, 'last.json');
if (fs.existsSync(lastFile)) {
  const last = JSON.parse(fs.readFileSync(lastFile, 'utf8'));
  const moved = settings.goals.filter(g => Math.abs((m[g.metric] ?? 1e9) - (last[g.metric] ?? 1e9)) > 0.02 * Math.abs(last[g.metric] ?? 1e9));
  if (moved.length) { say(); say('Since the last run'); for (const g of moved) say(`  ${g.says.padEnd(62)} ${show(last[g.metric] ?? Infinity)} -> ${show(m[g.metric], g.unit)}`); }
}
fs.writeFileSync(lastFile, JSON.stringify(m));
fs.writeFileSync(path.join(out, 'report.txt'), lines.join('\n') + '\n');
const page = path.join(__dirname, 'page.html');
if (fs.existsSync(page)) {
  const safe = x => JSON.stringify(x).replace(/</g, '\\u003c');
  fs.writeFileSync(path.join(out, 'index.html'), fs.readFileSync(page, 'utf8')
    .replace('/*MODEL*/', () => fs.readFileSync(path.join(__dirname, 'model.js'), 'utf8'))
    .replace('/*DATA*/', () => `const game = ${safe(game)}, measured = ${safe(measured)}, settings = ${safe(settings)};`));
}
console.log(lines.join('\n'));

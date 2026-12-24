// node --test balance/model.test.js
'use strict';
const test = require('node:test'), assert = require('node:assert/strict'), fs = require('fs'), path = require('path');
const B = require('./model.js');
const read = f => JSON.parse(fs.readFileSync(path.join(__dirname, f), 'utf8'));
const game = read('game.json'), measured = B.counted(read('measured.json'), read('ruins.json')), settings = read('settings.json');
const fresh = () => B.values(B.knobs(game, settings));
const run = (v, players = 200, seed = 1) => B.simulate(v, game, measured, settings, {players, seed});

test('the same dice give the same careers, others nearly the same', () => {
  assert.deepEqual(run(fresh()).metrics, run(fresh()).metrics);
  const a = run(fresh(), 600, 1).metrics, b = run(fresh(), 600, 2).metrics;
  for (const m of ['tripEarly', 'hourLate', 'kinds20', 'portShare']) assert.ok(Math.abs(a[m] / b[m] - 1) < 0.15, `${m}: ${a[m]} against ${b[m]}`);
});

test('what an hour in the Edge is worth agrees with working it out by hand', () => {
  const v = fresh(), edge = B.layers(v, game, measured)[0], m = measured.THE_EDGE;
  const here = game.layers[0], artifact = here.shares.reduce((a, s, r) => a + s * game.worth[r], 0);
  const places = 60 * v['search.floor'] / (m.floor / m.places);
  assert.ok(Math.abs(edge.searchHour / (places * (here.artifacts * artifact + here.small * game.small.worth)) - 1) < 0.01);
});

test('the rarities of each layer are the game\'s', () => {
  B.layers(fresh(), game, measured).forEach((l, i) => l.bags.forEach((b, r) => assert.ok(Math.abs(b.share - game.layers[i].shares[r]) < 0.002)));
});

test('more to find and higher prices bring more', () => {
  const base = run(fresh()).metrics.hourEarly;
  const more = fresh(); for (const id in more) if (id.startsWith('artifacts.')) more[id] *= 1.5;
  assert.ok(run(more).metrics.hourEarly > base * 1.15);
  const dear = fresh(); dear['pays.common'] *= 2;
  assert.ok(run(dear).metrics.hourEarly > base * 1.1);
});

test('an artifact lies only in the layers it is given', () => {
  const v = fresh();
  v['from.SWARM'] = 9; v['to.LIMPET_GRIP'] = 0; v['weight.PASSENGER'] = 0;
  const n = id => game.kinds.findIndex(k => k.id === id);
  B.layers(v, game, measured).forEach((l, i) => {
    const here = l.bags.flatMap(b => b.kinds.map(k => k[0]));
    assert.equal(here.includes(n('SWARM')), i >= 9);
    assert.equal(here.includes(n('LIMPET_GRIP')), i === 0);
    assert.ok(!here.includes(n('PASSENGER')));
  });
  assert.equal(run(v).byKind[n('PASSENGER')].each, 0);
});

test('a layer with no unique artifacts gives their share to the others', () => {
  const v = fresh();
  for (const k of game.kinds) if (k.rarity === 'UNIQUE') v['from.' + k.id] = 5;
  const edge = B.layers(v, game, measured)[0];
  assert.equal(edge.bags[2].share, 0);
  assert.ok(Math.abs(edge.bags[0].share + edge.bags[1].share - 1) < 1e-9);
});

test('a layer that is picked clean brings nothing more', () => {
  const v = fresh(); v['reach.share'] = 0.001; v['ruins.many'] = 0; v['deepest'] = 0;
  const s = run(v, 60);
  assert.ok(s.curves.earned[59].mid - s.curves.earned[29].mid < 60);
});

test('what a ruin is worth agrees with working it out by hand', () => {
  const v = fresh(), all = B.layers(v, game, measured);
  // In the Edge there is nothing but common artifacts in one; from the Cloud Floor down they are as rare as any that lie about.
  const worth = (id, artifact) => { const l = measured[id].left; return l.artifacts * artifact + l.finds * game.small.worth + l.coins + l.gear * v['ruins.gear']; };
  const cloud = all.findIndex(l => l.id === 'CLOUD_FLOOR');
  assert.ok(Math.abs(all[0].ruin.worth - worth('THE_EDGE', game.worth[0])) < 1e-6);
  assert.ok(Math.abs(all[cloud].ruin.worth / worth('CLOUD_FLOOR', all[cloud].artifactWorth) - 1) < 1e-6);
});

test('nothing in a ruin is rarer than the game lets it be so deep', () => {
  B.layers(fresh(), game, measured).forEach((l, i) => {
    l.ruin.bags.forEach((b, r) => assert.equal(b.share > 0, r <= game.layers[i].ruinsBest, `${l.id}, ${B.RARITIES[r]}`));
    assert.ok(Math.abs(l.ruin.bags.reduce((a, b) => a + b.share, 0) - 1) < 1e-9);
  });
});

test('ruins run out, and bring more when there are more of them', () => {
  const few = fresh(); few['deepest'] = 3; few['reach.share'] = 1e-4;
  const s = run(few, 100), there = B.layers(few, game, measured).slice(0, 4).reduce((a, l) => a + l.ruin.near, 0);
  assert.ok(s.metrics.ruinsEach > 0 && s.metrics.ruinsEach < there, `${s.metrics.ruinsEach} of ${there}`);
  const more = fresh(); more['ruins.many'] = 3;
  const a = run(fresh(), 400).metrics, b = run(more, 400).metrics;
  assert.ok(b.ruinsEach > 2 * a.ruinsEach && b.hourLate > a.hourLate && b.ruinsShare > a.ruinsShare);
  const none = fresh(); none['ruins.many'] = 0;
  assert.equal(run(none).metrics.ruinsEach, 0);
});

test('coins and artifacts add up, and nobody owes anything', () => {
  const s = run(fresh());
  for (const c of ['earned', 'kinds', 'deep']) assert.ok(s.curves[c].every(x => x.low <= x.mid && x.mid <= x.high));
  assert.ok(s.curves.coins.every(x => x.low >= 0));
  assert.ok(s.curves.earned.every((x, i, all) => !i || x.mid >= all[i - 1].mid));
  assert.ok(Math.abs(s.byLayer.reduce((a, l) => a + l.coins, 0) - 100) < 1e-6);
});

test('goals say low, high or met', () => {
  const g = [{metric: 'a', low: 2, high: 4}];
  assert.equal(B.check({a: 1}, g)[0].state, 'low');
  assert.equal(B.check({a: 3}, g)[0].state, 'ok');
  assert.equal(B.check({a: Infinity}, g)[0].state, 'high');
  assert.throws(() => B.check({}, g));
});

test('settings that name no number are refused', () => {
  assert.throws(() => B.knobs(game, Object.assign({}, settings, {changes: {'pays.gold': 3}})));
  for (const g of settings.goals) for (const t of g.turns) assert.ok(Object.keys(fresh()).some(id => t.endsWith('*') ? id.startsWith(t.slice(0, -1)) : id === t), t);
});

test('tuning gets closer to the goals and turns only what they allow', () => {
  const one = Object.assign({}, settings, {goals: settings.goals.filter(g => ['storeTrips', 'kitShare'].includes(g.metric))});
  const off = () => Object.assign(fresh(), {'store.markup': 2.5, 'pays.common': 120, 'cost.kit': 20});
  const v = off(), found = B.tune(v, game, measured, one, {players: 60});
  assert.ok(found.after < found.before);
  for (const id in found.changes) assert.ok(['store.markup', 'pays.common', 'cost.kit'].includes(id), id);
  assert.deepEqual(v, off(), 'what was handed in is left as it was');
  const after = B.check(B.simulate(Object.assign(v, found.changes), game, measured, one, {players: 400}).metrics, one.goals);
  assert.ok(after.every(g => g.state === 'ok'), JSON.stringify(after.map(g => [g.metric, g.is])));
});

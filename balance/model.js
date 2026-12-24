// The balance simulator: plays out many players' careers by rules of thumb, not by running the game.
// It works from game.json (what the game's code says), measured.json and ruins.json (what lies in the abyss, and
// what people left behind there) and settings.json (guesses about players, prices the game hasn't got yet, and
// what we want it to feel like).
// The same file runs in node (run.js) and in the page (page.html). How it works: docs/game/balance.md.
(function (root) {
'use strict';

const RARITIES = ['COMMON', 'RARE', 'UNIQUE', 'LEGENDARY'];

/** A small, fast generator, so the same seed always gives the same careers. */
function dice(seed) {
  let a = seed >>> 0;
  return () => {
    a = a + 0x6D2B79F5 | 0;
    let t = Math.imul(a ^ a >>> 15, 1 | a);
    t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t;
    return ((t ^ t >>> 14) >>> 0) / 4294967296;
  };
}

function poisson(mean, roll) {
  if (mean <= 0) return 0;
  const limit = Math.exp(-Math.min(mean, 40));
  let n = 0;
  for (let p = roll(); p > limit; p *= roll()) n++;
  return n;
}

const clamp = (x, a, b) => Math.max(a, Math.min(b, x));
const mid = (list, q) => {
  if (!list.length) return NaN;
  const s = [...list].sort((a, b) => a - b);
  return s[clamp(Math.floor(q * (s.length - 1) + 0.5), 0, s.length - 1)];
};

/**
 * Every number that can be turned, by name: from the game where it has it, from the settings where it doesn't yet.
 * Each is {value, from: 'game' | 'guess', what}.
 */
function knobs(game, settings) {
  const out = {};
  const add = (id, value, from, what) => { out[id] = {value, from, what}; };
  const first = game.layers[0], last = game.layers[game.layers.length - 1];
  const depth = l => (l.top + l.end) / 2 / last.end;
  const line = i => {
    const slope = (last.shares[i] - first.shares[i]) / (depth(last) - depth(first));
    const top = first.shares[i] - slope * depth(first);
    return [top, top + slope];
  };
  const common = line(0), unique = line(2);
  const tidy = x => Math.round(x * 1000) / 1000;
  add('common.top', tidy(common[0]), 'game', 'Share of artifacts that are common, at the very top');
  add('common.bottom', tidy(common[1]), 'game', 'The same, at the very bottom');
  add('unique.top', tidy(unique[0]), 'game', 'Share of artifacts that are unique, at the very top');
  add('unique.bottom', tidy(unique[1]), 'game', 'The same, at the very bottom');
  RARITIES.forEach((r, i) => add('pays.' + r.toLowerCase(), game.worth[i], 'game', `What the hall pays for a ${r.toLowerCase()} artifact`));
  add('pays.small', game.small.worth, 'game', 'What the hall pays for a small find');
  add('pays.known', game.known, 'game', 'Times the price once it is known what the artifact is');
  add('pays.new', game.newToHim, 'game', 'What the hall adds for a kind it never had, of the plain price, to everybody of the party');
  add('store.markup', game.soldOn, 'game', 'Times what the hall pays: the price of a relic in its store');
  for (const l of game.layers) {
    add('artifacts.' + l.id, l.artifacts, 'game', `${l.name}: chance that a place for a find holds an artifact`);
    add('small.' + l.id, l.small, 'game', `${l.name}: chance, if not, of a small find`);
  }
  for (const k of game.kinds) {
    add('weight.' + k.id, 1, 'game', `${k.name}: how often it comes up against others of its rarity`);
    add('from.' + k.id, 0, 'game', `${k.name}: the first layer it lies in, counted from 0, the Edge`);
    add('to.' + k.id, game.layers.length - 1, 'game', `${k.name}: the last layer it lies in`);
  }
  add('ruins.many', 1, 'game', 'Ruins: times as many as the game builds');
  add('ruins.artifacts', 1, 'game', 'Ruins: times as many artifacts in one as the game puts there');
  for (const [id, s] of Object.entries(settings.guesses)) add(id, s.value, 'guess', s.what);
  for (const [id, value] of Object.entries(settings.changes || {})) {
    if (!out[id]) throw new Error(`settings.json changes "${id}", which is no number of the simulator's`);
    out[id].value = value;
  }
  return out;
}

const values = k => Object.fromEntries(Object.entries(k).map(([id, e]) => [id, e.value]));

/** What was counted in the abyss and in its ruins, layer by layer. */
const counted = (measured, ruins) => Object.fromEntries(Object.entries(measured).map(([id, m]) => [id, Object.assign({}, m, {left: ruins[id]})]));

/** What the numbers come to in each layer, before anybody plays. */
function layers(v, game, measured) {
  const last = game.layers[game.layers.length - 1];
  const pays = RARITIES.map(r => v['pays.' + r.toLowerCase()]);
  return game.layers.map((l, i) => {
    const m = measured[l.id];
    const depth = (l.top + l.end) / 2 / last.end;
    const common = clamp(v['common.top'] + (v['common.bottom'] - v['common.top']) * depth, 0, 1);
    const unique = clamp(v['unique.top'] + (v['unique.bottom'] - v['unique.top']) * depth, 0, 1 - common);
    const bags = [common, 1 - common - unique, unique].map((share, r) => {
      const kinds = [];
      game.kinds.forEach((k, n) => {
        const w = k.rarity === RARITIES[r] && i >= v['from.' + k.id] && i <= v['to.' + k.id] ? v['weight.' + k.id] : 0;
        if (w > 0) kinds.push([n, w]);
      });
      return {share, kinds, all: kinds.reduce((a, k) => a + k[1], 0)};
    });
    // A rarity none of whose kinds lies here leaves its share to the others.
    const whole = bags.reduce((a, b) => a + (b.all ? b.share : 0), 0);
    for (const b of bags) b.share = b.all && whole ? b.share / whole : 0;
    const artifact = v['artifacts.' + l.id];
    const small = Math.min(v['small.' + l.id], 1 - artifact);
    // Places for a find passed in a minute of looking about, while there are fresh ones.
    const placesAMinute = v['search.floor'] * v['walk.' + l.id] / (m.floor / Math.max(1, m.places));
    const worth = bags.reduce((a, b, r) => a + b.share * pays[r], 0);
    // In a ruin there is nothing rarer than the game allows so deep. What that shuts out goes to the others.
    const left = m.left, allowed = bags.reduce((a, b, r) => a + (r <= l.ruinsBest ? b.share : 0), 0);
    const ruin = {
      near: left.near * v['ruins.many'], met: left.met * v['ruins.many'], artifacts: left.artifacts * v['ruins.artifacts'], finds: left.finds,
      coins: left.coins, gear: left.gear * v['ruins.gear'], slots: left.slots * v['ruins.gear'], bags: bags.map((b, r) => Object.assign({}, b, {share: r <= l.ruinsBest && allowed ? b.share / allowed : 0}))
    };
    ruin.worth = ruin.artifacts * ruin.bags.reduce((a, b, r) => a + b.share * pays[r], 0) + ruin.finds * v['pays.small'] + ruin.coins + ruin.gear;
    return {
      id: l.id, name: l.name, depth, bags, artifact, small, placesAMinute,
      places: m.placesNear * v['reach.share'],
      artifactWorth: worth, ruin,
      // Coins an hour of looking about brings, sold at the hall.
      searchHour: 60 * placesAMinute * (artifact * worth + small * v['pays.small'])
    };
  });
}

/** One career. Returns what was so at each full hour, and the events the goals ask about. */
function career(v, game, ls, type, roll, hours) {
  const bottom = v['deepest'];
  const kinds = game.kinds;
  const pays = kinds.map(k => v['pays.' + k.rarity.toLowerCase()]);
  const have = new Uint8Array(kinds.length), known = new Uint8Array(kinds.length), sold = new Uint16Array(kinds.length);
  const seen = new Float64Array(ls.length), opened = new Uint16Array(ls.length);
  const singles = kinds.map((k, i) => k.rarity === 'LEGENDARY' ? i : -1).filter(i => i >= 0);
  const singlePlaces = ls.slice(3).reduce((a, l) => a + l.places / v['reach.share'], 0);
  let t = 0, coins = game.firstCoins, earned = 0, spent = 0, deep = -1, progress = 0, trust = 0, an = 0, relic = false;
  const out = {earned: [], coins: [], kinds: [], deep: [], first: {}, trips: [], deaths: 0, lost: 0, sales: 0, port: 0, contact: 0,
    bought: 0, found: 0, full: 0, byLayer: new Float64Array(ls.length), reached: new Float64Array(ls.length).fill(NaN), all: NaN, noKit: 0,
    byKind: new Uint16Array(kinds.length), foundIn: new Float64Array(ls.length), allFound: NaN, luck: 0, opened, inRuins: 0};
  const distinct = () => have.reduce((a, b) => a + (b ? 1 : 0), 0);
  const findable = kinds.filter(k => k.rarity !== 'LEGENDARY').length;
  const ever = new Uint8Array(kinds.length);

  const note = until => {
    while (out.earned.length < Math.min(hours, Math.floor(until))) {
      out.earned.push(earned); out.coins.push(coins); out.kinds.push(distinct()); out.deep.push(deep + 1);
    }
  };
  const draw = bags => {
    let d = roll(), bag = null;
    for (const b of bags) { if (b.share && (bag = b, d -= b.share) < 0) break; }
    let w = roll() * bag.all;
    for (const [n, weight] of bag.kinds) if ((w -= weight) < 0) return n;
    return bag.kinds[bag.kinds.length - 1][0];
  };
  // Deep down one sets out from a base, and goes all the way up only every few trips.
  const there = (goal, cross) => 2 * cross * goal / (goal >= v['base.from'] ? v['base.trips'] : 1);
  const crossing = () => v['minutes.known'] * type.pace * (1 - Math.min(0.35, 0.04 * distinct()));
  /** What is found in so many minutes of looking about in a layer. */
  const search = (i, minutes, haul) => {
    const l = ls[i];
    const fresh = Math.max(0, 1 - seen[i] / Math.max(1, l.places));
    const places = l.placesAMinute * minutes * type.eyes * fresh;
    seen[i] += places;
    for (let n = poisson(places * l.artifact, roll); n > 0; n--) haul.push([draw(l.bags), i]);
    for (let n = poisson(places * l.small, roll); n > 0; n--) haul.push([-1, i]);
    if (i >= 3) out.luck += places / singlePlaces * v['legend.help'] * singles.length;
    if (i >= 3) for (const k of singles) if (!ever[k] && roll() < places / singlePlaces * v['legend.help']) haul.push([k, i]);
  };
  /** The ruins somebody comes upon who goes so much of one way through a layer. What they have emptied stays empty, and there are only so many. */
  const ruins = (i, haul, share) => {
    const r = ls[i].ruin, notices = Math.min(1, v['ruins.seen'] * type.eyes);
    const fresh = Math.max(0, 1 - opened[i] / Math.max(1, r.near));
    for (let n = poisson(r.met * notices * share * fresh, roll); n > 0; n--) {
      opened[i]++;
      for (let a = poisson(r.artifacts, roll); a > 0; a--) haul.push([draw(r.bags), i, true]);
      for (let a = poisson(r.finds, roll); a > 0; a--) haul.push([-1, i]);
      const much = 2 * roll();
      haul.coins += r.coins * much; haul.gear += r.gear * much; haul.slots += r.slots * much;
    }
  };

  while (t < hours) {
    // Gear for the trip, and with money to spare something from the store.
    let kit = coins >= v['cost.kit'];
    if (kit) { coins -= v['cost.kit']; spent += v['cost.kit']; } else out.noKit++;
    const missing = kinds.map((k, i) => i).filter(i => !have[i] && kinds[i].rarity !== 'LEGENDARY');
    if (missing.length && roll() < v['store.stocks']) {
      const i = missing[Math.floor(roll() * missing.length)];
      const price = pays[i] * v['store.markup'];
      if (coins - price >= 2 * v['cost.kit']) {
        coins -= price; spent += price; have[i] = known[i] = 1; out.bought++;
      }
    }
    // A blood relic to set up below, once, and what else money goes on: materials, clothes, thread.
    if (!relic && coins >= v['cost.relic'] + 2 * v['cost.kit']) { coins -= v['cost.relic']; spent += v['cost.relic']; relic = true; }
    const other = Math.min(Math.max(0, coins - 3 * v['cost.kit']), an * v['cost.other']);
    coins -= other; spent += other;
    // Where to: on into the next layer if they dare and can, or else wherever pays best of what they know.
    const next = deep + 1;
    const pushes = next <= bottom && (deep < 0 || distinct() >= v['gate.each'] * Math.max(0, next - 1) && roll() < type.push);
    let goal = next, cross = crossing(), best = -1;
    if (!pushes) {
      for (let i = 0; i <= deep; i++) {
        const way = there(i, cross);
        const look = Math.max(v['trip.look'], v['trip.minutes'] - way);
        const fresh = Math.max(0, 1 - seen[i] / Math.max(1, ls[i].places));
        const worth = ls[i].searchHour * fresh * look / (way + look) * (0.75 + 0.5 * roll());
        if (worth > best) { best = worth; goal = i; }
      }
    }
    const way = there(goal, cross);
    const look = Math.max(v['trip.look'], v['trip.minutes'] - way);
    const haul = []; haul.coins = haul.gear = haul.slots = 0;
    for (let i = 0; i < goal; i++) {
      search(i, way / goal * v['way.look'], haul);
      ruins(i, haul, 0.15); // the way is known, and so is what stands along it
    }
    search(goal, look * (pushes ? v['new.look'] : 1), haul);
    ruins(goal, haul, pushes ? look / v['minutes.new'] : 0.3);
    let minutes = way + look;
    // Whether they come back from it.
    const risk = (way / 60 * v['deaths.known'] + look / 60 * (pushes ? v['deaths.new'] : v['deaths.known'])) * type.risk * (kit ? 1 : 1.5) * (0.6 + 0.8 * ls[goal].depth);
    if (roll() < 1 - Math.exp(-risk)) {
      out.deaths++;
      minutes *= 0.7;
      const back = roll() < v['deaths.fetch'];
      if (back) minutes += way + 10;
      else {
        out.lost += haul.reduce((a, h) => a + (h[0] < 0 ? v['pays.small'] : pays[h[0]]), 0);
        haul.length = haul.coins = haul.gear = haul.slots = 0;
        // The tools and utility artifacts they had with them stay down there; augments are theirs for good.
        const with_ = kinds.map((k, i) => i).filter(i => have[i] && kinds[i].sort === 'UTILITY');
        for (let n = 0; n < v['deaths.carried'] && with_.length; n++) have[with_.splice(Math.floor(roll() * with_.length), 1)[0]] = 0;
      }
    } else if (pushes) {
      progress += look;
      if (progress >= v['minutes.new'] * type.pace) { deep = next; progress = 0; out.reached[deep] = t + minutes / 60; }
    }
    // The bag, dearest for its size first.
    const slots = h => h[0] < 0 ? 0.2 : kinds[h[0]].slots;
    const price = h => h[0] < 0 ? v['pays.small'] : pays[h[0]];
    haul.sort((a, b) => price(b) / slots(b) - price(a) / slots(a));
    let room = game.bag - v['kit.slots'];
    const hollow = kinds.findIndex(k => k.id === 'HOLLOW_CHEST');
    if (hollow >= 0 && have[hollow]) room += 32;
    const home = haul.filter(h => (room -= slots(h)) >= 0 || (room += slots(h), false));
    if (home.length < haul.length) out.full++;
    // Gear out of ruins brings the least for its size, so it gets what room is left.
    const gear = haul.gear * Math.min(1, room / Math.max(1, haul.slots));
    // What is kept, and what the rest would bring at each door.
    const sell = [];
    let hall = 0, port = 0, fresh = 0;
    for (const h of home) {
      const [k, i] = h;
      if (k < 0) {
        hall += v['pays.small']; port += v['pays.small'] * v['smuggler.times'];
        out.byLayer[i] += v['pays.small'];
        continue;
      }
      out.found++; out.byKind[k]++; out.foundIn[i]++;
      if (h[2]) out.inRuins++;
      const r = kinds[k].rarity;
      const at = t + minutes / 60;
      if (out.first.any === undefined) out.first.any = at;
      if (out.first[r] === undefined) out.first[r] = at;
      if (!ever[k]) {
        ever[k] = 1;
        if (kinds.every((q, n) => ever[n] || q.rarity === 'LEGENDARY')) out.allFound = at;
      }
      if (!have[k] && roll() < v['keeps']) { have[k] = known[k] = 1; continue; }
      const plain = pays[k];
      // A "?" goes for less, or the assayer tells them what it is first, if that pays.
      const named = plain * v['pays.known'] - (known[k] ? 0 : v['cost.assay']);
      const blind = known[k] ? 0 : plain * v['pays.unknown'];
      // Something the hall never had brings a little more, but only there.
      const extra = sold[k] ? 0 : plain * v['pays.new'];
      hall += Math.max(named, blind); fresh += extra; port += Math.max(plain * v['pays.known'] * v['smuggler.times'] - (known[k] ? 0 : v['cost.assay']), blind * v['smuggler.times']);
      if (named >= blind) known[k] = 1;
      sell.push(k);
      out.byLayer[i] += Math.max(named, blind);
    }
    t += (minutes + v['minutes.town']) / 60;
    if (distinct() >= findable && isNaN(out.all)) out.all = t;
    let got = haul.coins + gear;
    if (hall > 0) {
      out.sales++;
      const anHour = an || 60 * hall / minutes;
      const contact = trust >= v['smuggler.trust'];
      const mine = contact ? hall * v['contact.times'] : hall;
      if (port - mine - (contact ? 0 : fresh) > anHour * v['minutes.port'] / 60) {
        got += port; trust += port; out.port++; t += v['minutes.port'] / 60;
      } else {
        got += mine;
        if (contact) out.contact++; else { got += fresh; for (const k of sell) sold[k]++; }
      }
    }
    coins += got; earned += got;
    const rate = got / ((minutes + v['minutes.town']) / 60);
    an = an ? an * 0.8 + rate * 0.2 : rate;
    out.trips.push([t, got, goal, minutes]);
    note(t);
  }
  note(hours);
  return Object.assign(out, {spent, finalCoins: coins, hours});
}

/** Many careers of each type of player, and what they come to. */
function simulate(v, game, measured, settings, options = {}) {
  const hours = options.hours || settings.hours, n = options.players || settings.players;
  const ls = layers(v, game, measured);
  const careers = [];
  Object.entries(settings.types).forEach(([name, type], k) => {
    for (let i = 0; i < Math.round(n * type.share); i++) careers.push(Object.assign(career(v, game, ls, type, dice((options.seed || 1) * 7919 + k * 100003 + i * 31), hours), {type: name}));
  });
  const over = f => careers.map(f);
  const at = (what, h) => over(c => c[what][Math.min(h, hours) - 1]);
  const spread = list => ({low: mid(list, 0.1), mid: mid(list, 0.5), high: mid(list, 0.9)});
  const curve = what => Array.from({length: hours}, (_, h) => spread(at(what, h + 1)));
  const never = f => over(c => { const x = f(c); return x === undefined || isNaN(x) ? Infinity : x; });
  const sum = f => careers.reduce((a, c) => a + f(c), 0);
  const window = (a, b) => careers.flatMap(c => c.trips.filter(x => x[0] >= a && x[0] < b));
  const early = window(4, 12).map(x => x[1]), late = window(30, 40).map(x => x[1]);
  const income = (a, b) => { const w = window(a, b); return w.reduce((s, x) => s + x[1], 0) / Math.max(1, w.reduce((s, x) => s + x[3] + v['minutes.town'], 0)) * 60; };
  const worthIt = ls.slice(0, v.deepest + 1).map((l, i) => {
    const way = 2 * v['minutes.known'] * 0.8 * i / (i >= v['base.from'] ? v['base.trips'] : 1), look = Math.max(v['trip.look'], v['trip.minutes'] - way);
    return {name: l.name, hour: l.searchHour * Math.min(1, l.places / Math.max(1e-9, l.placesAMinute * look)) * look / (way + look), search: l.searchHour, runs: l.places / Math.max(1e-9, l.placesAMinute) / 60, artifactEvery: 1 / Math.max(1e-9, l.placesAMinute * l.artifact)};
  });
  const steps = worthIt.slice(1).map((w, i) => w.hour / worthIt[i].hour);
  const allFound = sum(c => c.found);
  const metrics = {
    firstArtifact: mid(never(c => c.first.any), 0.5),
    firstRare: mid(never(c => c.first.RARE), 0.5),
    firstUnique: mid(never(c => c.first.UNIQUE), 0.5),
    // From how much they passed rather than who was lucky, which would jump about from one run to the next.
    legendaryEver: 100 * sum(c => 1 - Math.exp(-c.luck)) / careers.length,
    kinds10: mid(at('kinds', 10), 0.5), kinds20: mid(at('kinds', 20), 0.5),
    allKinds: mid(never(c => c.all), 0.5),
    tripEarly: mid(early, 0.5), tripLate: mid(late, 0.5),
    hourEarly: income(4, 12), hourLate: income(30, 40),
    growth: income(30, 40) / Math.max(1, income(4, 12)),
    storeTrips: v['pays.common'] * v['store.markup'] / Math.max(1, mid(early, 0.5)),
    kitShare: 100 * v['cost.kit'] / Math.max(1, mid(early, 0.5)),
    brokeTrips: 100 * sum(c => c.noKit) / sum(c => c.trips.length),
    portShare: 100 * sum(c => c.port) / Math.max(1, sum(c => c.sales)),
    contactFrom: 100 * sum(c => c.contact) / Math.max(1, sum(c => c.sales)),
    deep20: mid(at('deep', 20), 0.5), deadHours: mid(over(c => c.hours / Math.max(1, c.deaths)), 0.5),
    fullBags: 100 * sum(c => c.full) / sum(c => c.trips.length),
    bottomAt: mid(never(c => c.reached[v.deepest]), 0.5),
    idleCoins: 100 * sum(c => c.finalCoins) / Math.max(1, sum(c => c.earned[c.earned.length - 1])),
    weakestLayer: 100 * Math.min(...steps),
    foundEach: allFound / careers.length,
    ruinsEach: sum(c => c.opened.reduce((a, b) => a + b, 0)) / careers.length, ruinsShare: 100 * sum(c => c.inRuins) / Math.max(1, allFound)
  };
  return {
    metrics, steps, worthIt, layers: ls, careers: careers.length, hours,
    curves: {earned: curve('earned'), coins: curve('coins'), kinds: curve('kinds'), deep: curve('deep')},
    byLayer: ls.map((l, i) => ({name: l.name, coins: 100 * sum(c => c.byLayer[i]) / Math.max(1, sum(c => c.byLayer.reduce((a, b) => a + b, 0))),
      artifacts: 100 * sum(c => c.foundIn[i]) / Math.max(1, allFound)})),
    byKind: game.kinds.map((k, i) => ({name: k.name, rarity: k.rarity, each: sum(c => c.byKind[i]) / careers.length, have: 100 * careers.filter(c => c.byKind[i]).length / careers.length})),
    byType: Object.keys(settings.types).map(name => {
      const some = careers.filter(c => c.type === name);
      return {name, earned: mid(some.map(c => c.earned[hours - 1]), 0.5), kinds: mid(some.map(c => c.kinds[hours - 1]), 0.5), deep: mid(some.map(c => c.deep[hours - 1]), 0.5), deaths: mid(some.map(c => c.deaths), 0.5)};
    })
  };
}

/** How each goal is met: 'ok', 'low' or 'high', and by how much on a scale where 0 is met. */
function check(metrics, goals) {
  return goals.map(g => {
    const is = metrics[g.metric];
    if (is === undefined) throw new Error('No such measure: ' + g.metric);
    const x = Math.max(isFinite(is) ? is : g.high * 4, 1e-6);
    const miss = x < g.low ? Math.log(g.low / x) : x > g.high ? Math.log(x / g.high) : 0;
    return Object.assign({}, g, {is, miss, state: miss === 0 ? 'ok' : x < g.low ? 'low' : 'high'});
  });
}

/**
 * Turns the numbers the missed goals allow to be turned until the goals are met or nothing helps any more, changing as few and as little as it
 * can. A number that isn't named by any goal is never touched. Returns the changed ones.
 */
function tune(v, game, measured, settings, options = {}) {
  const base = Object.assign({}, v), now = Object.assign({}, v);
  const players = options.players || 150;
  // Aims a little inside each goal, so that what is met here is met with other dice too.
  const inside = settings.goals.map(g => Object.assign({}, g, {low: g.low * 1.06, high: g.high / 1.06}));
  const cost = x => {
    const s = simulate(x, game, measured, settings, {players, seed: options.seed || 1});
    let c = 0;
    for (const g of check(s.metrics, inside)) {
      c += Math.min(g.miss, 3) ** 2 + (g.miss ? 0.02 : 0);
      // The poorest step is one of many: count all of them that are too poor, or mending the second poorest would seem to do nothing.
      if (g.metric === 'weakestLayer') for (const step of s.steps) c += 0.5 * Math.log(Math.max(1, g.low / 100 / step)) ** 2;
    }
    for (const id of Object.keys(base)) if (x[id] !== base[id]) c += 0.012 * Math.log(x[id] / base[id]) ** 2 + 0.003;
    return c;
  };
  const allowed = [...new Set(settings.goals.flatMap(g => g.turns))].flatMap(id => id.endsWith('*') ? Object.keys(base).filter(k => k.startsWith(id.slice(0, -1))) : [id])
    .filter(id => { if (!(id in base)) throw new Error('No such number: ' + id); return base[id] > 0; });
  const capped = /^(artifacts|small|common|unique|pays\.unknown)/;
  let best = cost(now);
  const start = best;
  for (const step of [1.5, 1.22, 1.1]) {
    for (let round = 0; round < (options.rounds || 2); round++) {
      let moved = false;
      for (const id of allowed) {
        for (const f of [step, 1 / step]) {
          const was = now[id], to = was * f;
          // On in the same direction for as long as it helps.
          let went = false;
          for (let on = to, back = was; ; on *= f) {
            if (capped.test(id)) on = Math.min(on, 0.95);
            if (on === back || on / base[id] > 6 || base[id] / on > 6) break;
            now[id] = on;
            const c = cost(now);
            if (c >= best - 1e-4) { now[id] = back; break; }
            best = c; back = on; went = moved = true;
          }
          if (went) break;
        }
      }
      if (options.progress) options.progress(step, round, best);
      if (!moved) break;
    }
  }
  const neat = x => { const p = 10 ** (Math.floor(Math.log10(x)) - 1); return Math.round(x / p) * p; };
  const changes = {};
  for (const id of allowed) {
    const x = +neat(now[id]).toPrecision(3);
    if (x !== base[id] && now[id] !== base[id]) changes[id] = x;
  }
  return {changes, before: start, after: best};
}

const api = {RARITIES, knobs, values, counted, layers, simulate, check, tune, dice, poisson};
if (typeof module !== 'undefined' && module.exports) module.exports = api; else root.Balance = api;
})(typeof self !== 'undefined' ? self : this);

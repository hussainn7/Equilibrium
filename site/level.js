/* The level at the top of the page: same geometry, scale and formula as the app.
   The scale is bent so that a typical day is always the centre (docs/SCORES.md). */
'use strict';

const TYPICAL = 36;
const clamp = (v, a, b) => Math.min(b, Math.max(a, v));
const GAMMA = Math.log(.5) / Math.log(clamp(TYPICAL, 20, 60) / 100);
const pos = load => Math.pow(clamp(load, 0, 100) / 100, GAMMA);
const loadAt = p => 100 * Math.pow(clamp(p, 0, 1), 1 / GAMMA);

function rangeFor(recovery) {
  const centre = clamp(TYPICAL * (.3 + 1.5 * recovery / 100), 15, 85);
  return [Math.round(Math.max(5, centre - 9)), Math.round(Math.min(95, centre + 9))];
}
const zone = r => r >= 65 ? 'high' : r >= 45 ? 'medium' : 'low';

/* The words are the ones the app uses during the day. */
function words(recovery, load) {
  const [low, high] = rangeFor(recovery), z = zone(recovery);
  if (load > high) return [z === 'low' ? 'That was a lot' : 'A big day', 'You’re past today’s range. An early night will help most.'];
  if (load >= low) return ['In balance', 'You’re inside today’s range. You can stop here, or keep it easy.'];
  return [{ high: 'Room to push', medium: 'A steady day', low: 'Ease off today' }[z], `A load of ${low}–${high} suits you today.`];
}

/* Load turned back into minutes at a hard pace, 5 points each. */
function asMinutes(load) {
  if (load < 1) return 'Nothing yet';
  const m = Math.round(-450 * Math.log(1 - Math.min(load, 99) / 100) / 5);
  if (m > 300) return 'More than 5 hours of hard exercise';
  const t = m < 60 ? `${m} ${m === 1 ? 'minute' : 'minutes'}` : `${Math.floor(m / 60)} h ${m % 60} min`;
  return `As much as ${t} of hard exercise`;
}

/* ---------- drawing ---------- */
const n1 = v => +v.toFixed(1);
function chamber(x, y, w, h, b, r) {
  const t = y + b, d = y + h - b;
  return `M${n1(x + r)},${n1(t)}Q${n1(x + w / 2)},${n1(t - 2 * b)} ${n1(x + w - r)},${n1(t)}Q${n1(x + w)},${n1(t)} ${n1(x + w)},${n1(t + r)}V${n1(d - r)}Q${n1(x + w)},${n1(d)} ${n1(x + w - r)},${n1(d)}Q${n1(x + w / 2)},${n1(d + 2 * b)} ${n1(x + r)},${n1(d)}Q${n1(x)},${n1(d)} ${n1(x)},${n1(d - r)}V${n1(t + r)}Q${n1(x)},${n1(t)} ${n1(x + r)},${n1(t)}Z`;
}
function bubble(a, b) {
  const k = a * .6, m = b * .8;
  return `M${n1(-a)},0C${n1(-a)},${n1(-m)} ${n1(-k)},${n1(-b)} 0,${n1(-b)}C${n1(k)},${n1(-b)} ${n1(a)},${n1(-m)} ${n1(a)},0C${n1(a)},${n1(m)} ${n1(k)},${n1(b)} 0,${n1(b)}C${n1(-k)},${n1(b)} ${n1(-a)},${n1(m)} ${n1(-a)},0Z`;
}

/* Everything grows a little with the window; only the vial stretches. */
function frame(w) {
  const k = clamp(w / 620, 1, 1.75), s = Math.min(k, 1.3);
  const vx = w < 760 ? 12 : Math.max(40, (w - 1120) / 2);
  const gy = 36 + (k - 1) * 16, gh = 100 * k, vy = gy + 14 * k, vh = 72 * k, foot = gy + gh;
  return { w, k, s, vx, vw: w - 2 * vx, gy, gh, vy, vh, cy: vy + vh * .46, bow: 5 * k, r: 13 * k, bw: 42 * k, bh: 29 * k,
    wall: 4 * k, foot, wordsY: foot + 36 * s, h: foot + 50 * s };
}
const xAt = (f, p) => { const i = f.bw / 2 + 5 * f.k; return f.vx + i + p * (f.vw - 2 * i); };
function targets(f, recovery, load) {
  const [l, h] = rangeFor(recovery), b = xAt(f, pos(load));
  return { lo: xAt(f, pos(l)), hi: xAt(f, pos(h)), b, c: b, s: 0 };
}

function draw(f, id) {
  const { k, s, vx, vy, vw, vh, w } = f, p = chamber(vx, vy, vw, vh, f.bow, f.r), a = f.bw / 2, b = f.bh / 2, sw = 1.5 * Math.min(k, 1.35), mid = vx + vw / 2;
  let t = '';
  for (let v = 0; v <= 100; v += 2) {
    const big = v % 10 === 0;
    t += `M${n1(xAt(f, pos(v)))},${n1(f.foot + 5)}v${n1((big ? 9 : 5) * s)}`;
  }
  return `<defs><clipPath id="${id}c"><path d="${p}"/></clipPath>
<filter id="${id}b" x="-20%" y="-200%" width="140%" height="500%"><feGaussianBlur stdDeviation="${n1(vh * .03)}"/></filter>
<filter id="${id}d" x="-50%" y="-200%" width="200%" height="500%"><feGaussianBlur stdDeviation="${n1(vh * .07)}"/></filter></defs>
<rect y="${n1(f.gy)}" width="${w}" height="${n1(f.gh)}" fill="url(#groove)"/><rect y="${n1(f.gy)}" width="${w}" height="${n1(11 * k)}" fill="url(#lip)"/>
<path d="M0,${n1(f.gy + .5)}H${w}" stroke="var(--shade)" opacity=".42"/><path d="M0,${n1(f.foot + .5)}H${w}" stroke="var(--line-hi)"/>
<ellipse cx="${n1(mid)}" cy="${n1(vy + vh + f.wall - 1)}" rx="${n1(vw * .485)}" ry="${n1(vh * .09)}" fill="var(--shade)" opacity="var(--shade-o)" filter="url(#${id}d)"/>
<path d="${chamber(vx - f.wall * .6, vy - f.wall, vw + f.wall * 1.2, vh + 2 * f.wall, f.bow, f.r + f.wall * .6)}" fill="var(--glass)" fill-opacity="var(--glass-o)" stroke="var(--glass-line)" stroke-opacity="var(--glass-line-o)" stroke-width=".75"/>
<path d="${p}" fill="url(#liquid)"/>
<g clip-path="url(#${id}c)"><path data-p="veilL" class="veil"/><path data-p="veilR" class="veil"/>
<rect x="${n1(vx)}" y="${n1(vy - 4)}" width="${n1(vw)}" height="${n1(vh + 8)}" fill="url(#ends)"/>
<ellipse cx="${n1(mid)}" cy="${n1(vy + vh * .83)}" rx="${n1(vw * .47)}" ry="${n1(vh * .03)}" fill="var(--caus)" opacity="var(--caus-o)" filter="url(#${id}b)"/>
<g data-p="light"><ellipse cy="${n1(vh * .36)}" rx="${n1(f.bw * .46)}" ry="${n1(vh * .075)}" fill="var(--caus)" filter="url(#${id}b)"/></g>
<g data-p="shadow"><ellipse cy="${n1(f.bh * .18)}" rx="${n1(f.bw * .56)}" ry="${n1(f.bh * .52)}" fill="var(--bub-sh)" opacity="var(--bub-sh-o)" filter="url(#${id}b)"/></g></g>
<g data-p="bubble"><path d="${bubble(a, b)}" fill="url(#air)" stroke="url(#rim)" stroke-width="${n1(sw)}"/>
<path d="M${n1(-a * .86)},${n1(b * .16)}C${n1(-a * .84)},${n1(b * .62)} ${n1(-a * .5)},${n1(b * .86)} 0,${n1(b * .86)}C${n1(a * .5)},${n1(b * .86)} ${n1(a * .84)},${n1(b * .62)} ${n1(a * .86)},${n1(b * .16)}M${n1(-a * .66)},${n1(-b * .3)}Q${n1(-a * .6)},${n1(-b * .6)} ${n1(-a * .22)},${n1(-b * .64)}" fill="none" stroke="#fff" stroke-width="${n1(sw * 1.1)}" stroke-linecap="round"/></g>
${[['markL', -1], ['markR', 1]].map(([n, d]) => `<path data-p="${n}" d="M0,${n1(vy - f.wall)}Q${n1(d * vh * .1)},${n1(vy + vh / 2)} 0,${n1(vy + vh + f.wall)}" fill="none" stroke="var(--mark)" stroke-width="${n1(2.4 * Math.min(k, 1.4))}"/>`).join('')}
<g data-p="shine"><path d="M${n1(vx + f.r)},${n1(vy + vh * .12 + f.bow * .6)}Q${n1(mid)},${n1(vy + vh * .12 - f.bow * 1.2)} ${n1(vx + vw - f.r)},${n1(vy + vh * .12 + f.bow * .6)}" fill="none" stroke="url(#shine)" stroke-opacity="var(--spec-o)" stroke-width="${n1(vh * .032)}" stroke-linecap="round"/></g>
<path d="${t}" stroke="var(--tick)" stroke-width="1.1"/><path d="M${n1(xAt(f, .5))},${n1(f.foot + 5)}v${n1(16 * s)}" stroke="var(--ink)" stroke-width="2.4"/>
<g class="ax"><text data-p="light-word" x="${n1(vx + 12)}" y="${n1(f.wordsY)}">Light</text><text data-p="hard-word" x="${n1(vx + vw - 12)}" y="${n1(f.wordsY)}" text-anchor="end">Hard</text><text data-p="typ" y="${n1(f.wordsY)}" text-anchor="middle">Typical day</text>
<g data-p="now" class="now"><path d="M0,${n1(f.foot + 1)}l${n1(5.5 * s)},${n1(10 * s)}h${n1(-11 * s)}z"/><text y="${n1(f.wordsY)}" text-anchor="middle">Now</text></g></g>
<path data-p="bracket" fill="none" stroke="var(--ink)" stroke-width="1.4"/><text data-p="range" class="rl" y="${n1(f.gy - 20)}" text-anchor="middle">Today’s range <tspan data-p="nums"></tspan></text>`;
}

/* Puts the moving parts in place. `set` writes an attribute, `wide` measures a word. */
function place(f, o, set, wide) {
  const y0 = f.vy - f.wall, y1 = f.vy + f.vh + f.wall, ym = (y0 + y1) / 2, m = f.vh * .1, b = n1(o.b), end = f.vx + f.vw;
  set('veilL', 'd', `M${n1(f.vx - 2)},${n1(y0)}H${n1(o.lo)}Q${n1(o.lo - m)},${n1(ym)} ${n1(o.lo)},${n1(y1)}H${n1(f.vx - 2)}Z`);
  set('veilR', 'd', `M${n1(end + 2)},${n1(y0)}H${n1(o.hi)}Q${n1(o.hi + m)},${n1(ym)} ${n1(o.hi)},${n1(y1)}H${n1(end + 2)}Z`);
  set('markL', 'transform', `translate(${n1(o.lo)})`);
  set('markR', 'transform', `translate(${n1(o.hi)})`);
  set('bubble', 'transform', `translate(${b},${n1(f.cy)})scale(${(1 + o.s).toFixed(3)},${(1 - o.s * .45).toFixed(3)})`);
  set('shadow', 'transform', `translate(${b},${n1(f.cy)})`);
  set('light', 'transform', `translate(${n1(o.c)},${n1(f.cy)})`);
  set('now', 'transform', `translate(${b})`);
  set('bracket', 'd', `M${n1(o.lo)},${n1(y0)}V${n1(f.gy - 11)}H${n1(o.hi)}V${n1(y0)}`);
  const half = wide('range') / 2, now = wide('now-word') / 2, typ = wide('typ') / 2, mid = xAt(f, .5);
  set('range', 'x', n1(clamp((o.lo + o.hi) / 2, f.vx + 8 + half, end - 8 - half)));
  const gap = now + typ + 14, off = o.b - mid;
  set('typ', 'x', n1(Math.abs(off) >= gap ? mid : off >= 0 ? o.b - gap : o.b + gap));
  set('light-word', 'opacity', o.b - now > f.vx + 12 + wide('light-word') + 12 ? 1 : 0);
  set('hard-word', 'opacity', o.b + now < end - 12 - wide('hard-word') - 12 ? 1 : 0);
}

/* ---------- the live level ---------- */
function start(host) {
  const $ = id => document.getElementById(id), rec = $('rec'), load = $('load');
  const calm = matchMedia('(prefers-reduced-motion: reduce)');
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('role', 'img');
  let f, parts = {}, width = {}, T, o, v = { lo: 0, hi: 0, b: 0 }, raf = 0, last = 0, first = false, said = '';

  const set = (p, name, value) => parts[p].setAttribute(name, value);
  const wide = p => width[p] || 0;

  function build() {
    f = frame(host.clientWidth);
    svg.setAttribute('viewBox', `0 0 ${f.w} ${n1(f.h)}`);
    svg.style.height = n1(f.h) + 'px';
    svg.innerHTML = draw(f, 'h');
    parts = {};
    svg.querySelectorAll('[data-p]').forEach(e => { parts[e.dataset.p] = e; });
    aim();
    measure();
    o = { ...T };
    place(f, o, set, wide);
  }
  function measure() {
    for (const p of ['range', 'typ', 'light-word', 'hard-word']) width[p] = parts[p].getComputedTextLength();
    width['now-word'] = parts.now.querySelector('text').getComputedTextLength();
  }
  function aim() {
    const r = +rec.value, l = +load.value, [low, high] = rangeFor(r), [head, detail] = words(r, l);
    T = targets(f, r, l);
    parts.nums.textContent = `${low}–${high}`;
    svg.setAttribute('aria-label', `The level. ${head}. Load ${l} so far. Today’s range ${low} to ${high}. A typical day is ${TYPICAL}.`);
    if (head !== said) $('verdict').textContent = said = head;
    $('action').textContent = detail;
    $('rec-out').textContent = `${r}, ${zone(r)}`;
    $('load-out').textContent = `load ${l}`;
    $('load-as').textContent = asMinutes(l);
    rec.setAttribute('aria-valuetext', `Recovery ${r}, ${zone(r)}`);
    load.setAttribute('aria-valuetext', `Load ${l}. ${asMinutes(l)}`);
  }

  /* Springs: the bubble overshoots once when a result arrives, and follows closely when you move it. */
  function spring(key, dt, response, damping) {
    const w = 2 * Math.PI / response;
    v[key] += (w * w * (T[key] - o[key]) - 2 * damping * w * v[key]) * dt;
    o[key] += v[key] * dt;
  }
  function tick(now) {
    const dt = Math.min(.034, (now - last) / 1000 || .016), steps = Math.max(1, Math.ceil(dt / .004));
    last = now;
    for (let i = 0; i < steps; i++) {
      const d = dt / steps;
      spring('lo', d, .34, 1); spring('hi', d, .34, 1);
      first ? spring('b', d, .62, .68) : spring('b', d, .26, .82);
      o.c += (o.b - o.c) * (1 - Math.exp(-d / .016));
    }
    o.s = clamp(Math.abs(v.b) / (5200 * f.k), 0, .2);
    const rest = ['lo', 'hi', 'b'].every(k => Math.abs(T[k] - o[k]) < .1 && Math.abs(v[k]) < 4);
    if (rest) { o = { ...T }; v = { lo: 0, hi: 0, b: 0 }; first = false; }
    place(f, o, set, wide);
    raf = rest ? 0 : requestAnimationFrame(tick);
  }
  function go() {
    if (calm.matches) { o = { ...T }; place(f, o, set, wide); return; }
    if (!raf) { last = performance.now(); raf = requestAnimationFrame(tick); }
  }
  function update() { first = false; aim(); width.range = parts.range.getComputedTextLength(); go(); }

  rec.addEventListener('input', update);
  load.addEventListener('input', update);

  /* The bubble itself can be pulled along the tube. */
  const drag = e => {
    const x = (e.clientX - svg.getBoundingClientRect().left), a = xAt(f, 0), z = xAt(f, 1);
    load.value = Math.round(loadAt((x - a) / (z - a)));
    update();
  };
  svg.addEventListener('pointerdown', e => {
    const y = e.clientY - svg.getBoundingClientRect().top;
    if (e.button || y < f.gy || y > f.foot + 20) return;
    svg.setPointerCapture(e.pointerId);
    host.classList.add('held');
    drag(e);
  });
  svg.addEventListener('pointermove', e => {
    if (svg.hasPointerCapture(e.pointerId)) drag(e);
    else if (!calm.matches) parts.shine.setAttribute('transform', `translate(${n1((.5 - e.clientX / innerWidth) * 16)})`);
  });
  for (const n of ['pointerup', 'pointercancel']) svg.addEventListener(n, () => host.classList.remove('held'));

  host.replaceChildren(svg);
  build();
  if (!calm.matches) {
    o.lo = o.hi = xAt(f, .5); o.b = o.c = xAt(f, 0); first = true;
    place(f, o, set, wide);
    setTimeout(go, 140);
  }
  document.fonts.ready.then(() => { measure(); place(f, o, set, wide); });
  let w0 = host.clientWidth;
  new ResizeObserver(() => { if (host.clientWidth !== w0) { w0 = host.clientWidth; cancelAnimationFrame(raf); raf = 0; first = false; build(); } }).observe(host);
}

/* ---------- the rest of the page ---------- */

/* Android comes first in the page. On an iPhone or iPad the two change places. */
function phoneFirst() {
  const ua = navigator.userAgent, root = document.documentElement;
  if (/Android/i.test(ua)) root.classList.add('is-android');
  if (!/iPhone|iPad|iPod/.test(ua) && !(/Macintosh/.test(ua) && navigator.maxTouchPoints > 1)) return;
  root.classList.add('is-ios');
  document.querySelector('.buttons').prepend(document.querySelector('.buttons .ios'));
  addEventListener('DOMContentLoaded', () => document.querySelector('.get').prepend(document.getElementById('iphone')));
}

/* Real screenshots replace the drawings as soon as they are listed, see shots/README.md. */
async function useShots() {
  const list = await fetch('shots/list.json').then(r => r.ok ? r.json() : []).catch(() => []);
  document.querySelectorAll('[data-shot]').forEach(el => {
    const find = theme => list.find(n => n.replace(/\.\w+$/, '') === `${el.dataset.shot}-${theme}`);
    const light = find('light') || find('dark'), dark = find('dark') || light;
    if (!light) return;
    const pic = document.createElement('picture'), src = document.createElement('source'), img = new Image();
    src.media = '(prefers-color-scheme: dark)';
    src.srcset = 'shots/' + dark;
    img.alt = el.querySelector('svg').getAttribute('aria-label');
    img.loading = 'lazy';
    img.src = 'shots/' + light;
    pic.append(src, img);
    el.classList.add('is-shot');
    el.replaceChildren(pic);
  });
}

phoneFirst();
start(document.getElementById('level'));
addEventListener('DOMContentLoaded', useShots);

#!/usr/bin/env node
// A strict stand-in for Google sign-in and the Google Health API v4.
// It answers only what the published discovery document allows, so a request that works
// here has the right data type, filter, operators, page size and body.
//
//   node server.mjs [--port 8787] [--deny respiratory] [--expire 60] [--flaky]
//
// No dependencies, no real data, listens on localhost only.

import { createServer } from 'node:http';
import { createHash, randomUUID } from 'node:crypto';

const args = process.argv.slice(2);
const option = (name, fallback) => {
  const i = args.indexOf(`--${name}`);
  return i < 0 ? fallback : args[i + 1] ?? true;
};
const PORT = Number(option('port', 8787));
const TOKEN_SECONDS = Number(option('expire', 3600));
const DENY = option('deny', '');
const FLAKY = args.includes('--flaky');
const DAY = 86_400_000;

// ---------------------------------------------------------------- made-up person

const noise = (day, salt) => {
  const h = createHash('sha256').update(`${day}:${salt}`).digest();
  return h.readUInt32BE(0) / 0xffffffff;
};
const between = (day, salt, low, high) => low + noise(day, salt) * (high - low);
const localMidnight = (offset) => {
  const d = new Date();
  d.setHours(0, 0, 0, 0);
  d.setDate(d.getDate() - offset);
  return d;
};
const pad = (n) => String(n).padStart(2, '0');
const keyOf = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const civilDate = (d) => ({ year: d.getFullYear(), month: d.getMonth() + 1, day: d.getDate() });
const civil = (d) => ({ date: civilDate(d), time: { hours: d.getHours(), minutes: d.getMinutes(), seconds: d.getSeconds() } });
const civilString = (d) => `${keyOf(d)}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
const offsetOf = (d) => `${-d.getTimezoneOffset() * 60}s`;
const session = (start, end) => ({
  startTime: start.toISOString(), endTime: end.toISOString(),
  startUtcOffset: offsetOf(start), endUtcOffset: offsetOf(end),
  civilStartTime: civil(start), civilEndTime: civil(end),
});
const dataSource = { recordingMethod: 'DERIVED', platform: 'FITBIT', device: { displayName: 'Fitbit Air' } };

const HISTORY = 200;
const now = () => new Date();

function person(offset) {
  const midnight = localMidnight(offset);
  const key = keyOf(midnight);
  const effort = [0, 0.8, 0.3, 0.5, 0.8, 0.1, 0.7][midnight.getDay()];
  const before = [0.7, 0, 0.8, 0.3, 0.5, 0.8, 0.1][midnight.getDay()];
  const hrv = 58 + between(key, 'hrv', -8, 8) - before * 9;
  const rhr = Math.round(54 + between(key, 'rhr', -2, 2) + before * 3);
  let wake = new Date(midnight.getTime() + between(key, 'wake', 6.3, 7.4) * 3_600_000);
  if (offset === 0 && wake > now()) wake = new Date(now().getTime() - 20 * 60_000);
  const bed = new Date(wake.getTime() - between(key, 'bed', 430, 500) * 60_000);
  let workout = null;
  if (effort > 0.2) {
    const start = new Date(midnight.getTime() + 17.5 * 3_600_000);
    const end = new Date(start.getTime() + (35 + effort * 40) * 60_000);
    if (end < now()) workout = { start, end, hr: Math.round(rhr + (187 - rhr) * (0.45 + effort * 0.28)) };
  }
  return { midnight, key, effort, hrv, rhr, wake, bed, workout };
}
const people = () => Array.from({ length: HISTORY }, (_, i) => person(i));

function bpmAt(p, t) {
  const wobble = Math.sin(t / 420_000) * 4 + Math.sin(t / 97_000) * 2.5;
  if (t >= p.bed.getTime() && t < p.wake.getTime()) return p.rhr + 4 + wobble * 0.4;
  if (p.workout && t >= p.workout.start.getTime() && t < p.workout.end.getTime()) return p.workout.hr + wobble;
  return p.rhr + 19 + wobble * 1.6;
}

function stagesOf(p) {
  const stages = [];
  let cursor = p.bed.getTime();
  const plan = [['AWAKE', 8], ['LIGHT', 24], ['DEEP', 36], ['LIGHT', 18], ['REM', 14], ['LIGHT', 26], ['DEEP', 24], ['LIGHT', 20], ['REM', 22], ['AWAKE', 4], ['LIGHT', 34], ['DEEP', 10], ['LIGHT', 24], ['REM', 30], ['LIGHT', 40], ['REM', 36], ['LIGHT', 200]];
  for (const [type, minutes] of plan) {
    const end = Math.min(cursor + minutes * 60_000, p.wake.getTime());
    if (end <= cursor) break;
    const s = new Date(cursor), e = new Date(end);
    stages.push({ type, startTime: s.toISOString(), endTime: e.toISOString(), startUtcOffset: offsetOf(s), endUtcOffset: offsetOf(e) });
    cursor = end;
  }
  return stages;
}

// ------------------------------------------------------------------- data types

const ACTIVITY = 'googlehealth.activity_and_fitness.readonly';
const METRICS = 'googlehealth.health_metrics_and_measurements.readonly';
const SLEEP = 'googlehealth.sleep.readonly';

const daily = (scope, field, body) => ({
  scope, filter: 'date', maxPage: 10_000,
  points: () => people().map((p) => ({ at: p.key, point: { dataSource, [field]: { date: civilDate(p.midnight), ...body(p) } } })),
});

const LISTABLE = {
  'daily-heart-rate-variability': daily(METRICS, 'dailyHeartRateVariability', (p) => ({
    averageHeartRateVariabilityMilliseconds: p.hrv,
    deepSleepRootMeanSquareOfSuccessiveDifferencesMilliseconds: p.hrv * 1.08,
    nonRemHeartRateBeatsPerMinute: String(p.rhr),
  })),
  'daily-resting-heart-rate': daily(METRICS, 'dailyRestingHeartRate', (p) => ({ beatsPerMinute: String(p.rhr) })),
  'daily-respiratory-rate': daily(METRICS, 'dailyRespiratoryRate', (p) => ({ breathsPerMinute: between(p.key, 'rr', 13.8, 14.8) })),
  'daily-oxygen-saturation': daily(METRICS, 'dailyOxygenSaturation', (p) => {
    const averagePercentage = between(p.key, 'o2', 95.6, 97.4);
    return { averagePercentage, lowerBoundPercentage: averagePercentage - 2.1, upperBoundPercentage: Math.min(100, averagePercentage + 1.9) };
  }),
  'daily-sleep-temperature-derivations': daily(METRICS, 'dailySleepTemperatureDerivations', (p) => ({
    nightlyTemperatureCelsius: between(p.key, 'temp', 33.5, 34.1), baselineTemperatureCelsius: 33.8,
  })),
  'daily-vo2-max': daily(ACTIVITY, 'dailyVo2Max', () => ({ vo2Max: 46.2, cardioFitnessLevel: 'GOOD' })),
  sleep: {
    scope: SLEEP, filter: 'interval.civil_end_time', maxPage: 25,
    points: () => people().map((p, i) => ({
      at: civilString(p.wake),
      point: {
        dataPointName: `users/me/dataTypes/sleep/dataPoints/${p.key}`,
        sleep: {
          type: 'STAGES', interval: session(p.bed, p.wake), stages: stagesOf(p),
          metadata: { mainSleep: true, processed: true, stagesStatus: 'SUCCEEDED' },
          summary: {
            minutesAsleep: String(Math.round((p.wake - p.bed) / 60_000) - 12), minutesAwake: '12',
            minutesInSleepPeriod: String(Math.round((p.wake - p.bed) / 60_000)),
          },
        },
      },
    })),
  },
  exercise: {
    scope: ACTIVITY, filter: 'interval.civil_start_time', maxPage: 25,
    points: () => people().filter((p) => p.workout).map((p) => ({
      at: civilString(p.workout.start),
      point: {
        dataPointName: `users/me/dataTypes/exercise/dataPoints/${p.key}`,
        exercise: {
          exerciseType: 'RUNNING', displayName: 'Run', interval: session(p.workout.start, p.workout.end),
          metricsSummary: { averageHeartRateBeatsPerMinute: String(p.workout.hr), caloriesKcal: 410.5, distanceMillimeters: 7_250_000 },
        },
      },
    })),
  },
};

const DAILY_ROLLUP = {
  steps: { scope: ACTIVITY, days: 90, value: (p) => ({ steps: { countSum: String(Math.round(6000 + p.effort * 6000)) } }) },
  distance: { scope: ACTIVITY, days: 90, value: (p) => ({ distance: { millimetersSum: String(Math.round((6000 + p.effort * 6000) * 740)) } }) },
  'active-energy-burned': { scope: ACTIVITY, days: 90, value: (p) => ({ activeEnergyBurned: { kcalSum: 240 + p.effort * 420 } }) },
};

// ------------------------------------------------------------------------ http

const codes = new Map();
const access = new Map();
const refresh = new Map();
let requests = 0;

class Problem extends Error {
  constructor(code, status, message) { super(message); Object.assign(this, { code, status }); }
}
const invalid = (message) => new Problem(400, 'INVALID_ARGUMENT', message);

function authorise(req, scope) {
  const token = access.get((req.headers.authorization ?? '').replace(/^Bearer /, ''));
  if (!token || token.expires < Date.now()) throw new Problem(401, 'UNAUTHENTICATED', 'Request had invalid authentication credentials.');
  if (scope && !token.scopes.includes(scope)) throw new Problem(403, 'PERMISSION_DENIED', 'Request had insufficient authentication scopes.');
}

function parseFilter(type, field, filter) {
  const path = `${type.replaceAll('-', '_')}.${field}`;
  const bounds = {};
  for (const part of filter.split(' AND ')) {
    const m = part.match(/^([a-z0-9_.]+) (>=|<=|<|>|=) "([^"]+)"$/);
    if (!m) throw invalid(`Invalid filter: ${part}`);
    if (m[1] !== path) throw invalid(`Unsupported filter field '${m[1]}' for ${type}`);
    if (m[2] !== '>=' && m[2] !== '<') throw invalid(`Unsupported comparison operator '${m[2]}'`);
    if (!/^\d{4}-\d\d-\d\d(T\d\d:\d\d:\d\d)?$/.test(m[3])) throw invalid(`Invalid civil time '${m[3]}'`);
    bounds[m[2]] = m[3];
  }
  return (at) => (!bounds['>='] || at >= bounds['>=']) && (!bounds['<'] || at < bounds['<']);
}

function checkFamily(name) {
  if (name && !/^users\/me\/dataSourceFamilies\/(all-sources|google-wearables|google-sources|self-sources)$/.test(name)) throw invalid(`Invalid data source family '${name}'`);
}

function page(items, size, token, key) {
  const start = token ? Number(Buffer.from(token, 'base64url').toString()) : 0;
  if (Number.isNaN(start)) throw invalid('Invalid page token');
  const body = { [key]: items.slice(start, start + size) };
  if (start + size < items.length) body.nextPageToken = Buffer.from(String(start + size)).toString('base64url');
  return body;
}

const fromCivil = (c) => {
  if (!c?.date?.year) throw invalid('range must use civil dates');
  return new Date(c.date.year, c.date.month - 1, c.date.day);
};

function health(req, url, body) {
  const path = url.pathname.replace('/v4/', '');
  if (path === 'users/me/profile') {
    authorise(req, 'googlehealth.profile.readonly');
    return { name: 'users/me/profile', age: 31 };
  }
  const m = path.match(/^users\/me\/dataTypes\/([a-z0-9-]+)\/dataPoints(?::(\w+))?$/);
  if (!m) throw new Problem(404, 'NOT_FOUND', 'Method not found.');
  const [, type, method = 'list'] = m;

  if ((method === 'reconcile' || method === 'list') && req.method === 'GET') {
    const spec = LISTABLE[type];
    if (!spec) throw invalid(`Unsupported data type '${type}'`);
    authorise(req, spec.scope);
    if (DENY && type.includes(DENY)) throw new Problem(403, 'PERMISSION_DENIED', 'Request had insufficient authentication scopes.');
    checkFamily(url.searchParams.get('dataSourceFamily'));
    const matches = parseFilter(type, spec.filter, url.searchParams.get('filter') ?? '');
    const size = Math.min(Number(url.searchParams.get('pageSize') ?? 1440), spec.maxPage);
    const points = spec.points().filter((p) => matches(p.at)).map((p) => p.point);
    return page(points, size, url.searchParams.get('pageToken'), 'dataPoints');
  }
  if (method === 'dailyRollUp' && req.method === 'POST') {
    const spec = DAILY_ROLLUP[type];
    if (!spec) throw invalid(`Unsupported roll-up type '${type}'`);
    authorise(req, spec.scope);
    checkFamily(body.dataSourceFamily);
    const start = fromCivil(body.range?.start), end = fromCivil(body.range?.end);
    if ((end - start) / DAY > spec.days + 0.5) throw invalid(`The maximum range is ${spec.days} days.`);
    const points = people().filter((p) => p.midnight >= start && p.midnight < end).map((p) => ({
      civilStartTime: { date: civilDate(p.midnight) }, civilEndTime: { date: civilDate(new Date(p.midnight.getTime() + 1.1 * DAY)) }, ...spec.value(p),
    }));
    return page(points, Math.min(body.pageSize ?? 90, 90), body.pageToken, 'rollupDataPoints');
  }
  if (method === 'rollUp' && req.method === 'POST') {
    if (type !== 'heart-rate') throw invalid(`Unsupported roll-up type '${type}'`);
    authorise(req, METRICS);
    checkFamily(body.dataSourceFamily);
    if (body.windowSize !== '60s') throw invalid('The mock only knows 60s windows.');
    const start = Date.parse(body.range?.startTime), end = Math.min(Date.parse(body.range?.endTime), Date.now());
    if (!(end >= start)) throw invalid('Invalid range');
    if (end - start > 14 * DAY) throw invalid('The maximum range for heart-rate is 14 days.');
    const byKey = new Map(people().map((p) => [p.key, p]));
    const points = [];
    for (let t = Math.ceil(start / 60_000) * 60_000; t < end; t += 60_000) {
      const p = byKey.get(keyOf(new Date(t)));
      if (!p) continue;
      const bpm = bpmAt(p, t);
      points.push({
        startTime: new Date(t).toISOString(), endTime: new Date(t + 60_000).toISOString(),
        heartRate: { beatsPerMinuteAvg: bpm, beatsPerMinuteMin: bpm - 3, beatsPerMinuteMax: bpm + 3 },
      });
    }
    return page(points, Math.min(body.pageSize ?? 1440, 10_000), body.pageToken, 'rollupDataPoints');
  }
  throw new Problem(404, 'NOT_FOUND', 'Method not found.');
}

function issue(scopes, refreshToken) {
  const token = `mock-access-${randomUUID()}`;
  access.set(token, { scopes, expires: Date.now() + TOKEN_SECONDS * 1000 });
  const reply = { access_token: token, expires_in: TOKEN_SECONDS, token_type: 'Bearer', scope: scopes.map((s) => `https://www.googleapis.com/auth/${s}`).join(' ') };
  return refreshToken ? { ...reply, refresh_token: refreshToken } : reply;
}

function tokenEndpoint(form) {
  if (form.get('grant_type') === 'refresh_token') {
    const grant = refresh.get(form.get('refresh_token'));
    if (!grant) throw { oauth: 'invalid_grant' };
    return issue(grant.scopes);
  }
  const grant = codes.get(form.get('code'));
  codes.delete(form.get('code'));
  if (!grant || grant.redirect !== form.get('redirect_uri') || grant.client !== form.get('client_id')) throw { oauth: 'invalid_grant' };
  if (createHash('sha256').update(form.get('code_verifier') ?? '').digest('base64url') !== grant.challenge) throw { oauth: 'invalid_grant' };
  const token = `mock-refresh-${randomUUID()}`;
  refresh.set(token, { scopes: grant.scopes });
  return issue(grant.scopes, token);
}

function consentPage(url) {
  const q = url.searchParams;
  for (const name of ['client_id', 'redirect_uri', 'scope', 'code_challenge', 'state']) if (!q.get(name)) throw invalid(`Missing ${name}`);
  if (q.get('code_challenge_method') !== 'S256' || q.get('response_type') !== 'code') throw invalid('PKCE with S256 required');
  const code = randomUUID();
  const scopes = q.get('scope').split(' ').map((s) => s.replace('https://www.googleapis.com/auth/', ''));
  codes.set(code, { client: q.get('client_id'), redirect: q.get('redirect_uri'), challenge: q.get('code_challenge'), scopes });
  const back = (params) => `${q.get('redirect_uri')}?${new URLSearchParams({ state: q.get('state'), ...params })}`.replaceAll('&', '&amp;').replaceAll('"', '%22');
  return `<!doctype html><meta name="viewport" content="width=device-width"><title>Mock sign-in</title>
<style>body{font:17px system-ui;margin:48px 24px;color:#222}a{display:block;padding:16px;margin:12px 0;border-radius:12px;text-align:center;text-decoration:none;background:#eee;color:#222}a.go{background:#222;color:#fff}</style>
<h1>Mock sign-in</h1><p>This is the local test server, not Google. It shares a made-up person's data.</p>
<a class="go" href="${back({ code })}">Allow</a><a href="${back({ error: 'access_denied' })}">Cancel</a>`;
}

const server = createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  const text = Buffer.concat(chunks).toString();
  const send = (code, body, type = 'application/json') => {
    console.log(code, req.method, url.pathname, url.searchParams.get('filter') ?? '');
    res.writeHead(code, { 'content-type': type });
    res.end(type === 'application/json' ? JSON.stringify(body) : body);
  };
  try {
    if (url.pathname === '/o/oauth2/v2/auth') return send(200, consentPage(url), 'text/html');
    if (url.pathname === '/token') return send(200, tokenEndpoint(new URLSearchParams(text)));
    if (url.pathname === '/revoke') { refresh.delete(new URLSearchParams(text).get('token')); return send(200, {}); }
    if (FLAKY && ++requests % 5 === 0) throw new Problem(503, 'UNAVAILABLE', 'Try again.');
    return send(200, health(req, url, text ? JSON.parse(text) : {}));
  } catch (e) {
    if (e.oauth) return send(400, { error: e.oauth, error_description: 'Token has been expired or revoked.' });
    if (e instanceof Problem) return send(e.code, { error: { code: e.code, status: e.status, message: e.message } });
    console.error(e);
    return send(500, { error: { code: 500, status: 'INTERNAL', message: String(e) } });
  }
});
server.listen(PORT, '127.0.0.1', () => console.log(`Mock Google Health on http://127.0.0.1:${PORT}`));

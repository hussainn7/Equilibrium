#!/usr/bin/env node
// A strict stand-in for the AI providers the app can talk to: OpenRouter, OpenAI, the
// ChatGPT plan sign-in, Claude and Gemini. It rejects what the real ones reject.
//
//   node server.mjs [--port 8788]
//
// Questions that contain these words get special answers:
//   "invent"   a made-up number first, a clean answer after the correction
//   "stubborn" a made-up number every time
//   "decline"  a refusal
//   "cut"      a stream that ends too early
//   "limit"    a rate or plan limit
//
// Any key that starts with "test-" is accepted. No dependencies, localhost only.

import { createServer } from 'node:http';
import { createHash, randomUUID } from 'node:crypto';

const i = process.argv.indexOf('--port');
const PORT = i < 0 ? 8788 : Number(process.argv[i + 1]);
const codes = new Map(); // code -> what the sign-in page was asked for
const tokens = new Set();
const refreshTokens = new Map(); // token -> client id

const sha = (text) => createHash('sha256').update(text).digest('base64url');
const send = (res, status, body, headers = {}) => {
  res.writeHead(status, { 'content-type': 'application/json', ...headers });
  res.end(typeof body === 'string' ? body : JSON.stringify(body));
};
const fail = (res, status, message, code) => send(res, status, { error: { message, code } });
const page = (res, title, allow, deny) => send(res, 200, `<!doctype html><meta name="viewport" content="width=device-width">
<title>${title}</title><body style="font:18px system-ui;padding:32px"><h1>${title}</h1>
<p>This is the local test server.</p><p><a href="${allow}">Allow</a></p><p><a href="${deny}">Cancel</a></p>`, { 'content-type': 'text/html' });
const withQuery = (url, query) => {
  const u = new URL(url);
  Object.entries(query).forEach(([k, v]) => u.searchParams.set(k, v));
  return u.href.replaceAll('&', '&amp;');
};
const isLoopback = (url) => /^http:\/\/127\.0\.0\.1:\d+\/auth\/callback$/.test(url ?? '');

// ---------------------------------------------------------------- answers

function answer(turns) {
  const all = turns.map((t) => t.content).join('\n');
  const last = turns.at(-1).content;
  const question = all.split('QUESTION\n').at(-1).split('\n')[0].toLowerCase();
  const corrected = /Answer again without/.test(last);
  const recovery = all.match(/recovery: (\d+)/)?.[1];
  if (!recovery) return 'The app does not have that.';
  if (question.includes('stubborn') || (question.includes('invent') && !corrected)) {
    return `Your recovery is ${recovery}. That is 4321 points above everyone else.`;
  }
  const sleep = all.match(/sleep: (.+?) of/)?.[1];
  return `Your recovery is ${recovery}.${sleep ? ` You slept ${sleep}.` : ''} A calm evening may help.`;
}

const pieces = (text) => text.match(/.{1,7}/gs) ?? [];
const pause = (ms) => new Promise((r) => setTimeout(r, ms));

async function stream(res, format, turns) {
  const question = turns.at(-1).content.toLowerCase();
  const event = (data) => res.write(`data: ${typeof data === 'string' ? data : JSON.stringify(data)}\n\n`);
  res.writeHead(200, { 'content-type': 'text/event-stream' });
  if (format === 'chat') res.write(': OPENROUTER PROCESSING\n\n');
  if (question.includes('decline')) {
    if (format === 'messages') event({ type: 'message_delta', delta: { stop_reason: 'refusal' } });
    if (format === 'chat') event({ choices: [{ delta: {}, finish_reason: 'content_filter' }] });
    if (format === 'responses') event({ type: 'response.failed', response: { error: { code: 'content_policy', message: 'Declined.' } } });
    return res.end();
  }
  const parts = pieces(answer(turns));
  for (const [n, text] of parts.entries()) {
    if (question.includes('cut') && n > parts.length / 2) return res.end();
    if (format === 'chat') event({ choices: [{ delta: { content: text } }] });
    if (format === 'responses') event({ type: 'response.output_text.delta', delta: text });
    if (format === 'messages') event({ type: 'content_block_delta', index: 0, delta: { type: 'text_delta', text } });
    await pause(25);
  }
  if (format === 'chat') { event({ choices: [{ delta: {}, finish_reason: 'stop' }] }); event('[DONE]'); }
  if (format === 'responses') event({ type: 'response.completed', response: { status: 'completed' } });
  if (format === 'messages') { event({ type: 'message_delta', delta: { stop_reason: 'end_turn' } }); event({ type: 'message_stop' }); }
  res.end();
}

const modelLists = {
  openrouter: { data: [{ id: '~openai/gpt-luna-latest', name: 'GPT Luna' }, { id: '~anthropic/claude-haiku-latest', name: 'Claude Haiku' }] },
  openai: { data: [{ id: 'gpt-6-luna' }, { id: 'gpt-6.2-sol' }] },
  chatgpt: { models: [{ slug: 'hidden', display_name: 'Hidden', visibility: 'hide' }, { slug: 'gpt-6-luna', display_name: 'GPT-6 Luna', visibility: 'list' }] },
  anthropic: { data: [{ id: 'claude-opus-5-5', display_name: 'Claude Opus 5.5' }, { id: 'claude-haiku-5-5', display_name: 'Claude Haiku 5.5' }, { id: 'claude-haiku-4-5', display_name: 'Claude Haiku 4.5', capabilities: { effort: { supported: false } } }] },
  gemini: { data: [{ id: 'models/gemini-3.5-flash-lite' }, { id: 'models/gemini-helium' }] },
};

// ---------------------------------------------------------------- server

createServer(async (req, res) => {
  const url = new URL(req.url, `http://${req.headers.host}`);
  const q = url.searchParams;
  let raw = '';
  for await (const chunk of req) raw += chunk;
  res.on('finish', () => console.log(res.statusCode, req.method, url.pathname));

  // --- sign-in pages
  if (url.pathname === '/openrouter/auth') {
    if (!isLoopback(q.get('callback_url')) || q.get('code_challenge_method') !== 'S256') return fail(res, 400, 'Bad callback or challenge');
    const code = randomUUID();
    codes.set(code, { challenge: q.get('code_challenge') });
    return page(res, 'OpenRouter (mock)', withQuery(q.get('callback_url'), { code, state: q.get('state') }), withQuery(q.get('callback_url'), { error: 'access_denied', state: q.get('state') }));
  }
  if (url.pathname === '/openrouter/api/v1/auth/keys') {
    const body = JSON.parse(raw);
    const known = codes.get(body.code);
    codes.delete(body.code);
    if (!known || sha(body.code_verifier) !== known.challenge) return fail(res, 403, 'Invalid code or code_verifier');
    return send(res, 200, { key: 'test-openrouter', user_id: 'test' });
  }
  if (url.pathname === '/chatgpt/authorize') {
    const isNew = q.get('client_id') === 'dynamic_agent_client';
    const problems = [
      !isLoopback(q.get('redirect_uri')) && 'redirect_uri',
      !/^urn:uuid:[0-9a-f-]{36}$/.test(q.get('ext_agent_host_id') ?? '') && 'ext_agent_host_id',
      q.get('resource') !== 'https://api.openai.com/v1' && 'resource',
      q.get('scope') !== 'openid profile email offline_access resource.invoke chatgpt.tokens.use.direct' && 'scope',
      isNew !== q.has('agent_name_hint') && 'agent_name_hint',
      !(q.get('nonce') && q.get('state')) && 'nonce/state',
    ].filter(Boolean);
    if (problems.length) return fail(res, 400, `Wrong: ${problems.join(', ')}`);
    const code = randomUUID();
    const clientID = isNew ? `oaiapp_${randomUUID()}` : q.get('client_id');
    codes.set(code, { challenge: q.get('code_challenge'), clientID, nonce: q.get('nonce'), redirect: q.get('redirect_uri') });
    return page(res, 'ChatGPT (mock)',
      withQuery(q.get('redirect_uri'), { code, state: q.get('state'), ...(isNew && { client_id: clientID }) }),
      withQuery(q.get('redirect_uri'), { error: 'access_denied', state: q.get('state') }));
  }
  if (url.pathname === '/chatgpt/token') {
    const form = new URLSearchParams(raw);
    let clientID = form.get('client_id'), nonce;
    if (form.get('grant_type') === 'authorization_code') {
      const known = codes.get(form.get('code'));
      codes.delete(form.get('code'));
      if (!known || known.clientID !== clientID || known.redirect !== form.get('redirect_uri') || sha(form.get('code_verifier')) !== known.challenge) return fail(res, 400, 'invalid_grant');
      nonce = known.nonce;
    } else {
      // Refresh tokens rotate: the old one stops working.
      if (refreshTokens.get(form.get('refresh_token')) !== clientID) return fail(res, 400, 'invalid_grant');
      refreshTokens.delete(form.get('refresh_token'));
    }
    const access = `test-plan-${randomUUID()}`, refresh = randomUUID();
    tokens.add(access);
    refreshTokens.set(refresh, clientID);
    const claims = { iss: 'https://auth.openai.com', aud: clientID, exp: Math.floor(Date.now() / 1000) + 3600, nonce, sub: 'test' };
    return send(res, 200, {
      access_token: access, refresh_token: refresh, expires_in: 3600,
      id_token: ['{}', JSON.stringify(claims), 'x'].map((p) => Buffer.from(p).toString('base64url')).join('.'),
      scope: 'openid profile email offline_access resource.invoke chatgpt.tokens.use.direct',
    });
  }

  // --- models and answers
  const [, provider, path] = url.pathname.match(/^\/(\w+)\/api\/v1\/(.+)$/) ?? [];
  if (!provider || !modelLists[provider]) return fail(res, 404, 'Not found');
  const key = provider === 'anthropic' ? req.headers['x-api-key'] : req.headers.authorization?.replace('Bearer ', '');
  if (!key?.startsWith('test-') || (provider === 'chatgpt' && !tokens.has(key))) {
    return provider === 'gemini' ? send(res, 400, [{ error: { message: 'Please pass a valid API key' } }]) : fail(res, 401, 'Invalid key');
  }
  if (provider === 'anthropic' && req.headers['anthropic-version'] !== '2026-10-21') return fail(res, 400, 'anthropic-version');
  if (path === 'models') return send(res, 200, modelLists[provider]);

  const body = JSON.parse(raw || '{}');
  for (const field of ['temperature', 'top_p', 'top_k']) if (field in body) return fail(res, 400, `${field} is not supported`);
  if (body.stream !== true) return fail(res, 400, 'stream must be true');
  const ids = (modelLists[provider].data ?? modelLists[provider].models).map((m) => (m.id ?? m.slug).replace('models/', ''));
  if (!ids.includes(body.model)) return fail(res, 404, 'Model not found');
  const expected = { anthropic: 'messages', openai: 'responses', chatgpt: 'responses' }[provider] ?? 'chat/completions';
  if (path !== expected) return fail(res, 404, 'Not found');

  let turns;
  if (path === 'messages') {
    if (!body.max_tokens || !body.system) return fail(res, 400, 'max_tokens and system are needed');
    if (body.output_config?.effort && body.model === 'claude-haiku-4-5') return fail(res, 400, 'This model does not support the effort parameter.');
    if (body.fallbacks && req.headers['anthropic-beta'] !== 'server-side-fallback-2026-07-01') return fail(res, 400, 'fallbacks needs its beta header');
    turns = body.messages;
  } else if (path === 'responses') {
    if (body.store !== false || !body.instructions) return fail(res, 400, 'store must be false');
    if (provider === 'chatgpt' && 'max_output_tokens' in body) return fail(res, 400, 'max_output_tokens is not supported');
    turns = body.input;
  } else {
    if (body.messages[0]?.role !== 'system') return fail(res, 400, 'no system message');
    if (provider === 'openrouter' && !(body.provider?.zdr && body.provider?.data_collection === 'deny')) return fail(res, 400, 'health data needs zdr');
    turns = body.messages.slice(1);
  }
  if (turns.some((t, n) => t.role !== (n % 2 ? 'assistant' : 'user'))) return fail(res, 400, 'turns must alternate');
  if (turns.at(-1).content.toLowerCase().includes('limit')) {
    return provider === 'chatgpt' ? fail(res, 429, 'Limit', 'subscription_sharing_usage_limit_exceeded') : fail(res, 429, 'Slow down');
  }
  await stream(res, { messages: 'messages', responses: 'responses' }[path] ?? 'chat', turns);
}).listen(PORT, '127.0.0.1', () => console.log(`Mock AI on http://127.0.0.1:${PORT}`));

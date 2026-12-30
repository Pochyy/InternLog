import { test } from 'node:test';
import assert from 'node:assert/strict';
import { apiRequest, downloadFile } from '../src/api.js';

function setup(code, token = 'original') {
  let current = token;
  const redirects = [];
  globalThis.localStorage = { getItem: () => current, removeItem: () => { current = null; } };
  globalThis.window = { location: { pathname: '/dashboard', assign: url => redirects.push(url) } };
  globalThis.fetch = async () => new Response(JSON.stringify({ message: 'error' }), { status: code });
  return { token: () => current, replace: t => { current = t; }, redirects };
}
test('protected 401 removes only rejected token and redirects once', async () => {
  const state = setup(401);
  await assert.rejects(apiRequest('/logs'));
  assert.equal(state.token(), null);
  assert.deepEqual(state.redirects, ['/login']);
});
test('public authentication error and ordinary validation preserve session', async () => {
  let state = setup(401);
  await assert.rejects(apiRequest('/auth/login'));
  assert.equal(state.token(), 'original');
  state = setup(400);
  await assert.rejects(apiRequest('/auth/change-password'));
  assert.equal(state.token(), 'original');
});
test('late 401 cannot clear a replacement session', async () => {
  const state = setup(401);
  globalThis.fetch = async () => { state.replace('new'); return new Response('{}', { status: 401 }); };
  await assert.rejects(apiRequest('/logs'));
  assert.equal(state.token(), 'new');
});
test('PDF 401 clears the invalid session', async () => {
  const state = setup(401);
  await assert.rejects(downloadFile('/reports/weekly/id/pdf', 'report.pdf'));
  assert.equal(state.token(), null);
});
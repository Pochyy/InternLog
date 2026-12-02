const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');

process.env.DB_PATH = path.join(os.tmpdir(), `internlog-test-${Date.now()}.db`);
process.env.SEED_DEMO = 'false';
process.env.JWT_SECRET = 'test-secret';
process.env.GEMINI_API_KEY = '';
process.env.APP_TIMEZONE = 'Asia/Manila';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const request = require('supertest');
const { app } = require('../src/server');
const { initDB } = require('../src/config/db');

before(async () => {
  await initDB();
});

after(() => {
  if (fs.existsSync(process.env.DB_PATH)) {
    fs.unlinkSync(process.env.DB_PATH);
  }
});

test('health endpoint reports an operational API', async () => {
  const res = await request(app).get('/api/health');
  assert.equal(res.status, 200);
  assert.equal(res.body.success, true);
  assert.equal(res.body.status, 'operational');
});

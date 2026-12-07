const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const http = require('node:http');
const jwt = require('jsonwebtoken');

process.env.DB_PATH = path.join(os.tmpdir(), `internlog-google-${Date.now()}.db`);
process.env.SEED_DEMO = 'false';
process.env.JWT_SECRET = 'test-secret';
process.env.APP_TIMEZONE = 'Asia/Manila';
process.env.GOOGLE_CLIENT_ID = 'web-client-id';
process.env.GOOGLE_CLIENT_SECRET = 'web-client-secret';
process.env.GOOGLE_REDIRECT_URI = 'http://localhost:5173/auth/google/callback';
process.env.GOOGLE_ANDROID_CLIENT_ID = 'android-client-id';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const request = require('supertest');
const { app } = require('../src/server');
const { initDB, queryOne } = require('../src/config/db');

const REDIRECT_URI = 'http://localhost:5173/auth/google/callback';
const nowSeconds = () => Math.floor(Date.now() / 1000);

let googleServer = null;
let oauthState = '';

function tokenPayload(overrides) {
  return {
    email_verified: true,
    exp: nowSeconds() + 3600,
    ...overrides
  };
}

const TOKEN_INFO = {
  'valid-web-token': tokenPayload({
    aud: 'web-client-id',
    sub: 'google-sub-1',
    email: 'google.student@test.edu.ph',
    name: 'Google Student',
    picture: 'https://example.com/avatar.png'
  }),
  'valid-android-token': tokenPayload({
    aud: 'android-client-id',
    sub: 'google-sub-2',
    email: 'android.student@test.edu.ph',
    name: 'Android Student',
    picture: 'https://example.com/android.png'
  }),
  'valid-android-web-aud-token': tokenPayload({
    aud: 'web-client-id',
    sub: 'google-sub-3',
    email: 'android.web@test.edu.ph',
    name: 'Android Web Audience',
    picture: 'https://example.com/android-web.png'
  }),
  'wrong-aud-token': tokenPayload({
    aud: 'other-client',
    sub: 'google-sub-x',
    email: 'wrong.aud@test.edu.ph',
    name: 'Wrong Audience'
  }),
  'unverified-token': tokenPayload({
    aud: 'web-client-id',
    sub: 'google-sub-y',
    email: 'unverified@test.edu.ph',
    name: 'Unverified',
    email_verified: false
  })
};

before(async () => {
  googleServer = http.createServer((req, res) => {
    const url = new URL(req.url, 'http://127.0.0.1');

    if (req.method === 'POST' && url.pathname === '/token') {
      let raw = '';
      req.on('data', (chunk) => {
        raw += chunk;
      });
      req.on('end', () => {
        const params = new URLSearchParams(raw);
        if (params.get('code') === 'good-code') {
          res.writeHead(200, { 'Content-Type': 'application/json' });
          res.end(JSON.stringify({ id_token: 'valid-web-token' }));
          return;
        }
        res.writeHead(400, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ error: 'invalid_grant' }));
      });
      return;
    }

    if (req.method === 'GET' && url.pathname === '/tokeninfo') {
      const idToken = url.searchParams.get('id_token') || '';
      const payload = TOKEN_INFO[idToken];

      if (!payload) {
        res.writeHead(400, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ error: 'invalid_token' }));
        return;
      }

      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify(payload));
      return;
    }

    res.writeHead(404, { 'Content-Type': 'application/json' });
    res.end('{}');
  });

  await new Promise((resolve) => {
    googleServer.listen(0, '127.0.0.1', () => {
      const port = googleServer.address().port;
      process.env.GOOGLE_OAUTH_TOKEN_URL = `http://127.0.0.1:${port}/token`;
      process.env.GOOGLE_OAUTH_TOKENINFO_URL = `http://127.0.0.1:${port}/tokeninfo`;
      resolve();
    });
  });

  await initDB();
});

after(async () => {
  if (googleServer) {
    await new Promise((resolve) => googleServer.close(resolve));
  }
  if (fs.existsSync(process.env.DB_PATH)) {
    fs.unlinkSync(process.env.DB_PATH);
  }
});

test('Google auth URL exposes state and never the client secret', async () => {
  const res = await request(app).get('/api/auth/google/url');

  assert.equal(res.status, 200);
  assert.equal(res.body.success, true);
  const { url, state, redirect_uri: redirectUri } = res.body.data;
  assert.ok(state);
  assert.equal(redirectUri, REDIRECT_URI);
  assert.ok(url.startsWith('https://accounts.google.com/o/oauth2/v2/auth?'));
  assert.ok(url.includes('client_id=web-client-id'));
  assert.ok(url.includes(encodeURIComponent(REDIRECT_URI)));
  assert.ok(url.includes(`state=${state}`));
  assert.equal(JSON.stringify(res.body).includes('web-client-secret'), false);

  oauthState = state;
});

test('valid web authorization code creates and resumes one student account', async () => {
  const first = await request(app)
    .post('/api/auth/google')
    .send({ code: 'good-code', state: oauthState });

  assert.equal(first.status, 200);
  assert.ok(first.body.data.token);
  assert.equal(first.body.data.user.email, 'google.student@test.edu.ph');
  assert.equal(first.body.data.user.full_name, 'Google Student');
  assert.equal(first.body.data.user.password_hash, undefined);
  assert.equal(first.body.data.user.google_id, undefined);

  const userId = first.body.data.user.user_id;
  const dbUser = queryOne('SELECT google_id FROM users WHERE user_id = ?', [userId]);
  assert.equal(dbUser.google_id, 'google-sub-1');

  const me = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${first.body.data.token}`);
  assert.equal(me.status, 200);
  assert.equal(me.body.data.user.email, 'google.student@test.edu.ph');

  const second = await request(app)
    .post('/api/auth/google')
    .send({ code: 'good-code', state: oauthState });
  assert.equal(second.status, 200);
  assert.equal(second.body.data.user.user_id, userId);

  const count = queryOne('SELECT COUNT(*) AS count FROM users');
  assert.equal(Number(count.count), 1);
});

test('invalid Google authorization code is rejected', async () => {
  const res = await request(app)
    .post('/api/auth/google')
    .send({ code: 'bad-code', state: oauthState });

  assert.equal(res.status, 401);
});

test('invalid and expired OAuth state are rejected', async () => {
  const invalid = await request(app)
    .post('/api/auth/google')
    .send({ code: 'good-code', state: 'not-a-jwt' });
  assert.equal(invalid.status, 400);

  const expiredState = jwt.sign({ purpose: 'google_oauth' }, 'test-secret', {
    expiresIn: -10
  });
  const expired = await request(app)
    .post('/api/auth/google')
    .send({ code: 'good-code', state: expiredState });
  assert.equal(expired.status, 400);
});

test('wrong audience and unverified Google emails are rejected', async () => {
  const wrongAudience = await request(app)
    .post('/api/auth/google')
    .send({ id_token: 'wrong-aud-token' });
  assert.equal(wrongAudience.status, 401);

  const unverified = await request(app)
    .post('/api/auth/google')
    .send({ id_token: 'unverified-token' });
  assert.equal(unverified.status, 401);
});

test('missing Google configuration returns controlled 503 responses', async () => {
  const savedClientId = process.env.GOOGLE_CLIENT_ID;
  process.env.GOOGLE_CLIENT_ID = '';
  try {
    const res = await request(app).get('/api/auth/google/url');
    assert.equal(res.status, 503);
    assert.match(res.body.message, /not configured/);
  } finally {
    process.env.GOOGLE_CLIENT_ID = savedClientId;
  }

  const savedAndroidId = process.env.GOOGLE_ANDROID_CLIENT_ID;
  process.env.GOOGLE_ANDROID_CLIENT_ID = '';
  try {
    const res = await request(app)
      .post('/api/auth/google')
      .send({ id_token: 'valid-android-token' });
    assert.equal(res.status, 503);
    assert.match(res.body.message, /Android Google sign-in is not configured/);
  } finally {
    process.env.GOOGLE_ANDROID_CLIENT_ID = savedAndroidId;
  }
});

test('Android ID tokens accept both Android and web audiences', async () => {
  const android = await request(app)
    .post('/api/auth/google')
    .send({ id_token: 'valid-android-token' });
  assert.equal(android.status, 200);
  assert.equal(android.body.data.user.email, 'android.student@test.edu.ph');

  const androidWebAudience = await request(app)
    .post('/api/auth/google')
    .send({ id_token: 'valid-android-web-aud-token' });
  assert.equal(androidWebAudience.status, 200);
  assert.equal(androidWebAudience.body.data.user.email, 'android.web@test.edu.ph');

  for (const email of ['android.student@test.edu.ph', 'android.web@test.edu.ph']) {
    const passwordAttempt = await request(app)
      .post('/api/auth/login')
      .send({ email, password: 'any-password' });
    assert.equal(passwordAttempt.status, 401);
  }
});

test('email and password login still works after Google accounts exist', async () => {
  const register = await request(app).post('/api/auth/register').send({
    full_name: 'Local Student',
    email: 'local.student@test.edu.ph',
    password: 'Password123!',
    confirm_password: 'Password123!'
  });
  assert.equal(register.status, 201);

  const login = await request(app)
    .post('/api/auth/login')
    .send({ email: 'local.student@test.edu.ph', password: 'Password123!' });
  assert.equal(login.status, 200);
  assert.ok(login.body.data.token);
});

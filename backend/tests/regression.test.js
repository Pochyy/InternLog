const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const crypto = require('node:crypto');

process.env.DB_PATH = path.join(os.tmpdir(), `internlog-regression-${Date.now()}.db`);
process.env.SEED_DEMO = 'false';
process.env.JWT_SECRET = 'regression-secret';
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

async function registerStudent(email = `regression-${crypto.randomUUID()}@test.edu.ph`) {
  const res = await request(app).post('/api/auth/register').send({
    full_name: 'Regression Student',
    email,
    password: 'Password123!',
    confirm_password: 'Password123!'
  });
  assert.equal(res.status, 201);
  return {
    token: res.body.data.token,
    user: res.body.data.user,
    email
  };
}

async function login(email, password) {
  return request(app).post('/api/auth/login').send({ email, password });
}

test('registration, login, and current-user retrieval work', async () => {
  const account = await registerStudent();
  const loginRes = await login(account.email, 'Password123!');
  assert.equal(loginRes.status, 200);
  assert.ok(loginRes.body.data.token);

  const me = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${loginRes.body.data.token}`);
  assert.equal(me.status, 200);
  assert.equal(me.body.data.user.email, account.email);
});

test('logout revokes the active token', async () => {
  const account = await registerStudent();
  const logoutRes = await request(app)
    .post('/api/auth/logout')
    .set('Authorization', `Bearer ${account.token}`);
  assert.equal(logoutRes.status, 200);

  const me = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${account.token}`);
  assert.equal(me.status, 401);
});

test('profile retrieval and update work, and cross-user access is forbidden', async () => {
  const owner = await registerStudent();
  const other = await registerStudent();

  const current = await request(app)
    .get('/api/users/profile')
    .set('Authorization', `Bearer ${owner.token}`);
  assert.equal(current.status, 200);

  const update = await request(app)
    .put('/api/users/profile')
    .set('Authorization', `Bearer ${owner.token}`)
    .send({
      full_name: 'Regression Student Updated',
      email: owner.email,
      student_id_number: 'REG-2026-001',
      contact_number: '+63 917 000 0000',
      academic_program: 'BS in Information Technology',
      profile_picture_url: ''
    });
  assert.equal(update.status, 200);
  assert.equal(update.body.data.user.full_name, 'Regression Student Updated');

  const crossUser = await request(app)
    .get(`/api/users/${other.user.user_id}`)
    .set('Authorization', `Bearer ${owner.token}`);
  assert.equal(crossUser.status, 403);
});

test('change password verifies the current password and rotates the token', async () => {
  const account = await registerStudent();

  const wrong = await request(app)
    .put('/api/auth/change-password')
    .set('Authorization', `Bearer ${account.token}`)
    .send({
      current_password: 'WrongPassword!',
      new_password: 'NewPassword123!',
      confirm_password: 'NewPassword123!'
    });
  assert.equal(wrong.status, 401);

  const changed = await request(app)
    .put('/api/auth/change-password')
    .set('Authorization', `Bearer ${account.token}`)
    .send({
      current_password: 'Password123!',
      new_password: 'NewPassword123!',
      confirm_password: 'NewPassword123!'
    });
  assert.equal(changed.status, 200);
  assert.ok(changed.body.data.token);

  const oldToken = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${account.token}`);
  assert.equal(oldToken.status, 401);

  const newToken = await request(app)
    .get('/api/auth/me')
    .set('Authorization', `Bearer ${changed.body.data.token}`);
  assert.equal(newToken.status, 200);

  const newLogin = await login(account.email, 'NewPassword123!');
  assert.equal(newLogin.status, 200);
});

test('forgot and reset password consume a single-use token', async () => {
  const account = await registerStudent();

  const forgot = await request(app).post('/api/auth/forgot-password').send({
    email: account.email
  });
  assert.equal(forgot.status, 200);
  const resetToken = forgot.body.data.dev_reset.reset_token;
  assert.ok(resetToken);

  const verify = await request(app).get(
    `/api/auth/verify-reset-token?token=${encodeURIComponent(resetToken)}`
  );
  assert.equal(verify.status, 200);

  const reset = await request(app).post('/api/auth/reset-password').send({
    token: resetToken,
    new_password: 'ResetPassword123!',
    confirm_password: 'ResetPassword123!'
  });
  assert.equal(reset.status, 200);

  const reused = await request(app).post('/api/auth/reset-password').send({
    token: resetToken,
    new_password: 'AnotherPassword123!',
    confirm_password: 'AnotherPassword123!'
  });
  assert.equal(reused.status, 400);

  const newLogin = await login(account.email, 'ResetPassword123!');
  assert.equal(newLogin.status, 200);
});

test('OJT profile validation and retrieval still work', async () => {
  const account = await registerStudent();

  const empty = await request(app)
    .get('/api/profile')
    .set('Authorization', `Bearer ${account.token}`);
  assert.equal(empty.status, 200);
  assert.equal(empty.body.data.ojt_profile, null);

  const valid = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${account.token}`)
    .send({
      company_name: 'Regression Host Company',
      required_hours: 486,
      start_date: '2026-11-03',
      working_days: 'Monday,Tuesday,Wednesday,Thursday,Friday'
    });
  assert.equal(valid.status, 200);

  const invalidHours = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${account.token}`)
    .send({
      company_name: 'Regression Host Company',
      required_hours: 5000,
      start_date: '2026-11-03',
      working_days: 'Monday,Tuesday'
    });
  assert.equal(invalidHours.status, 400);

  const invalidDate = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${account.token}`)
    .send({
      company_name: 'Regression Host Company',
      required_hours: 486,
      start_date: '2026-02-30',
      working_days: 'Monday,Tuesday'
    });
  assert.equal(invalidDate.status, 400);

  const invalidDays = await request(app)
    .put('/api/profile')
    .set('Authorization', `Bearer ${account.token}`)
    .send({
      company_name: 'Regression Host Company',
      required_hours: 486,
      start_date: '2026-11-03',
      working_days: 'Funday,Friday'
    });
  assert.equal(invalidDays.status, 400);
});

test('invalid credentials are rejected', async () => {
  const account = await registerStudent();
  const res = await login(account.email, 'WrongPassword!');
  assert.equal(res.status, 401);
});

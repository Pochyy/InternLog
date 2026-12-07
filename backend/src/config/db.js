const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const bcrypt = require('bcryptjs');
const initSqlJs = require('sql.js');

const DATA_DIR = path.join(__dirname, '../../data');
const DB_PATH = process.env.DB_PATH || path.join(DATA_DIR, 'internlog.db');
const SEED_DEMO = process.env.SEED_DEMO !== 'false';

let dbInstance = null;
let transactionDepth = 0;

function persistDatabase() {
  if (!dbInstance) return;
  if (!fs.existsSync(DATA_DIR)) {
    fs.mkdirSync(DATA_DIR, { recursive: true });
  }

  const buffer = Buffer.from(dbInstance.export());
  const tempPath = `${DB_PATH}.tmp`;
  fs.writeFileSync(tempPath, buffer);

  try {
    fs.renameSync(tempPath, DB_PATH);
  } catch (error) {
    // A locked destination on Windows can reject rename; fall back to a direct write.
    fs.writeFileSync(DB_PATH, buffer);
    try {
      fs.unlinkSync(tempPath);
    } catch (cleanupError) {
      // Nothing else to do with the leftover temp file.
    }
  }
}

function saveDatabase() {
  if (!dbInstance || transactionDepth > 0) return;
  persistDatabase();
}

async function initDB() {
  if (dbInstance) return dbInstance;

  const SQL = await initSqlJs();

  if (!fs.existsSync(DATA_DIR)) {
    fs.mkdirSync(DATA_DIR, { recursive: true });
  }

  if (fs.existsSync(DB_PATH)) {
    const fileBuffer = fs.readFileSync(DB_PATH);
    dbInstance = new SQL.Database(fileBuffer);
  } else {
    dbInstance = new SQL.Database();
  }

  dbInstance.run('PRAGMA foreign_keys = ON;');

  // Create USERS table aligned with SRS Section 5.1 ERD & Increment 1/2 Auth & Profile specs
  dbInstance.run(`
    CREATE TABLE IF NOT EXISTS users (
      user_id TEXT PRIMARY KEY,
      google_id TEXT UNIQUE,
      email TEXT UNIQUE NOT NULL,
      full_name TEXT NOT NULL,
      password_hash TEXT NOT NULL,
      role TEXT NOT NULL DEFAULT 'student',
      profile_picture_url TEXT,
      student_id_number TEXT,
      contact_number TEXT,
      academic_program TEXT,
      created_at TEXT NOT NULL,
      updated_at TEXT,
      last_login_at TEXT,
      token_version INTEGER NOT NULL DEFAULT 0
    );
  `);

  // Non-destructive migration for existing Increment 1 SQLite databases
  const userColsStmt = dbInstance.prepare('PRAGMA table_info(users);');
  const existingUserCols = new Set();
  while (userColsStmt.step()) {
    const col = userColsStmt.getAsObject();
    existingUserCols.add(col.name);
  }
  userColsStmt.free();

  const profileMigrations = [
    ['student_id_number', 'TEXT'],
    ['contact_number', 'TEXT'],
    ['academic_program', 'TEXT'],
    ['updated_at', 'TEXT'],
    ['token_version', 'INTEGER NOT NULL DEFAULT 0']
  ];
  for (const [colName, colType] of profileMigrations) {
    if (!existingUserCols.has(colName)) {
      dbInstance.run(`ALTER TABLE users ADD COLUMN ${colName} ${colType};`);
    }
  }

  // Non-destructive Google identity migration for existing databases (Increment 4)
  if (!existingUserCols.has('google_id')) {
    dbInstance.run('ALTER TABLE users ADD COLUMN google_id TEXT;');
  }
  dbInstance.run(
    'CREATE UNIQUE INDEX IF NOT EXISTS idx_users_google_id ON users(google_id) WHERE google_id IS NOT NULL;'
  );

  // Create OJT_PROFILES table aligned with SRS Section 3.1 (FR-1.4, FR-1.5) & Section 5.1 ERD
  dbInstance.run(`
    CREATE TABLE IF NOT EXISTS ojt_profiles (
      profile_id TEXT PRIMARY KEY,
      user_id TEXT UNIQUE NOT NULL,
      company_name TEXT NOT NULL,
      required_hours REAL NOT NULL DEFAULT 300,
      rendered_hours REAL NOT NULL DEFAULT 0,
      start_date TEXT NOT NULL,
      working_days TEXT NOT NULL DEFAULT 'Monday,Tuesday,Wednesday,Thursday,Friday',
      estimated_completion_date TEXT,
      updated_at TEXT NOT NULL,
      FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
    );
  `);

  // Create REVOKED_TOKENS table to properly invalidate JWT sessions on logout
  dbInstance.run(`
    CREATE TABLE IF NOT EXISTS revoked_tokens (
      token TEXT PRIMARY KEY,
      revoked_at TEXT NOT NULL,
      expires_at TEXT
    );
  `);

  const revokedColsStmt = dbInstance.prepare('PRAGMA table_info(revoked_tokens);');
  const existingRevokedCols = new Set();
  while (revokedColsStmt.step()) {
    const col = revokedColsStmt.getAsObject();
    existingRevokedCols.add(col.name);
  }
  revokedColsStmt.free();
  if (!existingRevokedCols.has('expires_at')) {
    dbInstance.run('ALTER TABLE revoked_tokens ADD COLUMN expires_at TEXT;');
  }

  // Create PASSWORD_RESET_TOKENS table for expiring, single-use password recovery (Increment 2)
  dbInstance.run(`
    CREATE TABLE IF NOT EXISTS password_reset_tokens (
      reset_id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL,
      token_hash TEXT UNIQUE NOT NULL,
      expires_at TEXT NOT NULL,
      used_at TEXT,
      created_at TEXT NOT NULL,
      FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
    );
  `);

  // Create DAILY_TIME_LOGS for Increment 3 time tracking (FR-2.1 through FR-2.5)
  dbInstance.run(`
    CREATE TABLE IF NOT EXISTS daily_time_logs (
      log_id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL,
      log_date TEXT NOT NULL,
      time_in TEXT NOT NULL,
      time_out TEXT,
      break_minutes INTEGER NOT NULL DEFAULT 60,
      rendered_minutes INTEGER NOT NULL DEFAULT 0,
      status TEXT NOT NULL DEFAULT 'in_progress',
      created_at TEXT NOT NULL,
      updated_at TEXT NOT NULL,
      UNIQUE (user_id, log_date),
      FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
    );
  `);

  dbInstance.run(`
    CREATE INDEX IF NOT EXISTS idx_daily_time_logs_user_date
      ON daily_time_logs(user_id, log_date);
  `);

  // Create JOURNAL_ENTRIES for Increment 3 daily journal CRUD and AI assistance (FR-3.1 through FR-3.5)
  dbInstance.run(`
    CREATE TABLE IF NOT EXISTS journal_entries (
      journal_id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL,
      entry_date TEXT NOT NULL,
      raw_notes TEXT NOT NULL,
      polished_content TEXT,
      skills_learned TEXT,
      challenges_encountered TEXT,
      ai_assisted INTEGER NOT NULL DEFAULT 0,
      created_at TEXT NOT NULL,
      updated_at TEXT NOT NULL,
      UNIQUE (user_id, entry_date),
      FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
    );
  `);

  dbInstance.run(`
    CREATE INDEX IF NOT EXISTS idx_journal_entries_user_date
      ON journal_entries(user_id, entry_date);
  `);

  // Create WEEKLY_REPORTS for Increment 4 weekly report compilation (FR-4.1 through FR-4.5)
  dbInstance.run(`
    CREATE TABLE IF NOT EXISTS weekly_reports (
      report_id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL,
      week_start TEXT NOT NULL,
      week_end TEXT NOT NULL,
      total_minutes INTEGER NOT NULL DEFAULT 0,
      summary TEXT NOT NULL,
      created_at TEXT NOT NULL,
      updated_at TEXT NOT NULL,
      UNIQUE (user_id, week_start),
      FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
    );
  `);

  dbInstance.run(`
    CREATE INDEX IF NOT EXISTS idx_weekly_reports_user_week
      ON weekly_reports(user_id, week_start);
  `);

  // Create NOTIFICATION_LOGS for Increment 4 Brevo reminders and duplicate prevention (FR-5.1 through FR-5.5)
  dbInstance.run(`
    CREATE TABLE IF NOT EXISTS notification_logs (
      notification_id TEXT PRIMARY KEY,
      user_id TEXT NOT NULL,
      notification_type TEXT NOT NULL,
      reference_date TEXT NOT NULL,
      sent_at TEXT,
      status TEXT NOT NULL,
      provider_message_id TEXT,
      error_message TEXT,
      UNIQUE (user_id, notification_type, reference_date),
      FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
    );
  `);

  dbInstance.run(`
    CREATE INDEX IF NOT EXISTS idx_notification_logs_user_type
      ON notification_logs(user_id, notification_type, reference_date);
  `);

  // Seed a ready-to-use demo student idempotently. Tests disable this with SEED_DEMO=false.
  if (SEED_DEMO) {
    seedDemoData();
  }

  saveDatabase();
  return dbInstance;
}

function seedDemoData() {
  const demoEmail = 'student.demo@internlog.edu.ph';
  const demoUser = queryOne('SELECT user_id FROM users WHERE LOWER(email) = ?', [demoEmail]);
  const nowIso = new Date().toISOString();
  let demoUserId = demoUser ? demoUser.user_id : null;

  if (!demoUserId) {
    demoUserId = crypto.randomUUID();
    const demoHash = bcrypt.hashSync('InternLog2026!', 10);
    const demoAvatar =
      'https://ui-avatars.com/api/?name=Vinzent+Lariosa&background=0D9488&color=fff';

    dbInstance.run(
      `INSERT INTO users (
         user_id, email, full_name, password_hash, role, profile_picture_url,
         student_id_number, contact_number, academic_program, created_at, updated_at, last_login_at
       ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [
        demoUserId,
        demoEmail,
        'Vinzent Emmanuel M. Lariosa',
        demoHash,
        'student',
        demoAvatar,
        '22-4518-892',
        '+63 917 555 0192',
        'BS in Information Technology',
        nowIso,
        nowIso,
        nowIso
      ]
    );
  }

  const demoProfile = queryOne('SELECT profile_id FROM ojt_profiles WHERE user_id = ?', [demoUserId]);
  if (!demoProfile) {
    dbInstance.run(
      `INSERT INTO ojt_profiles (
         profile_id, user_id, company_name, required_hours, rendered_hours,
         start_date, working_days, estimated_completion_date, updated_at
       ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [
        crypto.randomUUID(),
        demoUserId,
        'Accenture Technology Solutions PH',
        486,
        120,
        '2026-11-03',
        'Monday,Tuesday,Wednesday,Thursday,Friday',
        null,
        nowIso
      ]
    );
  }

  const logCount = queryOne('SELECT COUNT(*) AS count FROM daily_time_logs WHERE user_id = ?', [
    demoUserId
  ]);
  if (Number(logCount?.count || 0) === 0) {
    const demoDates = [];
    const cursor = new Date(Date.UTC(2026, 10, 3));
    const end = new Date(Date.UTC(2026, 10, 23));
    while (cursor <= end) {
      const dayOfWeek = cursor.getUTCDay();
      if (dayOfWeek >= 1 && dayOfWeek <= 5) {
        demoDates.push(cursor.toISOString().slice(0, 10));
      }
      cursor.setUTCDate(cursor.getUTCDate() + 1);
    }

    for (const logDate of demoDates) {
      dbInstance.run(
        `INSERT INTO daily_time_logs (
           log_id, user_id, log_date, time_in, time_out, break_minutes,
           rendered_minutes, status, created_at, updated_at
         ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        [
          crypto.randomUUID(),
          demoUserId,
          logDate,
          '08:00',
          '17:00',
          60,
          480,
          'completed',
          nowIso,
          nowIso
        ]
      );
    }

    dbInstance.run(
      'UPDATE ojt_profiles SET rendered_hours = ?, updated_at = ? WHERE user_id = ?',
      [120, nowIso, demoUserId]
    );
  }

  const journalCount = queryOne(
    'SELECT COUNT(*) AS count FROM journal_entries WHERE user_id = ?',
    [demoUserId]
  );
  if (Number(journalCount?.count || 0) === 0) {
    const demoJournals = [
      {
        entry_date: '2026-11-03',
        raw_notes:
          'First day orientation. Met the team, reviewed the onboarding checklist, and set up my development environment.',
        polished_content:
          'On my first day, I completed the company orientation and met the project team. I reviewed the onboarding checklist, configured my development environment, and documented the access requirements needed for the coming week.',
        skills_learned: 'Company onboarding and environment setup',
        challenges_encountered: 'Learning the project structure and tooling'
      },
      {
        entry_date: '2026-11-04',
        raw_notes:
          'Read the codebase, traced the login flow, and fixed a small validation issue in the registration form.',
        polished_content:
          'I explored the codebase and traced the authentication flow from the client form to the API. I then corrected a validation issue in the registration form and verified the fix with a manual test.',
        skills_learned: 'Code tracing and form validation',
        challenges_encountered: 'Understanding the existing authentication structure'
      },
      {
        entry_date: '2026-11-05',
        raw_notes:
          'Worked on API documentation and tested error handling for invalid login attempts.',
        polished_content:
          'I updated the API documentation for the authentication endpoints and tested the error handling for invalid login attempts. I confirmed that the client displays clear messages for rejected credentials.',
        skills_learned: 'API documentation and error handling',
        challenges_encountered: 'Keeping documentation aligned with the implemented responses'
      }
    ];

    for (const journal of demoJournals) {
      dbInstance.run(
        `INSERT INTO journal_entries (
           journal_id, user_id, entry_date, raw_notes, polished_content,
           skills_learned, challenges_encountered, ai_assisted, created_at, updated_at
         ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        [
          crypto.randomUUID(),
          demoUserId,
          journal.entry_date,
          journal.raw_notes,
          journal.polished_content,
          journal.skills_learned,
          journal.challenges_encountered,
          0,
          nowIso,
          nowIso
        ]
      );
    }
  }

  // Recalculate the demo profile cache from the seeded logs. Lazy require avoids
  // a module-load cycle between the database initializer and metrics service.
  try {
    const { recalculateProfileCache } = require('../services/metricsService');
    recalculateProfileCache(demoUserId);
  } catch (error) {
    console.error('Demo profile cache recalculation failed:', error);
  }
}

function queryOne(sql, params = []) {
  if (!dbInstance) throw new Error('Database not initialized');
  const stmt = dbInstance.prepare(sql);
  stmt.bind(params);
  let result = null;
  if (stmt.step()) {
    result = stmt.getAsObject();
  }
  stmt.free();
  return result;
}

function queryAll(sql, params = []) {
  if (!dbInstance) throw new Error('Database not initialized');
  const stmt = dbInstance.prepare(sql);
  stmt.bind(params);
  const results = [];
  while (stmt.step()) {
    results.push(stmt.getAsObject());
  }
  stmt.free();
  return results;
}

/**
 * Runs one statement and persists once. Returns the number of changed rows.
 * Inside transaction(), persistence is deferred until the commit.
 */
function execute(sql, params = []) {
  if (!dbInstance) throw new Error('Database not initialized');
  dbInstance.run(sql, params);
  saveDatabase();
  return dbInstance.getRowsModified();
}

/**
 * Wraps synchronous writes in BEGIN/COMMIT and persists once on success.
 * Nested calls join the outer transaction. Async callbacks are rejected because
 * sql.js is synchronous and interleaving them would break atomicity.
 */
function transaction(callback) {
  if (typeof callback !== 'function') {
    throw new TypeError('transaction callback must be a function');
  }
  if (!dbInstance) throw new Error('Database not initialized');
  if (transactionDepth > 0) return callback();

  dbInstance.run('BEGIN');
  transactionDepth += 1;

  try {
    const result = callback();
    if (result && typeof result.then === 'function') {
      throw new Error('transaction callbacks must be synchronous');
    }
    dbInstance.run('COMMIT');
    transactionDepth = 0;
    saveDatabase();
    return result;
  } catch (error) {
    try {
      dbInstance.run('ROLLBACK');
    } catch (rollbackError) {
      console.error('Transaction rollback failed:', rollbackError);
    }
    transactionDepth = 0;
    throw error;
  }
}

module.exports = {
  initDB,
  queryOne,
  queryAll,
  execute,
  transaction,
  DB_PATH
};

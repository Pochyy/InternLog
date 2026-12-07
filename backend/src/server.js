require('dotenv').config();
const express = require('express');
const cors = require('cors');
const { initDB } = require('./config/db');
const { createRateLimiter } = require('./middleware/rateLimit');
const { cleanupRevokedTokens, startRevokedTokenCleanup } = require('./services/tokenCleanupService');
const authRoutes = require('./routes/authRoutes');
const profileRoutes = require('./routes/profileRoutes');
const userRoutes = require('./routes/userRoutes');
const logRoutes = require('./routes/logRoutes');
const journalRoutes = require('./routes/journalRoutes');
const reportRoutes = require('./routes/reportRoutes');
const reminderRoutes = require('./routes/reminderRoutes');

const app = express();
const PORT = process.env.PORT || 5000;
const RATE_LIMIT_WINDOW_MS = 15 * 60 * 1000;

const allowedOrigins = (process.env.CORS_ORIGINS || 'http://localhost:5173,http://127.0.0.1:5173')
  .split(',')
  .map((origin) => origin.trim())
  .filter(Boolean);

if (process.env.TRUST_PROXY === 'true') {
  app.set('trust proxy', 1);
}

app.use(
  cors({
    origin(origin, callback) {
      // Non-browser clients send no Origin header and are not subject to CORS.
      if (!origin) return callback(null, true);
      return callback(null, allowedOrigins.includes(origin));
    },
    exposedHeaders: ['Content-Disposition']
  })
);
app.use(express.json({ limit: '1mb' }));

app.use(
  '/api',
  createRateLimiter({
    name: 'global',
    envKey: 'GLOBAL_RATE_LIMIT_MAX',
    defaultMax: 1200,
    windowMs: RATE_LIMIT_WINDOW_MS
  })
);

app.use(
  '/api/auth',
  createRateLimiter({
    name: 'auth',
    envKey: 'AUTH_RATE_LIMIT_MAX',
    defaultMax: 100,
    windowMs: RATE_LIMIT_WINDOW_MS
  })
);

// Health check endpoint
app.get('/api/health', (req, res) => {
  res.status(200).json({
    success: true,
    service: 'InternLog API Backend',
    version: '1.0.0',
    status: 'operational'
  });
});

// Core API routes
app.use('/api/auth', authRoutes);
app.use('/api/profile', profileRoutes);
app.use('/api/users', userRoutes);
app.use('/api/logs', logRoutes);
app.use('/api/journals', journalRoutes);
app.use('/api/reports', reportRoutes);
app.use('/api/reminders', reminderRoutes);

// 404 handler for unknown endpoints
app.use((req, res) => {
  res.status(404).json({
    success: false,
    message: `Endpoint not found: ${req.method} ${req.originalUrl}`
  });
});

// Centralized error handler for malformed JSON and unexpected failures
app.use((err, req, res, next) => {
  if (err && err.type === 'entity.parse.failed') {
    return res.status(400).json({
      success: false,
      message: 'Invalid JSON payload.'
    });
  }

  console.error('Unhandled server error:', err);
  return res.status(500).json({
    success: false,
    message: 'An unexpected server error occurred.'
  });
});

async function startServer(port = PORT) {
  await initDB();
  cleanupRevokedTokens();
  const server = app.listen(port, () => {
    console.log(`=================================================`);
    console.log(`InternLog API Server running on http://localhost:${port}`);
    console.log(`Database initialized: ${process.env.DB_PATH || 'SQLite (backend/data/internlog.db)'}`);
    console.log(`=================================================`);
  });

  if (process.env.NODE_ENV !== 'test' && require.main === module) {
    require('./services/reminderService').startReminderScheduler();
    startRevokedTokenCleanup();
  }

  return server;
}

if (require.main === module) {
  startServer().catch((err) => {
    console.error('Failed to initialize SQLite database:', err);
    process.exit(1);
  });
}

module.exports = {
  app,
  startServer
};

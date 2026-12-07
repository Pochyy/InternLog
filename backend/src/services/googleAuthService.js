const crypto = require('crypto');
const jwt = require('jsonwebtoken');
const { JWT_SECRET } = require('../middleware/auth');

const GOOGLE_AUTH_ENDPOINT = 'https://accounts.google.com/o/oauth2/v2/auth';
const DEFAULT_TOKEN_URL = 'https://oauth2.googleapis.com/token';
const DEFAULT_TOKENINFO_URL = 'https://oauth2.googleapis.com/tokeninfo';
const REQUEST_TIMEOUT_MS = 10 * 1000;

class GoogleAuthError extends Error {
  constructor(message, statusCode = 401) {
    super(message);
    this.name = 'GoogleAuthError';
    this.statusCode = statusCode;
  }
}

function getGoogleConfig() {
  return {
    clientId: process.env.GOOGLE_CLIENT_ID || '',
    clientSecret: process.env.GOOGLE_CLIENT_SECRET || '',
    redirectUri: process.env.GOOGLE_REDIRECT_URI || '',
    androidClientId: process.env.GOOGLE_ANDROID_CLIENT_ID || '',
    tokenUrl: process.env.GOOGLE_OAUTH_TOKEN_URL || DEFAULT_TOKEN_URL,
    tokenInfoUrl: process.env.GOOGLE_OAUTH_TOKENINFO_URL || DEFAULT_TOKENINFO_URL
  };
}

function isGoogleConfigured() {
  const config = getGoogleConfig();
  return Boolean(config.clientId && config.clientSecret && config.redirectUri);
}

function isAndroidGoogleConfigured() {
  return Boolean(getGoogleConfig().androidClientId);
}

function createOAuthState() {
  return jwt.sign({ purpose: 'google_oauth' }, JWT_SECRET, {
    expiresIn: '10m',
    jwtid: crypto.randomUUID()
  });
}

function verifyOAuthState(state) {
  try {
    const decoded = jwt.verify(String(state), JWT_SECRET);
    if (!decoded || decoded.purpose !== 'google_oauth') {
      throw new Error('Unexpected state payload.');
    }
    return decoded;
  } catch {
    throw new GoogleAuthError(
      'Invalid or expired Google sign-in state. Please try again.',
      400
    );
  }
}

function buildAuthUrl({ state }) {
  const config = getGoogleConfig();
  const params = new URLSearchParams({
    client_id: config.clientId,
    redirect_uri: config.redirectUri,
    response_type: 'code',
    scope: 'openid email profile',
    access_type: 'online',
    prompt: 'select_account',
    include_granted_scopes: 'true'
  });

  if (state) {
    params.set('state', state);
  }

  return `${GOOGLE_AUTH_ENDPOINT}?${params.toString()}`;
}

async function exchangeCodeForIdToken(code) {
  const config = getGoogleConfig();
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);

  try {
    const response = await fetch(config.tokenUrl, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        client_id: config.clientId,
        client_secret: config.clientSecret,
        code: String(code),
        redirect_uri: config.redirectUri,
        grant_type: 'authorization_code'
      }).toString(),
      signal: controller.signal
    });

    if (!response.ok) {
      throw new GoogleAuthError(
        'Google authorization could not be completed. Please try again.',
        401
      );
    }

    const data = await response.json().catch(() => ({}));
    if (!data || !data.id_token) {
      throw new GoogleAuthError(
        'Google sign-in did not return an identity token. Please try again.',
        401
      );
    }

    return data.id_token;
  } catch (error) {
    if (error instanceof GoogleAuthError) {
      throw error;
    }

    if (error.name === 'AbortError') {
      throw new GoogleAuthError('The Google sign-in request timed out. Please try again.', 502);
    }

    throw new GoogleAuthError('Unable to reach Google sign-in. Please try again.', 502);
  } finally {
    clearTimeout(timeout);
  }
}

async function verifyIdToken(idToken, allowedAudiences) {
  const config = getGoogleConfig();
  const audiences = (allowedAudiences || []).filter(Boolean);
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);

  try {
    const response = await fetch(
      `${config.tokenInfoUrl}?id_token=${encodeURIComponent(String(idToken))}`,
      { signal: controller.signal }
    );

    if (!response.ok) {
      throw new GoogleAuthError('Invalid Google credential. Please try again.', 401);
    }

    const data = await response.json().catch(() => null);
    if (!data || typeof data !== 'object') {
      throw new GoogleAuthError('Invalid Google credential. Please try again.', 401);
    }

    if (!audiences.includes(data.aud)) {
      throw new GoogleAuthError('Invalid Google credential. Please try again.', 401);
    }

    if (!(data.email_verified === true || data.email_verified === 'true')) {
      throw new GoogleAuthError('Your Google email address is not verified.', 401);
    }

    const email = typeof data.email === 'string' ? data.email.trim().toLowerCase() : '';
    if (!email || !data.sub) {
      throw new GoogleAuthError('Invalid Google credential. Please try again.', 401);
    }

    const expirySeconds = Number(data.exp);
    if (!Number.isFinite(expirySeconds) || expirySeconds * 1000 <= Date.now()) {
      throw new GoogleAuthError('Invalid Google credential. Please try again.', 401);
    }

    return {
      sub: String(data.sub),
      email,
      name: typeof data.name === 'string' ? data.name : '',
      picture: typeof data.picture === 'string' ? data.picture : ''
    };
  } catch (error) {
    if (error instanceof GoogleAuthError) {
      throw error;
    }

    if (error.name === 'AbortError') {
      throw new GoogleAuthError(
        'The Google verification request timed out. Please try again.',
        502
      );
    }

    throw new GoogleAuthError(
      'Unable to verify the Google credential. Please try again.',
      502
    );
  } finally {
    clearTimeout(timeout);
  }
}

module.exports = {
  GoogleAuthError,
  getGoogleConfig,
  isGoogleConfigured,
  isAndroidGoogleConfigured,
  createOAuthState,
  verifyOAuthState,
  buildAuthUrl,
  exchangeCodeForIdToken,
  verifyIdToken
};

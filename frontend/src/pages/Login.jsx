import React, { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../api';

const GOOGLE_STATE_KEY = 'internlog_google_state';

export default function Login() {
  const { login, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const googleConfigured = Boolean(import.meta.env.VITE_GOOGLE_CLIENT_ID);

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [googlePending, setGooglePending] = useState(false);

  if (isAuthenticated) {
    return <Navigate to="/dashboard" replace />;
  }

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!email.trim() || !password) {
      setError('Please enter both your email address and password.');
      return;
    }

    setSubmitting(true);
    try {
      await login(email.trim(), password);
      navigate('/dashboard', { replace: true });
    } catch (err) {
      setError(err.message || 'Invalid credentials. Please try again.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleGoogleSignIn = async () => {
    setError('');

    if (!googleConfigured) {
      setError('Google sign-in is not configured for this build.');
      return;
    }

    setGooglePending(true);
    try {
      const res = await apiRequest('/auth/google/url', { method: 'GET' });
      const authUrl = res.data?.url;
      const authState = res.data?.state;

      if (!authUrl || !authState) {
        throw new Error('Unable to start Google sign-in.');
      }

      sessionStorage.setItem(GOOGLE_STATE_KEY, authState);
      window.location.assign(authUrl);
    } catch (err) {
      setGooglePending(false);
      setError(err.message || 'Unable to start Google sign-in.');
    }
  };

  return (
    <div style={{ padding: '0 1rem' }}>
      <div className="auth-split-layout">
        {/* Left Showcase Panel */}
        <aside className="auth-showcase-panel">
          <div>
            <div className="showcase-badge">
              <svg
                width="14"
                height="14"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2.5"
                strokeLinecap="round"
                strokeLinejoin="round"
                aria-hidden="true"
              >
                <polyline points="20 6 9 17 4 12" />
              </svg>
              <span>Smart OJT Hours & Journal System</span>
            </div>

            <h2 className="showcase-title">
              Track Every Internship Hour with Precision.
            </h2>
            <p className="showcase-subtitle">
              InternLog empowers OJT students to record daily time logs, forecast completion dates,
              and turn rough notes into formal weekly reports.
            </p>

            <div className="showcase-bento-preview" aria-hidden="true">
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  fontSize: '0.8rem',
                  fontWeight: 700,
                  color: '#CCFBF1'
                }}
              >
                <span>LIVE PROGRESS TRACKER</span>
                <span style={{ color: '#FDBA74' }}>On Track</span>
              </div>
              <div className="preview-metrics-row">
                <div className="preview-metric-box">
                  <div className="preview-metric-val">486h</div>
                  <div className="preview-metric-lbl">Target Hours</div>
                </div>
                <div className="preview-metric-box">
                  <div className="preview-metric-val">100%</div>
                  <div className="preview-metric-lbl">Auto-Computed</div>
                </div>
                <div className="preview-metric-box">
                  <div className="preview-metric-val">AI</div>
                  <div className="preview-metric-lbl">Journal Polish</div>
                </div>
              </div>
            </div>
          </div>

          <ul className="showcase-feature-list">
            <li className="showcase-feature-item">
              <span className="feature-check-icon" aria-hidden="true">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3">
                  <polyline points="20 6 9 17 4 12" />
                </svg>
              </span>
              <span>Real-time rendered hours & dynamic completion forecasting</span>
            </li>
            <li className="showcase-feature-item">
              <span className="feature-check-icon" aria-hidden="true">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3">
                  <polyline points="20 6 9 17 4 12" />
                </svg>
              </span>
              <span>Custom host company & weekly work schedule setup</span>
            </li>
            <li className="showcase-feature-item">
              <span className="feature-check-icon" aria-hidden="true">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3">
                  <polyline points="20 6 9 17 4 12" />
                </svg>
              </span>
              <span>Protected account access and shared web/mobile records</span>
            </li>
          </ul>
        </aside>

        {/* Right Authentication Form Panel */}
        <section className="auth-form-panel">
          <div className="auth-header">
            <h1>Welcome Back</h1>
            <p>Sign in to your InternLog account to continue</p>
          </div>

          {error && (
            <div className="alert alert-error" role="alert">
              <svg
                width="18"
                height="18"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2.2"
                strokeLinecap="round"
                strokeLinejoin="round"
                style={{ flexShrink: 0, marginTop: '1px' }}
                aria-hidden="true"
              >
                <circle cx="12" cy="12" r="10" />
                <line x1="12" y1="8" x2="12" y2="12" />
                <line x1="12" y1="16" x2="12.01" y2="16" />
              </svg>
              <span>{error}</span>
            </div>
          )}

          <form onSubmit={handleSubmit} noValidate>
            <div className="form-group">
              <label className="form-label" htmlFor="email">
                Email Address
              </label>
              <div className="input-with-icon">
                <span className="input-icon-left" aria-hidden="true">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                    <rect x="2" y="4" width="20" height="16" rx="2" />
                    <path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7" />
                  </svg>
                </span>
                <input
                  id="email"
                  type="email"
                  className="form-input has-left-icon"
                  placeholder="student@university.edu.ph"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  autoComplete="email"
                  required
                />
              </div>
            </div>

            <div className="form-group">
              <div
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  marginBottom: '0.4rem'
                }}
              >
                <label className="form-label" htmlFor="password" style={{ marginBottom: 0 }}>
                  Password
                </label>
                <Link
                  to="/forgot-password"
                  style={{
                    fontSize: '0.83rem',
                    fontWeight: 700,
                    color: 'var(--color-primary-hover)',
                    textDecoration: 'none'
                  }}
                >
                  Forgot Password?
                </Link>
              </div>
              <div className="input-with-icon">
                <span className="input-icon-left" aria-hidden="true">
                  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                    <rect x="3" y="11" width="18" height="11" rx="2" ry="2" />
                    <path d="M7 11V7a5 5 0 0 1 10 0v4" />
                  </svg>
                </span>
                <input
                  id="password"
                  type={showPassword ? 'text' : 'password'}
                  className="form-input has-left-icon has-right-icon"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  autoComplete="current-password"
                  required
                />
                <button
                  type="button"
                  className="input-action-right"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? (
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                      <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94" />
                      <path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19" />
                      <line x1="1" y1="1" x2="23" y2="23" />
                    </svg>
                  ) : (
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                      <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" />
                      <circle cx="12" cy="12" r="3" />
                    </svg>
                  )}
                </button>
              </div>
            </div>

            <button
              type="submit"
              className="btn btn-primary"
              style={{ marginTop: '0.5rem' }}
              disabled={submitting}
            >
              <span>{submitting ? 'Signing In...' : 'Sign In to Dashboard'}</span>
              <svg
                width="18"
                height="18"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2.3"
                strokeLinecap="round"
                strokeLinejoin="round"
                aria-hidden="true"
              >
                <line x1="5" y1="12" x2="19" y2="12" />
                <polyline points="12 5 19 12 12 19" />
              </svg>
            </button>
          </form>

          <div className="auth-divider">
            <span>or</span>
          </div>

          <button
            type="button"
            className="google-btn"
            onClick={handleGoogleSignIn}
            disabled={googlePending || submitting || !googleConfigured}
          >
            <span className="google-g" aria-hidden="true">
              G
            </span>
            <span>{googlePending ? 'Redirecting to Google...' : 'Continue with Google'}</span>
          </button>
          {!googleConfigured && (
            <p className="field-hint">Google sign-in is not configured for this build.</p>
          )}

          <div className="auth-footer">
            New to InternLog? <Link to="/register">Create an Account</Link>
          </div>
        </section>
      </div>
    </div>
  );
}

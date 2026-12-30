import React, { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

const STATE_KEY = 'internlog_google_state';

export default function GoogleCallback() {
  const { loginWithGoogle } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [error, setError] = useState('');
  const startedRef = useRef(false);

  const code = searchParams.get('code') || '';
  const state = searchParams.get('state') || '';
  const googleError = searchParams.get('error') || '';

  useEffect(() => {
    if (startedRef.current) return;
    startedRef.current = true;

    const expectedState = sessionStorage.getItem(STATE_KEY);
    const linking = sessionStorage.getItem('internlog_google_link_state') === state;
    sessionStorage.removeItem('internlog_google_link_state');

    if (googleError) {
      sessionStorage.removeItem(STATE_KEY);
      setError('Google sign-in was cancelled or denied.');
      return;
    }

    if (!code) {
      setError('Google sign-in did not return an authorization code.');
      return;
    }

    if (!expectedState || expectedState !== state) {
      sessionStorage.removeItem(STATE_KEY);
      setError('Google sign-in state did not match. Please try again.');
      return;
    }

    (async () => {
      try {
        await loginWithGoogle(code, state, linking);
        sessionStorage.removeItem(STATE_KEY);
        navigate('/dashboard', { replace: true });
      } catch (err) {
        sessionStorage.removeItem(STATE_KEY);
        setError(err.message || 'Google sign-in could not be completed.');
      }
    })();
  }, [code, state, googleError, loginWithGoogle, navigate]);

  return (
    <div style={{ padding: '2rem 1rem', display: 'flex', justifyContent: 'center' }}>
      <section className="bento-card" style={{ maxWidth: '460px', width: '100%' }}>
        <div className="auth-header" style={{ marginBottom: '1rem' }}>
          <h1>Google Sign-In</h1>
          <p>Completing Google sign-in securely.</p>
        </div>

        {error ? (
          <>
            <div className="alert alert-error" role="alert">
              <span>{error}</span>
            </div>
            <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
              <Link to="/login" className="btn btn-primary">
                Back to Sign In
              </Link>
              <Link to="/register" className="btn btn-secondary">
                Create an Account
              </Link>
            </div>
          </>
        ) : (
          <p>Completing Google sign-in...</p>
        )}
      </section>
    </div>
  );
}

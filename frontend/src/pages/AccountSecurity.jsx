import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../api';
export default function AccountSecurity() {
  const { user, accountAction, logout } = useAuth();
  const navigate = useNavigate();
  const [code, setCode] = useState(''), [email, setEmail] = useState(''), [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false), [message, setMessage] = useState(''), [error, setError] = useState('');
  const run = async (fn) => {
    if (busy) return;
    setBusy(true); setMessage(''); setError('');
    try { await fn(); } catch (err) { setError(err.message); } finally { setBusy(false); }
  };
  const action = (path, payload, notice) => run(async () => { await accountAction(path, payload); setMessage(notice); });
  return <main className="dashboard-container"><section className="bento-card">
    <h1>{user.email_verified ? 'Account security' : 'Verify your email'}</h1>
    <p>Registered email: {user.email}. {user.email_verified ? 'Verified.' : 'Verify before accessing internship records.'}</p>
    {!user.email_verified && <button className="btn btn-secondary" disabled={busy} onClick={() => action('/auth/resend-verification', {}, 'Check your inbox; wait one minute between requests.')}>Resend verification code</button>}
    <form onSubmit={e => { e.preventDefault(); run(async () => {
      await accountAction('/auth/verify-email', { code: code.trim() }); setCode(''); navigate('/dashboard', { replace: true });
    }); }}><label className="form-label" htmlFor="verify-code">Emailed verification code</label>
      <input className="form-input" id="verify-code" required value={code} onChange={e => setCode(e.target.value)} autoComplete="one-time-code" />
      <button className="btn btn-primary" disabled={busy}>Verify email</button></form>
    <h2>Change recovery email</h2><p>Sign in again if requested. Your current address stays unchanged until the new one is verified.</p>
    <form onSubmit={e => { e.preventDefault(); action('/auth/request-email-change', { email }, 'Check the new address; enter its code above.'); }}>
      <label className="form-label" htmlFor="new-email">New email</label>
      <input className="form-input" id="new-email" type="email" required value={email} onChange={e => setEmail(e.target.value)} />
      <button className="btn btn-secondary" disabled={busy}>Send verification code</button></form>
    {user.email_verified && !user.google_linked && <button className="btn btn-secondary" disabled={busy} onClick={() => run(async () => {
      const res = await apiRequest('/auth/google/link/url');
      sessionStorage.setItem('internlog_google_state', res.data.state);
      sessionStorage.setItem('internlog_google_link_state', res.data.state);
      window.location.assign(res.data.url);
    })}>Link Google account</button>}
    {user.email_verified && user.google_linked && user.password_state !== 'ENABLED' && <form onSubmit={e => { e.preventDefault(); run(async () => {
      await accountAction('/auth/enable-password', { password }); setPassword(''); setMessage('Password login enabled.');
    }); }}><label className="form-label" htmlFor="new-password">Enable password login (optional)</label>
      <input className="form-input" type="password" id="new-password" minLength={6} required value={password} onChange={e => setPassword(e.target.value)} autoComplete="new-password" />
      <button className="btn btn-secondary" disabled={busy}>Enable password</button></form>}
    {message && <p role="status">{message}</p>}{error && <p role="alert">{error}</p>}
    <button className="btn btn-secondary" onClick={async () => { await logout(); navigate('/login'); }}>Sign out</button>
    {user.email_verified && <p><Link to="/profile">Back to profile</Link></p>}
  </section></main>;
}
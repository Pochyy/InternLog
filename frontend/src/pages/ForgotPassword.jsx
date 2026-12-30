import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../api';
export default function ForgotPassword() {
  const [email, setEmail] = useState(''), [message, setMessage] = useState(''), [error, setError] = useState(''), [busy, setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault(); setBusy(true); setError(''); setMessage('');
    try {
      const result = await apiRequest('/auth/forgot-password', { method: 'POST', body: JSON.stringify({ email: email.trim() }) });
      setMessage(result.data?.message || 'If eligible, check your email for a recovery code.');
    } catch (err) { setError(err.message); } finally { setBusy(false); }
  }
  return <main className="auth-wrapper"><section className="auth-card">
    <h1>Recover your password</h1><p>Enter your registered email. If eligible, a recovery code will be sent privately.</p>
    <form onSubmit={submit}><label className="form-label" htmlFor="recovery-email">Email address</label>
      <input className="form-input" id="recovery-email" type="email" required value={email} onChange={e => setEmail(e.target.value)} />
      <button className="btn btn-primary" disabled={busy}>{busy ? 'Requesting…' : 'Request recovery code'}</button></form>
    {message && <p role="status">{message}</p>}{error && <p role="alert">{error}</p>}
    <p><Link to="/reset-password">Enter an emailed recovery code</Link></p><p><Link to="/login">Back to sign in</Link></p>
  </section></main>;
}
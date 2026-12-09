import React from 'react';
import { Link } from 'react-router-dom';

export default function NotFound() {
  return (
    <main className="dashboard-container" style={{ display: 'flex', justifyContent: 'center' }}>
      <section className="bento-card" style={{ maxWidth: '560px', width: '100%', marginTop: '3rem' }}>
        <div className="hero-tag">404</div>
        <h1 style={{ marginTop: '0.6rem' }}>Page not found</h1>
        <p style={{ color: '#475569' }}>
          The page you are looking for does not exist or may have been moved.
        </p>
        <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap', marginTop: '1rem' }}>
          <Link to="/dashboard" className="btn btn-primary">Back to Dashboard</Link>
          <Link to="/login" className="btn btn-secondary">Sign In</Link>
        </div>
      </section>
    </main>
  );
}

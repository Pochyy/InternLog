import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../api';
import OjtSetupModal from '../components/OjtSetupModal';

function formatDateLabel(dateString) {
  if (!dateString) return '—';
  const date = new Date(`${dateString}T00:00:00`);
  if (Number.isNaN(date.getTime())) return dateString;
  return date.toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric'
  });
}

export default function StudentDashboard() {
  const { user, ojtProfile, setOjtProfile } = useAuth();
  const [metrics, setMetrics] = useState({
    profile_configured: false,
    required_hours: 0,
    rendered_hours: 0,
    remaining_hours: 0,
    completion_percentage: 0,
    estimated_completion_date: null,
    average_daily_hours: 0
  });
  const [showSetupModal, setShowSetupModal] = useState(false);
  const [loadingProfile, setLoadingProfile] = useState(true);
  const [todayData, setTodayData] = useState({
    date: '',
    log: null,
    active_session: null,
    profile_configured: false
  });
  const [loadingToday, setLoadingToday] = useState(true);

  useEffect(() => {
    async function loadProfile() {
      try {
        const res = await apiRequest('/profile', { method: 'GET' });
        if (res.success && res.data) {
          setOjtProfile(res.data.ojt_profile);
          setMetrics(res.data.metrics);
        }
      } catch (err) {
        console.error('Error loading profile:', err);
      } finally {
        setLoadingProfile(false);
      }
    }
    loadProfile();
  }, [setOjtProfile]);

  useEffect(() => {
    async function loadToday() {
      try {
        const res = await apiRequest('/logs/today', { method: 'GET' });
        if (res.success && res.data) {
          setTodayData(res.data);
        }
      } catch (err) {
        console.error('Error loading today’s attendance:', err);
      } finally {
        setLoadingToday(false);
      }
    }
    loadToday();
  }, []);

  const handleProfileSaved = async (data) => {
    setOjtProfile(data.ojt_profile);
    setMetrics(data.metrics);
    setShowSetupModal(false);

    try {
      const res = await apiRequest('/logs/today', { method: 'GET' });
      if (res.success && res.data) {
        setTodayData(res.data);
      }
    } catch (err) {
      console.error('Error refreshing today’s attendance after setup:', err);
    }
  };

  return (
    <main className="dashboard-container">
      {/* Onboarding Action Alert if OJT Profile is not yet configured */}
      {!loadingProfile && !ojtProfile && (
        <div
          className="alert alert-warning"
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            flexWrap: 'wrap',
            gap: '1rem',
            marginBottom: '1.5rem'
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
            <svg
              width="22"
              height="22"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2.3"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <circle cx="12" cy="12" r="10" />
              <line x1="12" y1="8" x2="12" y2="12" />
              <line x1="12" y1="16" x2="12.01" y2="16" />
            </svg>
            <div>
              <strong>Complete Your OJT Setup:</strong> Set up your Host Company, Total Required
              Hours, Start Date, and Weekly Schedule to activate your completion forecast.
            </div>
          </div>
          <button
            type="button"
            className="btn btn-accent"
            style={{ minHeight: '40px', padding: '0.5rem 1.1rem', fontSize: '0.86rem' }}
            onClick={() => setShowSetupModal(true)}
          >
            Set Up OJT Profile
          </button>
        </div>
      )}

      {/* Bento Grid Layout */}
      <section className="bento-grid">
        {/* Bento Tile 1 (Span 8): Hero Welcome & Progress Bar */}
        <div className="bento-card bento-hero bento-span-8">
          <div className="bento-hero-top">
            <div>
              <div className="hero-tag">
                <svg
                  width="13"
                  height="13"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2.5"
                  aria-hidden="true"
                >
                  <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" />
                </svg>
                <span>OJT Student Workspace</span>
              </div>
              <h1>Welcome back, {user?.full_name}!</h1>
              <p>
                {ojtProfile
                  ? `Currently training at ${ojtProfile.company_name}. Keep logging your daily attendance and activities to stay on track.`
                  : 'Your InternLog workspace is ready. Configure your host company placement details to begin tracking your internship hours.'}
              </p>
            </div>

            <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
              <Link to="/time-logs" className="btn btn-accent">
                <svg
                  width="17"
                  height="17"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2.2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  aria-hidden="true"
                >
                  <circle cx="12" cy="12" r="10" />
                  <polyline points="12 6 12 12 16 14" />
                </svg>
                <span>Log Time</span>
              </Link>
              <button
                type="button"
                className="btn"
                onClick={() => setShowSetupModal(true)}
                style={{
                  background: 'rgba(255, 255, 255, 0.16)',
                  color: '#FFFFFF',
                  border: '1px solid rgba(255, 255, 255, 0.28)'
                }}
              >
                <svg
                  width="17"
                  height="17"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2.2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                  aria-hidden="true"
                >
                  <path d="M12 20h9" />
                  <path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z" />
                </svg>
                <span>{ojtProfile ? 'Edit OJT Setup' : 'Configure OJT Details'}</span>
              </button>
            </div>
          </div>

          <div className="hero-progress-box">
            <div className="hero-progress-header">
              <span>Overall Internship Progress</span>
              <span style={{ color: '#FDBA74', fontSize: '0.95rem' }}>
                {metrics.profile_configured
                  ? `${metrics.completion_percentage}% Completed`
                  : 'Setup Required'}
              </span>
            </div>
            <div className="progress-track">
              <div
                className="progress-fill"
                style={{
                  width: metrics.profile_configured
                    ? `${Math.min(100, metrics.completion_percentage)}%`
                    : '0%'
                }}
              />
            </div>
          </div>
        </div>

        {/* Bento Tile 2 (Span 4): Estimated Completion Spotlight */}
        <div className="bento-card bento-spotlight bento-span-4">
          <div>
            <div className="kpi-header">
              <span className="stat-label">Estimated Completion</span>
              <div className="kpi-icon-box kpi-icon-amber" aria-hidden="true">
                <svg
                  width="22"
                  height="22"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2.2"
                >
                  <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
                  <line x1="16" y1="2" x2="16" y2="6" />
                  <line x1="8" y1="2" x2="8" y2="6" />
                  <line x1="3" y1="10" x2="21" y2="10" />
                </svg>
              </div>
            </div>
            <div className="stat-value" style={{ fontSize: '1.65rem', marginTop: '0.35rem' }}>
              {metrics.estimated_completion_date
                ? formatDateLabel(metrics.estimated_completion_date)
                : 'Pending Setup'}
            </div>
            <div className="stat-subtext">
              {metrics.average_daily_hours
                ? `Projected end date based on a ${metrics.average_daily_hours} hrs/day average across your active working days.`
                : 'Projected end date based on your active working days.'}
            </div>
          </div>

          <div
            style={{
              marginTop: '1.25rem',
              padding: '0.85rem 1rem',
              background: '#FFFFFF',
              border: '1px solid var(--color-border)',
              borderRadius: '12px',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              fontSize: '0.84rem'
            }}
          >
            <span style={{ color: '#475569', fontWeight: 600 }}>Host Company</span>
            <span style={{ color: '#134E4A', fontWeight: 800 }}>
              {ojtProfile?.company_name || 'Unconfigured'}
            </span>
          </div>
        </div>

        {/* Bento Tile 3 (Span 3): Total Required Hours */}
        <div className="bento-card bento-span-3">
          <div className="kpi-header">
            <span className="stat-label">Required Hours</span>
            <div className="kpi-icon-box kpi-icon-teal" aria-hidden="true">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                <circle cx="12" cy="12" r="10" />
                <polyline points="12 6 12 12 16 14" />
              </svg>
            </div>
          </div>
          <div className="stat-value">
            {metrics.profile_configured ? `${metrics.required_hours}h` : '—'}
          </div>
          <div className="stat-subtext">Target internship duration</div>
        </div>

        {/* Bento Tile 4 (Span 3): Hours Rendered */}
        <div className="bento-card bento-span-3">
          <div className="kpi-header">
            <span className="stat-label">Hours Rendered</span>
            <div className="kpi-icon-box kpi-icon-emerald" aria-hidden="true">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14" />
                <polyline points="22 4 12 14.01 9 11.01" />
              </svg>
            </div>
          </div>
          <div className="stat-value">
            {metrics.profile_configured ? `${metrics.rendered_hours}h` : '—'}
          </div>
          <div className="stat-subtext">Logged cumulative hours</div>
        </div>

        {/* Bento Tile 5 (Span 3): Hours Remaining */}
        <div className="bento-card bento-span-3">
          <div className="kpi-header">
            <span className="stat-label">Hours Remaining</span>
            <div className="kpi-icon-box kpi-icon-amber" aria-hidden="true">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                <path d="M5 22h14" />
                <path d="M5 2h14" />
                <path d="M17 22v-4.172a2 2 0 0 0-.586-1.414L12 12l-4.414 4.414A2 2 0 0 0 7 17.828V22" />
                <path d="M7 2v4.172a2 2 0 0 0 .586 1.414L12 12l4.414-4.414A2 2 0 0 0 17 6.172V2" />
              </svg>
            </div>
          </div>
          <div className="stat-value">
            {metrics.profile_configured ? `${metrics.remaining_hours}h` : '—'}
          </div>
          <div className="stat-subtext">Remaining balance to finish</div>
        </div>

        {/* Bento Tile 6 (Span 3): Weekly Schedule */}
        <div className="bento-card bento-span-3">
          <div className="kpi-header">
            <span className="stat-label">Active Days / Wk</span>
            <div className="kpi-icon-box kpi-icon-slate" aria-hidden="true">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                <path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z" />
                <circle cx="12" cy="10" r="3" />
              </svg>
            </div>
          </div>
          <div className="stat-value">
            {ojtProfile?.working_days
              ? `${ojtProfile.working_days.split(',').length} Days`
              : '—'}
          </div>
          <div className="stat-subtext">
            {ojtProfile?.working_days
              ? ojtProfile.working_days
                  .split(',')
                  .map((d) => d.trim().slice(0, 3))
                  .join(', ')
              : 'Configure working days'}
          </div>
        </div>

        {/* Bento Tile 7 (Span 12): Today's Attendance */}
        <div className="bento-card bento-span-12">
          <div className="panel-header">
            <div className="panel-title-wrap">
              <svg
                width="20"
                height="20"
                viewBox="0 0 24 24"
                fill="none"
                stroke="#0D9488"
                strokeWidth="2.2"
                aria-hidden="true"
              >
                <circle cx="12" cy="12" r="10" />
                <polyline points="12 6 12 12 16 14" />
              </svg>
              <h2>Today&apos;s Attendance</h2>
            </div>
            <Link
              to="/time-logs"
              className="btn btn-ghost"
              style={{ minHeight: '36px', padding: '0.35rem 0.85rem', fontSize: '0.8rem' }}
            >
              Open Time Logs
            </Link>
          </div>

          {loadingToday ? (
            <p style={{ color: 'var(--color-muted-foreground)', fontSize: '0.88rem' }}>
              Loading today&apos;s attendance...
            </p>
          ) : !todayData.profile_configured ? (
            <p style={{ color: 'var(--color-muted-foreground)', fontSize: '0.88rem' }}>
              Configure your OJT placement to unlock daily time logging.
            </p>
          ) : todayData.log ? (
            <div className="dashboard-today-grid">
              <div className="info-item">
                <span className="info-key">Date</span>
                <span className="info-val">{formatDateLabel(todayData.log.log_date)}</span>
              </div>
              <div className="info-item">
                <span className="info-key">Time In</span>
                <span className="info-val">{todayData.log.time_in}</span>
              </div>
              <div className="info-item">
                <span className="info-key">Time Out</span>
                <span className="info-val">{todayData.log.time_out || '—'}</span>
              </div>
              <div className="info-item">
                <span className="info-key">Rendered</span>
                <span className="info-val">{todayData.log.hours_rendered}h</span>
              </div>
              <div className="info-item">
                <span className="info-key">Status</span>
                <span className="info-val">
                  <span className={`time-log-status ${todayData.log.status}`}>
                    {todayData.log.status === 'completed' ? 'Completed' : 'In Progress'}
                  </span>
                </span>
              </div>
            </div>
          ) : todayData.active_session ? (
            <div className="alert alert-warning" style={{ marginBottom: 0 }}>
              <span>
                You have an unfinished session for{' '}
                {formatDateLabel(todayData.active_session.log_date)}. Complete it before starting a
                new time log.
              </span>
              <Link to="/time-logs" className="btn btn-accent">
                Complete Session
              </Link>
            </div>
          ) : (
            <div className="dashboard-today-empty">
              <div>
                <strong>No time log for today yet.</strong>
                <p>Clock in from the Time Logs workspace to start tracking your shift.</p>
              </div>
              <Link to="/time-logs" className="btn btn-secondary">
                Clock In Now
              </Link>
            </div>
          )}
        </div>

        {/* Bento Tile 8 (Span 6): OJT Placement & Student Profile Card */}
        <div className="bento-card bento-span-6">
          <div className="panel-header">
            <div className="panel-title-wrap">
              <svg
                width="20"
                height="20"
                viewBox="0 0 24 24"
                fill="none"
                stroke="#0D9488"
                strokeWidth="2.2"
                aria-hidden="true"
              >
                <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
                <circle cx="12" cy="7" r="4" />
              </svg>
              <h2>OJT Placement & Student Profile</h2>
            </div>
            <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
              <Link
                to="/profile"
                className="btn btn-ghost"
                style={{ minHeight: '36px', padding: '0.35rem 0.85rem', fontSize: '0.8rem' }}
              >
                Manage Account
              </Link>
              <button
                type="button"
                className="btn btn-ghost"
                style={{ minHeight: '36px', padding: '0.35rem 0.85rem', fontSize: '0.8rem' }}
                onClick={() => setShowSetupModal(true)}
              >
                {ojtProfile ? 'Edit OJT' : 'Configure OJT'}
              </button>
            </div>
          </div>

          <div className="info-list">
            <div className="info-item">
              <span className="info-key">Student Full Name</span>
              <span className="info-val">{user?.full_name}</span>
            </div>
            <div className="info-item">
              <span className="info-key">Registered Email</span>
              <span className="info-val">{user?.email}</span>
            </div>
            <div className="info-item">
              <span className="info-key">Student ID Number</span>
              <span className="info-val">{user?.student_id_number || 'Not set'}</span>
            </div>
            <div className="info-item">
              <span className="info-key">Academic Program</span>
              <span className="info-val">{user?.academic_program || 'Not set'}</span>
            </div>
            <div className="info-item">
              <span className="info-key">Host Company Name</span>
              <span className="info-val">
                {ojtProfile?.company_name || 'Not configured yet'}
              </span>
            </div>
            <div className="info-item">
              <span className="info-key">Official Start Date</span>
              <span className="info-val">{ojtProfile?.start_date || '—'}</span>
            </div>
            <div className="info-item">
              <span className="info-key">Designated Working Days</span>
              <span className="info-val">
                {ojtProfile?.working_days
                  ? ojtProfile.working_days
                      .split(',')
                      .map((d) => d.trim().slice(0, 3))
                      .join(', ')
                  : '—'}
              </span>
            </div>
          </div>
        </div>

        {/* Bento Tile 8 (Span 6): Workspace Features & Tools Card */}
        <div className="bento-card bento-span-6">
          <div className="panel-header">
            <div className="panel-title-wrap">
              <svg
                width="20"
                height="20"
                viewBox="0 0 24 24"
                fill="none"
                stroke="#0D9488"
                strokeWidth="2.2"
                aria-hidden="true"
              >
                <rect x="3" y="3" width="7" height="7" />
                <rect x="14" y="3" width="7" height="7" />
                <rect x="14" y="14" width="7" height="7" />
                <rect x="3" y="14" width="7" height="7" />
              </svg>
              <h2>Workspace Features & Tools</h2>
            </div>
          </div>

          <div className="module-item">
            <div>
              <div className="module-title">OJT Profile & Placement Tracker</div>
              <div className="module-desc">
                Manage your host company details, target training hours, work schedule, and
                completion forecast.
              </div>
            </div>
            <span className="badge-active">Active</span>
          </div>

          <div className="module-item">
            <div>
              <div className="module-title">Student Account & Security Management</div>
              <div className="module-desc">
                Update your student ID, contact number, academic program, and account credentials.
              </div>
            </div>
            <span className="badge-active">Active</span>
          </div>

          <div className="module-item">
            <div>
              <div className="module-title">Daily Time In / Time Out Log</div>
              <div className="module-desc">
                Record your daily shift timestamps with automatic rendered hours computation.
              </div>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', flexWrap: 'wrap' }}>
              <span className="badge-active">Active</span>
              <Link
                to="/time-logs"
                className="btn btn-ghost"
                style={{ minHeight: '30px', padding: '0.2rem 0.6rem', fontSize: '0.76rem' }}
              >
                Open
              </Link>
            </div>
          </div>

          <div className="module-item">
            <div>
              <div className="module-title">Smart Daily Journal & AI Assistant</div>
              <div className="module-desc">
                Write quick daily notes and polish them into formal journal entries with AI
                assistance.
              </div>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.4rem', flexWrap: 'wrap' }}>
              <span className="badge-active">Active</span>
              <Link
                to="/journals"
                className="btn btn-ghost"
                style={{ minHeight: '30px', padding: '0.2rem 0.6rem', fontSize: '0.76rem' }}
              >
                Open
              </Link>
            </div>
          </div>

          <div className="module-item" style={{ marginBottom: 0 }}>
            <div>
              <div className="module-title">Weekly Reports & Printable PDF Export</div>
              <div className="module-desc">
                Compile your weekly logs into school-ready PDF reports with automated email
                reminders.
              </div>
            </div>
            <span className="badge-upcoming">Coming Soon</span>
          </div>
        </div>
      </section>

      {showSetupModal && (
        <OjtSetupModal
          existingProfile={ojtProfile}
          onClose={() => setShowSetupModal(false)}
          onSaved={handleProfileSaved}
        />
      )}
    </main>
  );
}

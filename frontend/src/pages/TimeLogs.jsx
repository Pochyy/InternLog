import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../api';
import { getDateInTimeZone, getTimeInTimeZone, getTimePartsInTimeZone } from '../time';

const EMPTY_SUMMARY = {
  profile_configured: false,
  required_hours: 0,
  rendered_hours: 0,
  remaining_hours: 0,
  completion_percentage: 0,
  estimated_completion_date: null,
  completed_days: 0,
  average_daily_hours: 0,
  active_session: null
};

function formatDate(dateString) {
  if (!dateString) return '—';
  const date = new Date(`${dateString}T00:00:00`);
  if (Number.isNaN(date.getTime())) return dateString;
  return date.toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric'
  });
}

function formatDay(dateString) {
  if (!dateString) return '';
  const date = new Date(`${dateString}T00:00:00`);
  if (Number.isNaN(date.getTime())) return '';
  return date.toLocaleDateString('en-US', { weekday: 'long' });
}

function formatElapsed(timeIn, now) {
  if (!timeIn) return '00:00:00';
  const [startHours, startMinutes] = timeIn.split(':').map(Number);
  const current = getTimePartsInTimeZone(now);
  const startSeconds = startHours * 3600 + startMinutes * 60;
  const currentSeconds = current.hours * 3600 + current.minutes * 60 + current.seconds;
  const diff = Math.max(0, currentSeconds - startSeconds);
  const elapsedHours = Math.floor(diff / 3600);
  const elapsedMinutes = Math.floor((diff % 3600) / 60);
  const elapsedSeconds = diff % 60;
  return [elapsedHours, elapsedMinutes, elapsedSeconds]
    .map((value) => String(value).padStart(2, '0'))
    .join(':');
}

function StatusBadge({ status }) {
  if (status === 'completed') {
    return <span className="time-log-status completed">Completed</span>;
  }
  return <span className="time-log-status in-progress">In Progress</span>;
}

export default function TimeLogs() {
  const [logs, setLogs] = useState([]);
  const [logPage, setLogPage] = useState(1);
  const [logPagination, setLogPagination] = useState(null);
  const [loadingMoreLogs, setLoadingMoreLogs] = useState(false);
  const [summary, setSummary] = useState(EMPTY_SUMMARY);
  const [today, setToday] = useState({
    date: getDateInTimeZone(),
    log: null,
    active_session: null,
    profile_configured: false
  });
  const [filters, setFilters] = useState({ from: '', to: '' });
  const [timeInForm, setTimeInForm] = useState({
    log_date: getDateInTimeZone(),
    time_in: getTimeInTimeZone(),
    break_minutes: 60
  });
  const [timeOutValue, setTimeOutValue] = useState(getTimeInTimeZone());
  const [now, setNow] = useState(new Date());
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [editLog, setEditLog] = useState(null);
  const [editForm, setEditForm] = useState({
    log_date: '',
    time_in: '',
    time_out: '',
    break_minutes: 60
  });
  const [editError, setEditError] = useState('');

  useEffect(() => {
    const interval = setInterval(() => setNow(new Date()), 1000);
    return () => clearInterval(interval);
  }, []);

  const loadData = useCallback(async (
    activeFilters = { from: '', to: '' },
    targetPage = 1,
    append = false
  ) => {
    if (append) {
      setLoadingMoreLogs(true);
    } else {
      setLoading(true);
    }
    setError('');

    try {
      const params = new URLSearchParams();
      if (activeFilters.from) params.set('from', activeFilters.from);
      if (activeFilters.to) params.set('to', activeFilters.to);
      params.set('page', String(targetPage));
      params.set('limit', '50');
      const query = params.toString();

      const [logsRes, todayRes, summaryRes] = await Promise.all([
        apiRequest(`/logs?${query}`, { method: 'GET' }),
        apiRequest('/logs/today', { method: 'GET' }),
        apiRequest('/logs/summary', { method: 'GET' })
      ]);

      const incoming = logsRes.data?.logs || [];
      setLogs((previous) => (append ? [...previous, ...incoming] : incoming));
      setLogPage(targetPage);
      setLogPagination(logsRes.data?.pagination || null);
      setToday(todayRes.data || {});
      setSummary(summaryRes.data || EMPTY_SUMMARY);
    } catch (err) {
      setError(err.message || 'Unable to load time logs.');
    } finally {
      setLoading(false);
      setLoadingMoreLogs(false);
    }
  }, []);

  const loadMoreLogs = () => loadData(filters, logPage + 1, true);

  useEffect(() => {
    loadData({ from: '', to: '' });
  }, [loadData]);

  const activeSession = today?.active_session;
  const activeSessionIsToday = activeSession && activeSession.log_date === today?.date;
  const staleSession = activeSession && !activeSessionIsToday;
  const todayLog = today?.log;
  const profileConfigured = Boolean(today?.profile_configured || summary.profile_configured);

  const filteredLabel = useMemo(() => {
    if (filters.from && filters.to) return `${formatDate(filters.from)} – ${formatDate(filters.to)}`;
    if (filters.from) return `From ${formatDate(filters.from)}`;
    if (filters.to) return `Through ${formatDate(filters.to)}`;
    return 'All recorded logs';
  }, [filters]);

  const handleApplyFilters = (event) => {
    event.preventDefault();
    setSuccess('');
    loadData(filters, 1);
  };

  const handleClearFilters = () => {
    const cleared = { from: '', to: '' };
    setFilters(cleared);
    setSuccess('');
    loadData(cleared, 1);
  };

  const handleTimeIn = async (event) => {
    event.preventDefault();
    setError('');
    setSuccess('');

    if (!profileConfigured) {
      setError('Configure your OJT profile before logging training hours.');
      return;
    }

    if (!timeInForm.log_date) {
      setError('Please select the training date.');
      return;
    }

    if (!timeInForm.time_in) {
      setError('Please enter your Time In.');
      return;
    }

    setSaving(true);
    try {
      const res = await apiRequest('/logs/time-in', {
        method: 'POST',
        body: JSON.stringify({
          log_date: timeInForm.log_date,
          time_in: timeInForm.time_in,
          break_minutes: Number(timeInForm.break_minutes)
        })
      });
      setSuccess(res.message || 'Time In recorded successfully.');
      setTimeOutValue(getTimeInTimeZone());
      await loadData(filters, 1);
    } catch (err) {
      if (err.status === 409) {
        await loadData(filters, 1);
      }
      setError(err.message || 'Unable to record Time In.');
    } finally {
      setSaving(false);
    }
  };

  const handleTimeOut = async () => {
    if (!todayLog) return;
    setError('');
    setSuccess('');

    if (!timeOutValue) {
      setError('Please enter your Time Out.');
      return;
    }

    setSaving(true);
    try {
      const res = await apiRequest(`/logs/${todayLog.log_id}/time-out`, {
        method: 'PUT',
        body: JSON.stringify({ time_out: timeOutValue })
      });
      setSuccess(res.message || 'Time Out recorded successfully.');
      await loadData(filters, 1);
    } catch (err) {
      setError(err.message || 'Unable to record Time Out.');
    } finally {
      setSaving(false);
    }
  };

  const openEdit = (log) => {
    setEditError('');
    setEditLog(log);
    setEditForm({
      log_date: log.log_date,
      time_in: log.time_in,
      time_out: log.time_out || '',
      break_minutes: log.break_minutes
    });
  };

  const closeEdit = () => {
    setEditLog(null);
    setEditError('');
  };

  const handleEditSave = async (event) => {
    event.preventDefault();
    setEditError('');

    if (!editLog) return;
    if (!editForm.log_date || !editForm.time_in) {
      setEditError('Date and Time In are required.');
      return;
    }

    if (editLog.status === 'completed' && !editForm.time_out) {
      setEditError('A completed log must keep a Time Out.');
      return;
    }

    setSaving(true);
    try {
      const res = await apiRequest(`/logs/${editLog.log_id}`, {
        method: 'PUT',
        body: JSON.stringify({
          log_date: editForm.log_date,
          time_in: editForm.time_in,
          time_out: editForm.time_out || null,
          break_minutes: Number(editForm.break_minutes)
        })
      });
      setSuccess(res.message || 'Time log updated successfully.');
      closeEdit();
      await loadData(filters, 1);
    } catch (err) {
      setEditError(err.message || 'Unable to update the time log.');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (log) => {
    const confirmed = window.confirm(
      `Delete your time log for ${formatDate(log.log_date)}? This cannot be undone.`
    );
    if (!confirmed) return;

    setError('');
    setSuccess('');
    setSaving(true);
    try {
      const res = await apiRequest(`/logs/${log.log_id}`, { method: 'DELETE' });
      setSuccess(res.message || 'Time log deleted successfully.');
      if (editLog?.log_id === log.log_id) closeEdit();
      await loadData(filters, 1);
    } catch (err) {
      setError(err.message || 'Unable to delete the time log.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <main className="dashboard-container">
      <section className="time-log-layout">
        <div className="bento-card bento-hero">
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
                  <circle cx="12" cy="12" r="10" />
                  <polyline points="12 6 12 12 16 14" />
                </svg>
                <span>Daily Time Workspace</span>
              </div>
              <h1>Track Every Training Hour</h1>
              <p>
                Clock in, clock out, and keep your rendered hours accurate. Your completion
                forecast updates as soon as a shift is completed.
              </p>
            </div>
            <Link
              to="/dashboard"
              className="btn"
              style={{
                background: 'rgba(255, 255, 255, 0.16)',
                color: '#FFFFFF',
                border: '1px solid rgba(255, 255, 255, 0.28)',
                minHeight: '42px',
                padding: '0.55rem 1.1rem',
                fontSize: '0.86rem'
              }}
            >
              Back to Dashboard
            </Link>
          </div>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            <span>{error}</span>
          </div>
        )}

        {success && (
          <div className="alert alert-success" role="status">
            <span>{success}</span>
          </div>
        )}

        {!loading && !profileConfigured && (
          <div className="alert alert-warning time-log-warning" role="status">
            <div>
              <strong>OJT setup required.</strong> Configure your host company, required hours,
              start date, and working days before recording training time.
            </div>
            <Link to="/dashboard" className="btn btn-accent">
              Configure OJT Details
            </Link>
          </div>
        )}

        {staleSession && (
          <div className="alert alert-warning time-log-warning" role="status">
            <div>
              <strong>Unfinished session for {formatDate(staleSession.log_date)}.</strong> Complete
              or delete that session before starting a new one.
            </div>
            <button type="button" className="btn btn-accent" onClick={() => openEdit(staleSession)}>
              Complete Session
            </button>
          </div>
        )}

        <div className="time-log-summary">
          <div className="bento-card">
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
              {profileConfigured ? `${summary.rendered_hours}h` : '—'}
            </div>
            <div className="stat-subtext">Logged and completed shifts</div>
          </div>

          <div className="bento-card">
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
              {profileConfigured ? `${summary.remaining_hours}h` : '—'}
            </div>
            <div className="stat-subtext">Balance to complete</div>
          </div>

          <div className="bento-card">
            <div className="kpi-header">
              <span className="stat-label">Completion</span>
              <div className="kpi-icon-box kpi-icon-teal" aria-hidden="true">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                  <circle cx="12" cy="12" r="10" />
                  <polyline points="12 6 12 12 16 14" />
                </svg>
              </div>
            </div>
            <div className="stat-value">
              {profileConfigured ? `${summary.completion_percentage}%` : '—'}
            </div>
            <div className="stat-subtext">{summary.completed_days} completed day(s)</div>
          </div>

          <div className="bento-card">
            <div className="kpi-header">
              <span className="stat-label">Estimated Completion</span>
              <div className="kpi-icon-box kpi-icon-slate" aria-hidden="true">
                <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2">
                  <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
                  <line x1="16" y1="2" x2="16" y2="6" />
                  <line x1="8" y1="2" x2="8" y2="6" />
                  <line x1="3" y1="10" x2="21" y2="10" />
                </svg>
              </div>
            </div>
            <div className="stat-value" style={{ fontSize: '1.35rem' }}>
              {profileConfigured
                ? summary.estimated_completion_date
                  ? formatDate(summary.estimated_completion_date)
                  : 'Set schedule'
                : 'Pending setup'}
            </div>
            <div className="stat-subtext">
              {summary.average_daily_hours > 0
                ? `Based on ${summary.average_daily_hours}h average/day`
                : 'Based on your weekly schedule'}
            </div>
          </div>
        </div>

        <div className="bento-card time-log-clock">
          <div>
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
              <span className="stat-label">{formatDay(today.date)} · {formatDate(today.date)}</span>
            </div>

            {loading ? (
              <p className="time-log-muted">Loading today&apos;s attendance...</p>
            ) : !profileConfigured ? (
              <p className="time-log-muted">
                Configure your OJT placement to unlock the time clock.
              </p>
            ) : todayLog ? (
              <div>
                <div className="time-log-today-grid">
                  <div className="info-item">
                    <span className="info-key">Time In</span>
                    <span className="info-val">{todayLog.time_in}</span>
                  </div>
                  <div className="info-item">
                    <span className="info-key">Time Out</span>
                    <span className="info-val">{todayLog.time_out || '—'}</span>
                  </div>
                  <div className="info-item">
                    <span className="info-key">Break</span>
                    <span className="info-val">{todayLog.break_minutes} min</span>
                  </div>
                  <div className="info-item">
                    <span className="info-key">Rendered</span>
                    <span className="info-val">{todayLog.hours_rendered}h</span>
                  </div>
                  <div className="info-item">
                    <span className="info-key">Status</span>
                    <span className="info-val">
                      <StatusBadge status={todayLog.status} />
                    </span>
                  </div>
                </div>

                {todayLog.status === 'in_progress' && (
                  <div className="time-log-active-box">
                    <div>
                      <span className="stat-label">Active session</span>
                      <div className="time-log-timer">{formatElapsed(todayLog.time_in, now)}</div>
                    </div>
                    <div className="time-log-timeout-row">
                      <div className="form-group" style={{ marginBottom: 0 }}>
                        <label className="form-label" htmlFor="time_out">
                          Time Out
                        </label>
                        <input
                          id="time_out"
                          type="time"
                          className="form-input"
                          value={timeOutValue}
                          onChange={(event) => setTimeOutValue(event.target.value)}
                        />
                      </div>
                      <button
                        type="button"
                        className="btn btn-secondary"
                        onClick={handleTimeOut}
                        disabled={saving}
                      >
                        {saving ? 'Recording...' : 'Time Out'}
                      </button>
                    </div>
                  </div>
                )}

                <div className="time-log-actions" style={{ marginTop: '1rem' }}>
                  <button type="button" className="btn btn-ghost" onClick={() => openEdit(todayLog)}>
                    Edit Log
                  </button>
                  <button
                    type="button"
                    className="btn btn-ghost"
                    onClick={() => handleDelete(todayLog)}
                    disabled={saving}
                  >
                    Delete Log
                  </button>
                </div>
              </div>
            ) : staleSession ? (
              <p className="time-log-muted">
                Complete your unfinished session for {formatDate(staleSession.log_date)} before
                starting today&apos;s attendance.
              </p>
            ) : (
              <form onSubmit={handleTimeIn}>
                <div className="time-log-form-grid">
                  <div className="form-group">
                    <label className="form-label" htmlFor="log_date">
                      Training Date
                    </label>
                    <input
                      id="log_date"
                      type="date"
                      className="form-input"
                      value={timeInForm.log_date}
                      max={today.date}
                      onChange={(event) =>
                        setTimeInForm((prev) => ({ ...prev, log_date: event.target.value }))
                      }
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="time_in">
                      Time In
                    </label>
                    <input
                      id="time_in"
                      type="time"
                      className="form-input"
                      value={timeInForm.time_in}
                      onChange={(event) =>
                        setTimeInForm((prev) => ({ ...prev, time_in: event.target.value }))
                      }
                      required
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="break_minutes">
                      Break (minutes)
                    </label>
                    <input
                      id="break_minutes"
                      type="number"
                      className="form-input"
                      min="0"
                      max="480"
                      step="1"
                      value={timeInForm.break_minutes}
                      onChange={(event) =>
                        setTimeInForm((prev) => ({ ...prev, break_minutes: event.target.value }))
                      }
                      required
                    />
                  </div>
                </div>
                <div className="time-log-form-actions">
                  <button type="submit" className="btn btn-primary" disabled={saving}>
                    {saving ? 'Recording Time In...' : 'Time In'}
                  </button>
                  <button
                    type="button"
                    className="btn btn-ghost"
                    onClick={() =>
                      setTimeInForm((prev) => ({ ...prev, time_in: getTimeInTimeZone() }))
                    }
                  >
                    Use Current Time
                  </button>
                </div>
              </form>
            )}
          </div>

          <aside className="time-log-side">
            <div className="time-log-side-title">Quick Guide</div>
            <ul className="time-log-guide">
              <li>Time Out must be later than Time In on the same date.</li>
              <li>Break minutes are deducted automatically from the shift.</li>
              <li>Only completed logs count toward rendered hours.</li>
              <li>One log is allowed per training date.</li>
            </ul>
          </aside>
        </div>

        <div className="bento-card">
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
                <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
                <line x1="16" y1="2" x2="16" y2="6" />
                <line x1="8" y1="2" x2="8" y2="6" />
                <line x1="3" y1="10" x2="21" y2="10" />
              </svg>
              <h2>Attendance History</h2>
            </div>
            <span className="stat-label">{filteredLabel}</span>
          </div>

          <form className="time-log-filter" onSubmit={handleApplyFilters}>
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label className="form-label" htmlFor="filter_from">
                From
              </label>
              <input
                id="filter_from"
                type="date"
                className="form-input"
                value={filters.from}
                onChange={(event) => setFilters((prev) => ({ ...prev, from: event.target.value }))}
              />
            </div>
            <div className="form-group" style={{ marginBottom: 0 }}>
              <label className="form-label" htmlFor="filter_to">
                To
              </label>
              <input
                id="filter_to"
                type="date"
                className="form-input"
                value={filters.to}
                onChange={(event) => setFilters((prev) => ({ ...prev, to: event.target.value }))}
              />
            </div>
            <div className="time-log-filter-actions">
              <button type="submit" className="btn btn-secondary" disabled={loading}>
                Apply Filter
              </button>
              <button type="button" className="btn btn-ghost" onClick={handleClearFilters}>
                Clear
              </button>
            </div>
          </form>

          {loading ? (
            <p className="time-log-muted">Loading attendance history...</p>
          ) : logs.length === 0 ? (
            <div className="time-log-empty">
              <div className="time-log-empty-title">No time logs yet</div>
              <p>Clock in above to record your first training shift.</p>
            </div>
          ) : (
            <div className="time-log-table-wrap">
              <table className="time-log-table">
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Time In</th>
                    <th>Time Out</th>
                    <th>Break</th>
                    <th>Rendered</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {logs.map((log) => (
                    <tr key={log.log_id}>
                      <td>
                        <div className="time-log-date">{formatDate(log.log_date)}</div>
                        <div className="time-log-day">{formatDay(log.log_date)}</div>
                      </td>
                      <td>{log.time_in}</td>
                      <td>{log.time_out || '—'}</td>
                      <td>{log.break_minutes} min</td>
                      <td>
                        <strong>{log.hours_rendered}h</strong>
                      </td>
                      <td>
                        <StatusBadge status={log.status} />
                      </td>
                      <td>
                        <div className="time-log-actions">
                          {log.status === 'in_progress' && (
                            <button
                              type="button"
                              className="btn btn-ghost"
                              onClick={() => openEdit(log)}
                            >
                              Complete
                            </button>
                          )}
                          <button
                            type="button"
                            className="btn btn-ghost"
                            onClick={() => openEdit(log)}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="btn btn-ghost"
                            onClick={() => handleDelete(log)}
                            disabled={saving}
                          >
                            Delete
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {!loading && logs.length > 0 && logPagination?.has_more && (
            <div style={{ marginTop: '0.8rem', textAlign: 'center' }}>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={loadMoreLogs}
                disabled={loadingMoreLogs}
              >
                {loadingMoreLogs ? 'Loading...' : 'Load More Logs'}
              </button>
            </div>
          )}
        </div>
      </section>

      {editLog && (
        <div
          className="modal-backdrop"
          role="dialog"
          aria-modal="true"
          aria-labelledby="edit-log-title"
        >
          <div className="modal-card">
            <h2 id="edit-log-title" style={{ color: '#134E4A', fontWeight: 800, marginBottom: '0.35rem' }}>
              Edit Time Log
            </h2>
            <p className="time-log-muted" style={{ marginBottom: '1rem' }}>
              Update the date, times, or break. Rendered hours are recalculated automatically.
            </p>

            {editError && (
              <div className="alert alert-error" role="alert">
                <span>{editError}</span>
              </div>
            )}

            <form onSubmit={handleEditSave}>
              <div className="form-group">
                <label className="form-label" htmlFor="edit_log_date">
                  Training Date
                </label>
                <input
                  id="edit_log_date"
                  type="date"
                  className="form-input"
                  value={editForm.log_date}
                  max={today.date}
                  onChange={(event) =>
                    setEditForm((prev) => ({ ...prev, log_date: event.target.value }))
                  }
                  required
                />
              </div>

              <div className="form-grid-2">
                <div className="form-group">
                  <label className="form-label" htmlFor="edit_time_in">
                    Time In
                  </label>
                  <input
                    id="edit_time_in"
                    type="time"
                    className="form-input"
                    value={editForm.time_in}
                    onChange={(event) =>
                      setEditForm((prev) => ({ ...prev, time_in: event.target.value }))
                    }
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label" htmlFor="edit_time_out">
                    Time Out {editLog.status === 'completed' ? '*' : '(optional)'}
                  </label>
                  <input
                    id="edit_time_out"
                    type="time"
                    className="form-input"
                    value={editForm.time_out}
                    onChange={(event) =>
                      setEditForm((prev) => ({ ...prev, time_out: event.target.value }))
                    }
                    required={editLog.status === 'completed'}
                  />
                </div>
              </div>

              <div className="form-group">
                <label className="form-label" htmlFor="edit_break_minutes">
                  Break (minutes)
                </label>
                <input
                  id="edit_break_minutes"
                  type="number"
                  className="form-input"
                  min="0"
                  max="480"
                  step="1"
                  value={editForm.break_minutes}
                  onChange={(event) =>
                    setEditForm((prev) => ({ ...prev, break_minutes: event.target.value }))
                  }
                  required
                />
              </div>

              <div className="modal-actions" style={{ justifyContent: 'space-between' }}>
                <button
                  type="button"
                  className="btn btn-ghost"
                  onClick={() => handleDelete(editLog)}
                  disabled={saving}
                >
                  Delete Log
                </button>
                <div style={{ display: 'flex', gap: '0.75rem' }}>
                  <button type="button" className="btn btn-ghost" onClick={closeEdit} disabled={saving}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-secondary" disabled={saving}>
                    {saving ? 'Saving...' : 'Save Changes'}
                  </button>
                </div>
              </div>
            </form>
          </div>
        </div>
      )}
    </main>
  );
}

import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest, downloadFile } from '../api';

const EMPTY_WEEKS_MESSAGE = 'No completed time logs or journal entries for this week.';

function toDate(value) {
  if (!value) return null;
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime()) ? null : date;
}

function formatShortDate(value) {
  const date = toDate(value);
  if (!date) return value || '—';
  return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric' });
}

function formatLongDate(value) {
  const date = toDate(value);
  if (!date) return value || '—';
  return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
}

function weekLabel(week) {
  return `Week ${week.week_number} · ${formatShortDate(week.week_start)} – ${formatShortDate(
    week.week_end
  )}`;
}

function displayValue(value, suffix = '') {
  if (value === null || value === undefined || value === '') return '—';
  return `${value}${suffix}`;
}

export default function Reports() {
  const [weeks, setWeeks] = useState([]);
  const [selectedWeek, setSelectedWeek] = useState('');
  const [detail, setDetail] = useState(null);
  const [summary, setSummary] = useState('');
  const [loadingWeeks, setLoadingWeeks] = useState(true);
  const [loadingDetail, setLoadingDetail] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [profileMissing, setProfileMissing] = useState(false);
  const [aiPending, setAiPending] = useState(false);
  const [saving, setSaving] = useState(false);
  const [downloadPending, setDownloadPending] = useState(false);
  const [aiDraftNotice, setAiDraftNotice] = useState(false);

  const loadWeeks = useCallback(async (preferredWeek) => {
    setLoadingWeeks(true);
    setError('');
    setProfileMissing(false);

    try {
      const res = await apiRequest('/reports/weeks', { method: 'GET' });
      const fetchedWeeks = res.data?.weeks || [];
      const currentWeekStart = res.data?.current_week_start || '';
      setWeeks(fetchedWeeks);

      if (fetchedWeeks.length === 0) {
        setSelectedWeek('');
        setDetail(null);
        setSummary('');
        return;
      }

      const preferredExists =
        preferredWeek && fetchedWeeks.some((week) => week.week_start === preferredWeek);
      const currentWeek = fetchedWeeks.find((week) => week.week_start === currentWeekStart);
      const newestWithHours = [...fetchedWeeks].reverse().find((week) => week.total_minutes > 0);
      const newestWeek = fetchedWeeks[fetchedWeeks.length - 1];
      const nextWeek = preferredExists
        ? preferredWeek
        : currentWeek?.week_start || newestWithHours?.week_start || newestWeek.week_start;

      setSelectedWeek((previous) => (previous === nextWeek ? previous : nextWeek));
    } catch (err) {
      const message = err.message || 'Unable to load weekly report weeks.';
      setWeeks([]);
      setSelectedWeek('');
      setDetail(null);
      setSummary('');
      setProfileMissing(/ojt profile/i.test(message));
      setError(message);
    } finally {
      setLoadingWeeks(false);
    }
  }, []);

  useEffect(() => {
    loadWeeks();
  }, [loadWeeks]);

  useEffect(() => {
    if (!selectedWeek) return undefined;
    let cancelled = false;

    (async () => {
      setLoadingDetail(true);
      setError('');
      setSuccess('');

      try {
        const res = await apiRequest(
          `/reports/weekly?week_start=${encodeURIComponent(selectedWeek)}`,
          { method: 'GET' }
        );
        if (cancelled) return;
        setDetail(res.data);
        setSummary(res.data?.saved_report?.summary || '');
        setAiDraftNotice(false);
      } catch (err) {
        if (!cancelled) {
          setDetail(null);
          setSummary('');
          setError(err.message || 'Unable to load this weekly report.');
        }
      } finally {
        if (!cancelled) setLoadingDetail(false);
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [selectedWeek]);

  const handleSummarize = async () => {
    if (!selectedWeek) return;
    setAiPending(true);
    setError('');
    setSuccess('');

    try {
      const res = await apiRequest('/reports/weekly/summarize', {
        method: 'POST',
        body: JSON.stringify({ week_start: selectedWeek })
      });
      if (res.data?.source_revision !== detail?.source_revision) throw new Error("Source records changed. Refresh sources and review before generating again.");
      setSummary(res.data?.draft || '');
      setAiDraftNotice(true);
    } catch (err) {
      setError(err.message || 'Unable to generate an AI weekly summary right now.');
    } finally {
      setAiPending(false);
    }
  };

  const handleSave = async () => {
    if (!selectedWeek) return;
    const trimmed = summary.trim();

    if (!trimmed) {
      setError('Write a summary before saving the weekly report.');
      return;
    }

    setSaving(true);
    setError('');
    setSuccess('');

    try {
      const existingReportId = detail?.saved_report?.report_id;
      const res = existingReportId
        ? await apiRequest(`/reports/weekly/${existingReportId}`, {
            method: 'PUT',
            body: JSON.stringify({ summary: trimmed, source_revision: detail?.source_revision })
          })
        : await apiRequest('/reports/weekly', {
            method: 'POST',
            body: JSON.stringify({ week_start: selectedWeek, summary: trimmed, source_revision: detail?.source_revision })
          });

      const savedReport = res.data?.report;
      setDetail((previous) => (previous ? { ...previous, saved_report: savedReport, stale: false } : previous));
      setSummary(savedReport?.summary || trimmed);
      setAiDraftNotice(false);
      setSuccess('Weekly report saved.');
      await loadWeeks(selectedWeek);
    } catch (err) {
      setError(err.message || 'Unable to save the weekly report.');
    } finally {
      setSaving(false);
    }
  };

  const refreshSources = async () => {
    if (!selectedWeek) return;
    setLoadingDetail(true);
    try {
      const res = await apiRequest('/reports/weekly?week_start=' + encodeURIComponent(selectedWeek));
      setDetail(res.data); setSuccess('Sources refreshed. Review your existing draft before saving.'); setError('');
    } catch (err) { setError(err.message); } finally { setLoadingDetail(false); }
  };
  const handleDownload = async () => {
    const reportId = detail?.saved_report?.report_id;
    if (!reportId) {
      setError('Save the summary before downloading the PDF.');
      return;
    }

    setDownloadPending(true);
    setError('');
    setSuccess('');

    try {
      await downloadFile(
        `/reports/weekly/${reportId}/pdf`,
        `InternLog-Weekly-Report-${selectedWeek}.pdf`
      );
      setSuccess('Weekly report PDF downloaded.');
    } catch (err) {
      setError(err.message || 'Unable to download the weekly report PDF.');
    } finally {
      setDownloadPending(false);
    }
  };

  const savedReport = detail?.saved_report || null;
  const dailyRows = detail?.daily_rows || [];
  const journalExcerpts = detail?.journal_excerpts || [];
  const hasWeekData = dailyRows.length > 0 || journalExcerpts.length > 0;

  return (
    <main className="dashboard-container">
      <section className="bento-card bento-hero">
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
                <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" />
                <polyline points="14 2 14 8 20 8" />
                <line x1="16" y1="13" x2="8" y2="13" />
                <line x1="16" y1="17" x2="8" y2="17" />
              </svg>
              <span>Weekly Report Workspace</span>
            </div>
            <h1>Weekly OJT Reports</h1>
            <p>
              Review each week of rendered hours and journal notes, generate an editable AI
              summary, then save the report and export it as a PDF.
            </p>
          </div>
          <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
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
      </section>

      {error && (
        <div className="alert alert-error" role="alert">
          <span>{error}</span>
          {profileMissing && (
            <>
              {' '}
              <Link to="/profile" className="btn btn-ghost" style={{ minHeight: '32px' }}>
                Configure OJT Profile
              </Link>
            </>
          )}
        </div>
      )}

      {success && (
        <div className="alert alert-success" role="status">
          <span>{success}</span>
        </div>
      )}

      {loadingWeeks ? (
        <section className="bento-card">
          <p>Loading weekly reports...</p>
        </section>
      ) : weeks.length === 0 ? (
        <section className="bento-card">
          <h2 style={{ marginTop: 0 }}>No reportable weeks yet</h2>
          <p>
            Weekly reports become available once your OJT profile is configured and your OJT
            period has started.
          </p>
          <Link to="/profile" className="btn btn-primary">
            Configure OJT Profile
          </Link>
        </section>
      ) : (
        <>
          <div className="reports-layout">
            <section className="bento-card">
              <div className="panel-header">
                <div className="panel-title-wrap">
                  <h2 className="panel-title">Report Week</h2>
                </div>
              </div>

              <div className="form-group reports-week-field">
                <label className="form-label" htmlFor="report-week">
                  Select week
                </label>
                <select
                  id="report-week"
                  className="form-input"
                  value={selectedWeek} disabled={loadingDetail || saving || aiPending || downloadPending}
                  onChange={(event) => setSelectedWeek(event.target.value)}
                >
                  {weeks.map((week) => (
                    <option key={week.week_start} value={week.week_start}>
                      {weekLabel(week)}
                    </option>
                  ))}
                </select>
              </div>

              {detail && (
                <>
                  <p className="field-hint">
                    {formatLongDate(detail.week_start)} – {formatLongDate(detail.week_end)} · Week{' '}
                    {detail.week_number}
                  </p>
                  <div className="reports-stat-row">
                    <div className="reports-stat">
                      <span className="reports-stat-label">Rendered hours</span>
                      <strong>{detail.total_hours}</strong>
                    </div>
                    <div className="reports-stat">
                      <span className="reports-stat-label">Saved report</span>
                      <strong>{savedReport ? 'Yes' : 'No'}</strong>
                    </div>
                    <div className="reports-stat">
                      <span className="reports-stat-label">Logged days</span>
                      <strong>{dailyRows.length}</strong>
                    </div>
                  </div>
                </>
              )}

              {loadingDetail && <p className="field-hint">Loading week details...</p>}
            </section>

            <section className="bento-card">
              <div className="panel-header">
                <div className="panel-title-wrap">
                  <h2 className="panel-title">Weekly Summary</h2>
                </div>
              </div>

              {aiDraftNotice && (
                <p className="journal-ai-draft-note" role="status">
                  AI draft — review and edit before saving. Nothing is saved yet.
                </p>
              )}

              <div className="form-group">
                <label className="form-label" htmlFor="weekly-summary">
                  Summary
                </label>
                <textarea
                  id="weekly-summary"
                  className="form-textarea"
                  rows={9}
                  maxLength={5000}
                  value={summary}
                  placeholder="Summarize the week: what you worked on, what you learned, and what you delivered."
                  onChange={(event) => setSummary(event.target.value)}
                  disabled={loadingDetail || saving || aiPending}
                />
              </div>

              <div className="reports-actions">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={handleSummarize}
                  disabled={aiPending || saving || loadingDetail}
                >
                  {aiPending ? 'Generating AI Summary...' : 'Generate AI Summary'}
                </button>
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={handleSave}
                  disabled={saving || aiPending || loadingDetail}
                >
                  {saving ? 'Saving...' : 'Save Summary'}
                </button>
                <button
                  type="button"
                  className="btn btn-accent"
                  onClick={handleDownload}
                  disabled={!savedReport || detail?.stale || downloadPending || loadingDetail || saving || aiPending}
                >
                  {downloadPending ? 'Preparing PDF...' : 'Download PDF'}
                </button>
              </div>

              {detail?.stale && <p role="alert">Saved report needs review. Refresh sources and save again before exporting.</p>}
              <button type="button" className="btn btn-secondary" onClick={refreshSources} disabled={loadingDetail || saving || aiPending || downloadPending}>Refresh sources (keep draft)</button>
              {!savedReport && (
                <p className="field-hint">Save the summary before downloading the PDF.</p>
              )}
            </section>
          </div>

          <section className="bento-card">
            <div className="panel-header">
              <div className="panel-title-wrap">
                <h2 className="panel-title">Daily Logs</h2>
              </div>
            </div>

            {loadingDetail ? (
              <p className="field-hint">Loading daily logs...</p>
            ) : !hasWeekData ? (
              <p>{EMPTY_WEEKS_MESSAGE}</p>
            ) : dailyRows.length === 0 ? (
              <p>{EMPTY_WEEKS_MESSAGE}</p>
            ) : (
              <div className="time-log-table-wrap">
                <table className="time-log-table">
                  <thead>
                    <tr>
                      <th>Date</th>
                      <th>Day</th>
                      <th>Time In</th>
                      <th>Time Out</th>
                      <th>Break</th>
                      <th>Hours</th>
                    </tr>
                  </thead>
                  <tbody>
                    {dailyRows.map((row) => (
                      <tr key={row.date}>
                        <td>{formatLongDate(row.date)}</td>
                        <td>{row.day}</td>
                        <td>{displayValue(row.time_in)}</td>
                        <td>{displayValue(row.time_out)}</td>
                        <td>{displayValue(row.break_minutes, ' min')}</td>
                        <td>{displayValue(row.hours)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          <section className="bento-card">
            <div className="panel-header">
              <div className="panel-title-wrap">
                <h2 className="panel-title">Daily Journal Excerpts</h2>
              </div>
            </div>

            {loadingDetail ? (
              <p className="field-hint">Loading journal excerpts...</p>
            ) : journalExcerpts.length === 0 ? (
              <p>No journal entries for this week.</p>
            ) : (
              <ul className="reports-excerpt-list">
                {journalExcerpts.map((entry) => (
                  <li key={entry.journal_id} className="reports-excerpt">
                    <span className="reports-excerpt-date">
                      {formatLongDate(entry.entry_date)}
                      {entry.ai_assisted ? ' · AI-assisted' : ''}
                    </span>
                    <p>{entry.excerpt}</p>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </>
      )}
    </main>
  );
}

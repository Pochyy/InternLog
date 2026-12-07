import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiRequest } from '../api';
import { getDateInTimeZone } from '../time';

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

function excerpt(text, maxLength = 180) {
  const normalized = String(text || '').replace(/\s+/g, ' ').trim();
  if (normalized.length <= maxLength) return normalized;
  return `${normalized.slice(0, maxLength).trim()}…`;
}

const EMPTY_FORM = {
  entry_date: getDateInTimeZone(),
  raw_notes: '',
  skills_learned: '',
  challenges_encountered: '',
  polished_content: '',
  ai_assisted: false
};

export default function Journals() {
  const [journals, setJournals] = useState([]);
  const [journalPage, setJournalPage] = useState(1);
  const [journalPagination, setJournalPagination] = useState(null);
  const [loadingMoreJournals, setLoadingMoreJournals] = useState(false);
  const [filters, setFilters] = useState({ q: '', from: '', to: '' });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [editorOpen, setEditorOpen] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);
  const [editorError, setEditorError] = useState('');
  const [saving, setSaving] = useState(false);
  const [aiLoading, setAiLoading] = useState(false);
  const [aiError, setAiError] = useState('');
  const [aiDraft, setAiDraft] = useState(false);

  const loadJournals = useCallback(async (
    activeFilters = { q: '', from: '', to: '' },
    targetPage = 1,
    append = false
  ) => {
    if (append) {
      setLoadingMoreJournals(true);
    } else {
      setLoading(true);
    }
    setError('');

    try {
      const params = new URLSearchParams();
      if (activeFilters.q.trim()) params.set('q', activeFilters.q.trim());
      if (activeFilters.from) params.set('from', activeFilters.from);
      if (activeFilters.to) params.set('to', activeFilters.to);
      params.set('page', String(targetPage));
      params.set('limit', '50');
      const query = params.toString();

      const res = await apiRequest(`/journals?${query}`, { method: 'GET' });
      const incoming = res.data?.journals || [];
      setJournals((previous) => (append ? [...previous, ...incoming] : incoming));
      setJournalPage(targetPage);
      setJournalPagination(res.data?.pagination || null);
    } catch (err) {
      setError(err.message || 'Unable to load journal entries.');
    } finally {
      setLoading(false);
      setLoadingMoreJournals(false);
    }
  }, []);

  const loadMoreJournals = () => loadJournals(filters, journalPage + 1, true);

  useEffect(() => {
    loadJournals({ q: '', from: '', to: '' });
  }, [loadJournals]);

  const openNew = () => {
    setEditingId(null);
    setForm({ ...EMPTY_FORM, entry_date: getDateInTimeZone() });
    setEditorError('');
    setAiError('');
    setAiDraft(false);
    setSuccess('');
    setEditorOpen(true);
  };

  const openEdit = (journal) => {
    setEditingId(journal.journal_id);
    setForm({
      entry_date: journal.entry_date,
      raw_notes: journal.raw_notes || '',
      skills_learned: journal.skills_learned || '',
      challenges_encountered: journal.challenges_encountered || '',
      polished_content: journal.polished_content || '',
      ai_assisted: Boolean(journal.ai_assisted)
    });
    setEditorError('');
    setAiError('');
    setAiDraft(false);
    setSuccess('');
    setEditorOpen(true);
  };

  const closeEditor = () => {
    setEditorOpen(false);
    setEditingId(null);
    setEditorError('');
    setAiError('');
    setAiDraft(false);
  };

  const handleSearch = (event) => {
    event.preventDefault();
    setSuccess('');
    loadJournals(filters, 1);
  };

  const handleClearFilters = () => {
    const cleared = { q: '', from: '', to: '' };
    setFilters(cleared);
    setSuccess('');
    loadJournals(cleared, 1);
  };

  const updateForm = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
  };

  const handleAiPolish = async () => {
    setAiError('');
    setEditorError('');
    setSuccess('');

    if (form.raw_notes.trim().length < 10) {
      setAiError('Write at least 10 characters of raw notes before asking AI to polish them.');
      return;
    }

    setAiLoading(true);
    try {
      const res = await apiRequest('/journals/ai-polish', {
        method: 'POST',
        body: JSON.stringify({
          entry_date: form.entry_date,
          raw_notes: form.raw_notes.trim(),
          skills_learned: form.skills_learned.trim(),
          challenges_encountered: form.challenges_encountered.trim()
        })
      });

      setForm((prev) => ({
        ...prev,
        polished_content: res.data?.draft || '',
        ai_assisted: true
      }));
      setAiDraft(true);
      setSuccess('AI draft generated. Review and edit it before saving.');
    } catch (err) {
      setAiError(err.message || 'Unable to generate an AI draft right now.');
    } finally {
      setAiLoading(false);
    }
  };

  const handleSave = async (event) => {
    event.preventDefault();
    setEditorError('');
    setSuccess('');

    if (!form.entry_date) {
      setEditorError('Please select the journal date.');
      return;
    }

    if (form.raw_notes.trim().length < 10) {
      setEditorError('Raw notes must be at least 10 characters long.');
      return;
    }

    setSaving(true);
    try {
      const payload = {
        entry_date: form.entry_date,
        raw_notes: form.raw_notes.trim(),
        skills_learned: form.skills_learned.trim(),
        challenges_encountered: form.challenges_encountered.trim(),
        polished_content: form.polished_content.trim(),
        ai_assisted: form.ai_assisted
      };

      const res = editingId
        ? await apiRequest(`/journals/${editingId}`, {
            method: 'PUT',
            body: JSON.stringify(payload)
          })
        : await apiRequest('/journals', {
            method: 'POST',
            body: JSON.stringify(payload)
          });

      setSuccess(res.message || 'Journal entry saved successfully.');
      closeEditor();
      await loadJournals(filters, 1);
    } catch (err) {
      setEditorError(err.message || 'Unable to save the journal entry.');
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async (journal) => {
    const confirmed = window.confirm(
      `Delete your journal entry for ${formatDate(journal.entry_date)}? This cannot be undone.`
    );
    if (!confirmed) return;

    setError('');
    setSuccess('');
    try {
      const res = await apiRequest(`/journals/${journal.journal_id}`, { method: 'DELETE' });
      setSuccess(res.message || 'Journal entry deleted successfully.');
      if (editingId === journal.journal_id) closeEditor();
      await loadJournals(filters, 1);
    } catch (err) {
      setError(err.message || 'Unable to delete the journal entry.');
    }
  };

  const hasFilters = Boolean(filters.q || filters.from || filters.to);

  return (
    <main className="dashboard-container">
      <section className="journal-layout">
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
                  <path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20" />
                  <path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z" />
                </svg>
                <span>Daily Journal Workspace</span>
              </div>
              <h1>Your OJT Journal</h1>
              <p>
                Capture what you worked on, what you learned, and what challenged you. Keep each
                entry clear enough to become part of your weekly report.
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
              <button type="button" className="btn btn-accent" onClick={openNew}>
                New Journal Entry
              </button>
            </div>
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

        <div className={`journal-workspace${editorOpen ? ' has-editor' : ''}`}>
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
                  <path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20" />
                  <path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z" />
                </svg>
                <h2>Journal Entries</h2>
              </div>
              <span className="stat-label">{journals.length} entr{journals.length === 1 ? 'y' : 'ies'}</span>
            </div>

            <form className="journal-toolbar" onSubmit={handleSearch}>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label className="form-label" htmlFor="journal_search">
                  Search
                </label>
                <input
                  id="journal_search"
                  type="search"
                  className="form-input"
                  placeholder="Search notes, skills, or challenges"
                  value={filters.q}
                  onChange={(event) =>
                    setFilters((prev) => ({ ...prev, q: event.target.value }))
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label className="form-label" htmlFor="journal_from">
                  From
                </label>
                <input
                  id="journal_from"
                  type="date"
                  className="form-input"
                  value={filters.from}
                  onChange={(event) =>
                    setFilters((prev) => ({ ...prev, from: event.target.value }))
                  }
                />
              </div>
              <div className="form-group" style={{ marginBottom: 0 }}>
                <label className="form-label" htmlFor="journal_to">
                  To
                </label>
                <input
                  id="journal_to"
                  type="date"
                  className="form-input"
                  value={filters.to}
                  onChange={(event) =>
                    setFilters((prev) => ({ ...prev, to: event.target.value }))
                  }
                />
              </div>
              <div className="journal-toolbar-actions">
                <button type="submit" className="btn btn-secondary" disabled={loading}>
                  Apply
                </button>
                {hasFilters && (
                  <button type="button" className="btn btn-ghost" onClick={handleClearFilters}>
                    Clear
                  </button>
                )}
              </div>
            </form>

            {loading ? (
              <p className="journal-muted">Loading journal entries...</p>
            ) : journals.length === 0 ? (
              <div className="journal-empty">
                <div className="journal-empty-title">
                  {hasFilters ? 'No entries match your filters' : 'No journal entries yet'}
                </div>
                <p>
                  {hasFilters
                    ? 'Try a different keyword or date range.'
                    : 'Write your first daily entry to start building your OJT record.'}
                </p>
                {!hasFilters && (
                  <button type="button" className="btn btn-secondary" onClick={openNew}>
                    Write Your First Entry
                  </button>
                )}
              </div>
            ) : (
              <div className="journal-list">
                {journals.map((journal) => (
                  <article key={journal.journal_id} className="journal-card">
                    <div className="journal-card-header">
                      <div>
                        <div className="journal-card-date">{formatDate(journal.entry_date)}</div>
                        <div className="journal-card-day">{formatDay(journal.entry_date)}</div>
                      </div>
                      <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                        {journal.ai_assisted && (
                          <span className="journal-badge-ai">AI Assisted</span>
                        )}
                        <span className="time-log-status completed">Saved</span>
                      </div>
                    </div>
                    <p className="journal-card-excerpt">
                      {excerpt(journal.polished_content || journal.raw_notes)}
                    </p>
                    {journal.skills_learned && (
                      <div className="journal-card-meta">
                        <strong>Skills:</strong> {journal.skills_learned}
                      </div>
                    )}
                    {journal.challenges_encountered && (
                      <div className="journal-card-meta">
                        <strong>Challenge:</strong> {journal.challenges_encountered}
                      </div>
                    )}
                    <div className="journal-card-actions">
                      <button
                        type="button"
                        className="btn btn-ghost"
                        onClick={() => openEdit(journal)}
                      >
                        Edit
                      </button>
                      <button
                        type="button"
                        className="btn btn-ghost"
                        onClick={() => handleDelete(journal)}
                      >
                        Delete
                      </button>
                    </div>
                  </article>
                ))}
              </div>
            )}

            {!loading && journals.length > 0 && journalPagination?.has_more && (
              <div style={{ marginTop: '0.8rem', textAlign: 'center' }}>
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={loadMoreJournals}
                  disabled={loadingMoreJournals}
                >
                  {loadingMoreJournals ? 'Loading...' : 'Load More Entries'}
                </button>
              </div>
            )}
          </div>

          {editorOpen && (
            <div className="bento-card journal-editor">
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
                    <path d="M12 20h9" />
                    <path d="M16.5 3.5a2.121 2.121 0 0 1 3 3L7 19l-4 1 1-4L16.5 3.5z" />
                  </svg>
                  <h2>{editingId ? 'Edit Journal Entry' : 'New Journal Entry'}</h2>
                </div>
                <button type="button" className="btn btn-ghost" onClick={closeEditor}>
                  Close
                </button>
              </div>

              {editorError && (
                <div className="alert alert-error" role="alert">
                  <span>{editorError}</span>
                </div>
              )}

              <form onSubmit={handleSave}>
                <div className="form-group">
                  <label className="form-label" htmlFor="journal_entry_date">
                    Training Date
                  </label>
                  <input
                    id="journal_entry_date"
                    type="date"
                    className="form-input"
                    value={form.entry_date}
                    max={getDateInTimeZone()}
                    onChange={(event) => updateForm('entry_date', event.target.value)}
                    required
                  />
                </div>

                <div className="form-group">
                  <label className="form-label" htmlFor="journal_raw_notes">
                    Raw Notes *
                  </label>
                  <textarea
                    id="journal_raw_notes"
                    className="form-input form-textarea"
                    rows="5"
                    placeholder="What did you work on today? Include tasks, tools, and technical learnings."
                    value={form.raw_notes}
                    onChange={(event) => updateForm('raw_notes', event.target.value)}
                    required
                  />
                  <span className="field-hint">10–10,000 characters</span>
                </div>

                <div className="form-grid-2">
                  <div className="form-group">
                    <label className="form-label" htmlFor="journal_skills">
                      Skills Learned
                    </label>
                    <textarea
                      id="journal_skills"
                      className="form-input form-textarea"
                      rows="3"
                      placeholder="e.g., API debugging, Git workflow"
                      value={form.skills_learned}
                      onChange={(event) => updateForm('skills_learned', event.target.value)}
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label" htmlFor="journal_challenges">
                      Challenges Encountered
                    </label>
                    <textarea
                      id="journal_challenges"
                      className="form-input form-textarea"
                      rows="3"
                      placeholder="e.g., Intermittent session issue"
                      value={form.challenges_encountered}
                      onChange={(event) =>
                        updateForm('challenges_encountered', event.target.value)
                      }
                    />
                  </div>
                </div>

                <div className="form-group">
                  <div className="journal-ai-row">
                    <label className="form-label" htmlFor="journal_polished" style={{ marginBottom: 0 }}>
                      Polished Journal Entry
                    </label>
                    <button
                      type="button"
                      className="btn btn-accent"
                      onClick={handleAiPolish}
                      disabled={aiLoading || saving}
                    >
                      {aiLoading ? 'Polishing with AI...' : 'Enhance with AI'}
                    </button>
                  </div>

                  {aiDraft && (
                    <div className="journal-ai-draft-note" role="status">
                      AI draft — review and edit it before saving.
                    </div>
                  )}

                  {aiError && (
                    <div className="alert alert-error" role="alert" style={{ marginTop: '0.6rem' }}>
                      <span>{aiError}</span>
                    </div>
                  )}

                  <textarea
                    id="journal_polished"
                    className="form-input form-textarea"
                    rows="6"
                    placeholder="Write or refine the formal version of your entry."
                    value={form.polished_content}
                    onChange={(event) => updateForm('polished_content', event.target.value)}
                  />
                  <span className="field-hint">
                    Optional. AI output is a draft only; nothing is saved until you click Save Journal
                    Entry.
                  </span>
                </div>

                <div className="journal-editor-actions">
                  <button type="button" className="btn btn-ghost" onClick={closeEditor} disabled={saving}>
                    Cancel
                  </button>
                  <button type="submit" className="btn btn-secondary" disabled={saving}>
                    {saving ? 'Saving Journal...' : 'Save Journal Entry'}
                  </button>
                </div>
              </form>
            </div>
          )}
        </div>
      </section>
    </main>
  );
}

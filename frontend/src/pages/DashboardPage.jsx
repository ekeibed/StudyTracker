import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { daysLabel, formatDate, tomorrowIso } from '../dates.js';
import ErrorText from '../components/ErrorText.jsx';
import ProgressBar from '../components/ProgressBar.jsx';
import StatusBadge from '../components/StatusBadge.jsx';

/** Dashboard: every subject with progress, days left and today's goal (FR-06), plus "add subject" (FR-02). */
export default function DashboardPage() {
  const [subjects, setSubjects] = useState(null);
  const [error, setError] = useState('');
  const [name, setName] = useState('');
  const [examDate, setExamDate] = useState('');
  const [formError, setFormError] = useState('');
  const [saving, setSaving] = useState(false);

  const load = () => api.listSubjects().then(setSubjects).catch((e) => setError(e.message));
  useEffect(() => { load(); }, []);

  async function addSubject(e) {
    e.preventDefault();
    setFormError('');
    setSaving(true);
    try {
      await api.createSubject(name.trim(), examDate);
      setName('');
      setExamDate('');
      await load();
    } catch (err) {
      setFormError(err.message);
    } finally {
      setSaving(false);
    }
  }

  const todayTotal = (subjects || []).reduce((sum, s) => sum + s.goal.leftForToday, 0);

  return (
    <>
      <div className="page-head">
        <div>
          <h1>Your subjects</h1>
          {subjects && subjects.length > 0 && (
            <p className="muted">Pages left to study today across all subjects: <strong>{todayTotal}</strong></p>
          )}
        </div>
      </div>

      <form className="card add-subject" onSubmit={addSubject} noValidate>
        <h2>Add a subject</h2>
        <div className="row">
          <label className="grow">
            Subject name
            <input value={name} onChange={(e) => setName(e.target.value)} placeholder="e.g. Bioinformatics" />
          </label>
          <label>
            Exam date
            <input type="date" value={examDate} min={tomorrowIso()} onChange={(e) => setExamDate(e.target.value)} />
          </label>
          <button className="btn primary" disabled={saving}>{saving ? 'Saving…' : 'Add subject'}</button>
        </div>
        <ErrorText error={formError} />
      </form>

      <ErrorText error={error} />
      {subjects === null && !error && <p className="muted">Loading…</p>}
      {subjects && subjects.length === 0 && (
        <p className="muted empty">No subjects yet. Add your first subject and its exam date above.</p>
      )}

      <div className="grid">
        {subjects && subjects.map((s) => (
          <Link key={s.id} to={`/subjects/${s.id}`} className="card subject-card">
            <div className="subject-card-head">
              <h3>{s.name}</h3>
              <StatusBadge status={s.goal.status} />
            </div>
            <p className="muted">{formatDate(s.examDate)} · {daysLabel(s.goal.daysUntilExam)}</p>
            <div className="goal-line">
              <span className="goal-number">{s.goal.leftForToday}</span>
              <span className="muted">pages left today (goal {s.goal.dailyGoal})</span>
            </div>
            <ProgressBar percent={s.goal.progressPercent} />
            <p className="muted small-text">
              {s.goal.pagesStudied} of {s.goal.totalPages} pages · {s.goal.progressPercent}% ·{' '}
              {s.documentCount} document{s.documentCount === 1 ? '' : 's'}
            </p>
          </Link>
        ))}
      </div>
    </>
  );
}

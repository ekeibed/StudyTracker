import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { daysLabel, formatDate, todayIso, tomorrowIso } from '../dates.js';
import ErrorText from '../components/ErrorText.jsx';
import ProgressBar from '../components/ProgressBar.jsx';
import StatusBadge from '../components/StatusBadge.jsx';

/** One subject: goal, PDF upload (FR-03), study log (FR-05), edit/delete (FR-02). */
export default function SubjectPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [subject, setSubject] = useState(null);
  const [error, setError] = useState('');

  const [uploadError, setUploadError] = useState('');
  const [uploading, setUploading] = useState(false);
  const fileInput = useRef(null);

  const [pages, setPages] = useState('');
  const [logDate, setLogDate] = useState(todayIso());
  const [logError, setLogError] = useState('');

  const [editing, setEditing] = useState(false);
  const [editName, setEditName] = useState('');
  const [editDate, setEditDate] = useState('');
  const [editError, setEditError] = useState('');

  useEffect(() => {
    api.getSubject(id).then(setSubject).catch((e) => setError(e.message));
  }, [id]);

  const reload = () => api.getSubject(id).then(setSubject);

  async function upload(e) {
    e.preventDefault();
    setUploadError('');
    const file = fileInput.current?.files?.[0];
    if (!file) {
      setUploadError('Please choose a file to upload');
      return;
    }
    setUploading(true);
    try {
      await api.uploadDocument(id, file);
      fileInput.current.value = '';
      await reload();
    } catch (err) {
      setUploadError(err.message);
    } finally {
      setUploading(false);
    }
  }

  async function addLog(e) {
    e.preventDefault();
    setLogError('');
    const n = Number(pages);
    if (!Number.isInteger(n) || n < 1) {
      setLogError('Pages studied must be at least 1');
      return;
    }
    try {
      setSubject(await api.addLog(id, n, logDate));
      setPages('');
    } catch (err) {
      setLogError(err.message);
    }
  }

  async function removeDocument(docId) {
    await api.deleteDocument(id, docId);
    await reload();
  }

  async function removeLog(logId) {
    setSubject(await api.deleteLog(id, logId));
  }

  async function saveEdit(e) {
    e.preventDefault();
    setEditError('');
    try {
      setSubject(await api.updateSubject(id, editName.trim(), editDate));
      setEditing(false);
    } catch (err) {
      setEditError(err.message);
    }
  }

  async function removeSubject() {
    if (!window.confirm(`Delete "${subject.name}" and all its documents and progress?`)) return;
    await api.deleteSubject(id);
    navigate('/');
  }

  if (error) return <><Link to="/">← Back</Link><ErrorText error={error} /></>;
  if (!subject) return <p className="muted">Loading…</p>;

  const g = subject.goal;

  return (
    <>
      <Link to="/" className="back">← All subjects</Link>

      {editing ? (
        <form className="card" onSubmit={saveEdit} noValidate>
          <div className="row">
            <label className="grow">Subject name<input value={editName} onChange={(e) => setEditName(e.target.value)} /></label>
            <label>Exam date<input type="date" min={tomorrowIso()} value={editDate} onChange={(e) => setEditDate(e.target.value)} /></label>
            <button className="btn primary">Save</button>
            <button type="button" className="btn ghost" onClick={() => setEditing(false)}>Cancel</button>
          </div>
          <ErrorText error={editError} />
        </form>
      ) : (
        <div className="page-head">
          <div>
            <h1>{subject.name} <StatusBadge status={g.status} /></h1>
            <p className="muted">Exam on {formatDate(subject.examDate)} · {daysLabel(g.daysUntilExam)}</p>
          </div>
          <div className="actions">
            <button className="btn ghost small" onClick={() => { setEditName(subject.name); setEditDate(subject.examDate); setEditing(true); }}>Edit</button>
            <button className="btn danger small" onClick={removeSubject}>Delete</button>
          </div>
        </div>
      )}

      <section className="stats">
        <div className="card stat highlight">
          <span className="stat-label">Today’s goal</span>
          <span className="stat-value">{g.dailyGoal}</span>
          <span className="muted small-text">pages · {g.leftForToday} still to do today</span>
        </div>
        <div className="card stat">
          <span className="stat-label">Pages left</span>
          <span className="stat-value">{g.remainingPages}</span>
          <span className="muted small-text">of {g.totalPages} total</span>
        </div>
        <div className="card stat">
          <span className="stat-label">Study days left</span>
          <span className="stat-value">{g.studyDaysLeft}</span>
          <span className="muted small-text">before the exam day</span>
        </div>
      </section>

      <div className="card">
        <div className="progress-head"><strong>Progress</strong><span>{g.pagesStudied} / {g.totalPages} pages · {g.progressPercent}%</span></div>
        <ProgressBar percent={g.progressPercent} />
      </div>

      <div className="two-col">
        <section className="card">
          <h2>Documents</h2>
          <form onSubmit={upload} className="upload-form">
            <input ref={fileInput} type="file" accept="application/pdf,.pdf" />
            <button className="btn primary" disabled={uploading}>{uploading ? 'Counting pages…' : 'Upload PDF'}</button>
          </form>
          <ErrorText error={uploadError} />
          {subject.documents.length === 0
            ? <p className="muted">No documents yet. Upload your lecture notes or chapters as PDF.</p>
            : (
              <table>
                <thead><tr><th>File</th><th className="num">Pages</th><th /></tr></thead>
                <tbody>
                  {subject.documents.map((d) => (
                    <tr key={d.id}>
                      <td>{d.fileName}</td>
                      <td className="num">{d.pageCount}</td>
                      <td className="num"><button className="link-btn" onClick={() => removeDocument(d.id)}>Remove</button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
        </section>

        <section className="card">
          <h2>Record study</h2>
          <form onSubmit={addLog} className="row" noValidate>
            <label>Pages<input type="number" min="1" value={pages} onChange={(e) => setPages(e.target.value)} style={{ width: '6rem' }} /></label>
            <label>Date<input type="date" max={todayIso()} value={logDate} onChange={(e) => setLogDate(e.target.value)} /></label>
            <button className="btn primary">Save</button>
          </form>
          <ErrorText error={logError} />
          {subject.logs.length === 0
            ? <p className="muted">Nothing recorded yet.</p>
            : (
              <table>
                <thead><tr><th>Date</th><th className="num">Pages</th><th /></tr></thead>
                <tbody>
                  {subject.logs.map((l) => (
                    <tr key={l.id}>
                      <td>{formatDate(l.studyDate)}</td>
                      <td className="num">{l.pagesStudied}</td>
                      <td className="num"><button className="link-btn" onClick={() => removeLog(l.id)}>Remove</button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
        </section>
      </div>
    </>
  );
}

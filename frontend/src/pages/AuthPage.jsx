import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import ErrorText from '../components/ErrorText.jsx';

/** Login and registration form (FR-01). */
export default function AuthPage({ mode }) {
  const isRegister = mode === 'register';
  const { user, signIn } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to="/" replace />;

  const update = (field) => (e) => setForm({ ...form, [field]: e.target.value });

  async function submit(e) {
    e.preventDefault();
    setError('');
    setFieldErrors({});
    setBusy(true);
    try {
      const auth = isRegister
        ? await api.register(form.name, form.email, form.password)
        : await api.login(form.email, form.password);
      signIn(auth);
      navigate('/');
    } catch (err) {
      setError(err.message);
      setFieldErrors(err.errors || {});
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="auth-card card">
      <h1>{isRegister ? 'Create your account' : 'Log in'}</h1>
      <p className="muted">
        {isRegister
          ? 'Add your subjects and exam dates, upload your PDFs, and get a daily page goal.'
          : 'Welcome back. Log in to see today’s study goals.'}
      </p>
      <form onSubmit={submit} noValidate>
        {isRegister && (
          <label>
            Name
            <input value={form.name} onChange={update('name')} autoComplete="name" />
            {fieldErrors.name && <span className="field-error">{fieldErrors.name}</span>}
          </label>
        )}
        <label>
          Email
          <input type="email" value={form.email} onChange={update('email')} autoComplete="email" />
          {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
        </label>
        <label>
          Password
          <input type="password" value={form.password} onChange={update('password')}
                 autoComplete={isRegister ? 'new-password' : 'current-password'} />
          {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}
        </label>
        <ErrorText error={Object.keys(fieldErrors).length ? '' : error} />
        <button className="btn primary full" disabled={busy}>
          {busy ? 'Please wait…' : isRegister ? 'Create account' : 'Log in'}
        </button>
      </form>
      <p className="muted small-text">
        {isRegister
          ? <>Already have an account? <Link to="/login">Log in</Link></>
          : <>New to StudyTracker? <Link to="/register">Create an account</Link></>}
      </p>
    </div>
  );
}

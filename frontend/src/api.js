// Small wrapper around fetch for the StudyTracker REST API.
// The token from login is sent as "Authorization: Bearer <token>".

const TOKEN_KEY = 'studytracker.token';

export function getToken() {
  try {
    return localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setToken(token) {
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token);
    else localStorage.removeItem(TOKEN_KEY);
  } catch {
    /* storage unavailable: the user will simply need to log in again */
  }
}

export class ApiError extends Error {
  constructor(status, message, errors) {
    super(message);
    this.status = status;
    this.errors = errors || {};
  }
}

async function request(method, path, body) {
  const headers = {};
  const token = getToken();
  if (token) headers.Authorization = `Bearer ${token}`;

  let payload;
  if (body instanceof FormData) {
    payload = body; // the browser sets the multipart Content-Type itself
  } else if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }

  let response;
  try {
    response = await fetch(`/api${path}`, { method, headers, body: payload });
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Is the backend running?');
  }

  if (response.status === 204) return null;
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    if (response.status === 401 && token) setToken(null);
    throw new ApiError(response.status, data?.message || `Request failed (${response.status})`, data?.errors);
  }
  return data;
}

export const api = {
  register: (name, email, password) => request('POST', '/auth/register', { name, email, password }),
  login: (email, password) => request('POST', '/auth/login', { email, password }),
  me: () => request('GET', '/auth/me'),

  listSubjects: () => request('GET', '/subjects'),
  getSubject: (id) => request('GET', `/subjects/${id}`),
  createSubject: (name, examDate) => request('POST', '/subjects', { name, examDate }),
  updateSubject: (id, name, examDate) => request('PUT', `/subjects/${id}`, { name, examDate }),
  deleteSubject: (id) => request('DELETE', `/subjects/${id}`),

  uploadDocument: (id, file) => {
    const form = new FormData();
    form.append('file', file);
    return request('POST', `/subjects/${id}/documents`, form);
  },
  deleteDocument: (id, documentId) => request('DELETE', `/subjects/${id}/documents/${documentId}`),

  addLog: (id, pagesStudied, studyDate) => request('POST', `/subjects/${id}/logs`, { pagesStudied, studyDate }),
  deleteLog: (id, logId) => request('DELETE', `/subjects/${id}/logs/${logId}`),
};

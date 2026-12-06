// System test for StudyTracker.
// Drives the real application (React frontend + Spring Boot API + MySQL) in a headless
// browser, checks the results of each step, and saves screenshots and API responses as evidence.
//
// Usage:  BASE_URL=http://localhost:4173 node system-test.mjs
// Output: ../evidence/system-test/ (screenshots, api-*.json, results.md)

import { chromium } from 'playwright';
import { PDFDocument } from 'pdf-lib';
import fs from 'node:fs/promises';
import path from 'node:path';

const BASE_URL = process.env.BASE_URL || 'http://localhost:4173';
const OUT = path.resolve(process.env.EVIDENCE_DIR || '../evidence/system-test');
const results = [];

function isoDate(offsetDays) {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  return d.toISOString().slice(0, 10);
}

async function makePdf(pages) {
  const doc = await PDFDocument.create();
  for (let i = 0; i < pages; i++) {
    const page = doc.addPage([595, 842]);
    page.drawText(`Sample lecture notes - page ${i + 1}`, { x: 50, y: 780, size: 14 });
  }
  return Buffer.from(await doc.save());
}

async function step(id, objective, input, expected, fn) {
  try {
    const actual = await fn();
    results.push({ id, objective, input, expected, actual, status: 'PASS' });
    console.log(`PASS ${id} ${objective} -> ${actual}`);
  } catch (err) {
    results.push({ id, objective, input, expected, actual: err.message.split('\n')[0], status: 'FAIL' });
    console.log(`FAIL ${id} ${objective} -> ${err.message}`);
  }
}

function check(condition, message) {
  if (!condition) throw new Error(message);
}

async function api(method, url, token, body, isForm = false) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body && !isForm) headers['Content-Type'] = 'application/json';
  const res = await fetch(`${BASE_URL}/api${url}`, {
    method,
    headers,
    body: body ? (isForm ? body : JSON.stringify(body)) : undefined,
  });
  const text = await res.text();
  return { status: res.status, body: text ? JSON.parse(text) : null };
}

async function saveJson(name, value) {
  await fs.writeFile(path.join(OUT, name), JSON.stringify(value, null, 2));
}

async function main() {
  await fs.mkdir(OUT, { recursive: true });
  const pdf70 = await makePdf(70);
  const pdf50 = await makePdf(50);
  const pdf42 = await makePdf(42);
  const email = `mohamed.${Date.now()}@example.com`;
  const password = 'StudyHard2026';

  // ---------- Part 1: API evidence (request -> response) ----------
  await step('API-01', 'Register through the REST API (FR-01)', 'POST /api/auth/register',
    '201 with token', async () => {
      const r = await api('POST', '/auth/register', null, { name: 'API Demo', email: `api.${email}`, password });
      await saveJson('api-01-register.json', { request: 'POST /api/auth/register', status: r.status,
        response: { ...r.body, token: r.body?.token ? `${r.body.token.slice(0, 16)}… (shortened)` : null } });
      check(r.status === 201 && r.body.token, `status ${r.status}`);
      globalThis.apiToken = r.body.token;
      return `201, token received for user id ${r.body.user.id}`;
    });

  await step('API-02', 'Create a subject (FR-02)', 'POST /api/subjects {name, examDate = today+10}',
    '201 with subject id', async () => {
      const r = await api('POST', '/subjects', globalThis.apiToken, { name: 'Data Structures', examDate: isoDate(10) });
      await saveJson('api-02-create-subject.json', { request: { name: 'Data Structures', examDate: isoDate(10) }, status: r.status, response: r.body });
      check(r.status === 201, `status ${r.status}`);
      globalThis.apiSubject = r.body.id;
      return `201, subject id ${r.body.id}, daysUntilExam ${r.body.goal.daysUntilExam}`;
    });

  await step('API-03', 'Upload a 42-page PDF and count pages (FR-03)', 'POST /api/subjects/{id}/documents (42-page PDF)',
    '201, pageCount 42', async () => {
      const form = new FormData();
      form.append('file', new Blob([pdf42], { type: 'application/pdf' }), 'chapter-1.pdf');
      const r = await api('POST', `/subjects/${globalThis.apiSubject}/documents`, globalThis.apiToken, form, true);
      await saveJson('api-03-upload.json', { request: 'multipart file chapter-1.pdf (42 pages)', status: r.status, response: r.body });
      check(r.status === 201 && r.body.pageCount === 42, `status ${r.status}, pageCount ${r.body?.pageCount}`);
      return `201, pageCount ${r.body.pageCount}`;
    });

  await step('API-04', 'Daily goal for the subject (FR-04)', 'GET /api/subjects/{id}',
    'totalPages 42, studyDaysLeft 10, dailyGoal 5', async () => {
      const r = await api('GET', `/subjects/${globalThis.apiSubject}`, globalThis.apiToken);
      await saveJson('api-04-subject-goal.json', { request: `GET /api/subjects/${globalThis.apiSubject}`, status: r.status, response: r.body });
      const g = r.body.goal;
      check(g.totalPages === 42 && g.studyDaysLeft === 10 && g.dailyGoal === 5, JSON.stringify(g));
      return `totalPages ${g.totalPages}, studyDaysLeft ${g.studyDaysLeft}, dailyGoal ${g.dailyGoal}`;
    });

  await step('API-05', 'Access control (NFR-02)', 'Second user requests the first user\'s subject',
    '404 Subject not found', async () => {
      const other = await api('POST', '/auth/register', null, { name: 'Other', email: `other.${email}`, password });
      const r = await api('GET', `/subjects/${globalThis.apiSubject}`, other.body.token);
      await saveJson('api-05-access-control.json', { request: `GET /api/subjects/${globalThis.apiSubject} with another user's token`, status: r.status, response: r.body });
      check(r.status === 404, `status ${r.status}`);
      return `${r.status} ${r.body.message}`;
    });

  // ---------- Part 2: browser walkthrough ----------
  const browser = await chromium.launch(process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {});
  const page = await browser.newPage({ viewport: { width: 1280, height: 820 } });
  const shot = (name) => page.screenshot({ path: path.join(OUT, `${name}.png`), fullPage: true });

  await step('ST-01', 'Register through the form (FR-01)', `name, ${email}, password`,
    'Dashboard opens with no subjects', async () => {
      await page.goto(`${BASE_URL}/register`);
      await page.getByLabel('Name').fill('Mohamed');
      await page.getByLabel('Email').fill(email);
      await page.getByLabel('Password').fill(password);
      await shot('01-register-form');
      await page.getByRole('button', { name: 'Create account' }).click();
      await page.getByRole('heading', { name: 'Your subjects' }).waitFor();
      await page.getByText('No subjects yet').waitFor();
      await shot('02-dashboard-empty');
      return 'Dashboard shown with empty-state message';
    });

  await step('ST-02', 'Reject an exam date in the past (US-01 AC2)', 'Subject "Old exam", date yesterday',
    'Error "Exam date must be in the future", nothing saved', async () => {
      await page.getByLabel('Subject name').fill('Old exam');
      await page.getByLabel('Exam date').fill(isoDate(-1));
      await page.getByRole('button', { name: 'Add subject' }).click();
      await page.getByText('Exam date must be in the future').waitFor();
      await shot('03-past-date-error');
      check(await page.getByText('No subjects yet').isVisible(), 'a subject was saved');
      return 'Error shown; subject list still empty';
    });

  await step('ST-03', 'Create a subject (US-01 AC1)', `"Bioinformatics", exam ${isoDate(10)}`,
    'Card shows "10 days left"', async () => {
      await page.getByLabel('Subject name').fill('Bioinformatics');
      await page.getByLabel('Exam date').fill(isoDate(10));
      await page.getByRole('button', { name: 'Add subject' }).click();
      await page.getByRole('link', { name: /Bioinformatics/ }).waitFor();
      const text = await page.getByRole('link', { name: /Bioinformatics/ }).innerText();
      check(text.includes('10 days left'), text);
      await shot('04-subject-created');
      return 'Card shown with "10 days left" and "No documents yet"';
    });

  await step('ST-04', 'Upload PDFs and count pages (US-02 AC1, FR-03, FR-04)', '70-page and 50-page PDFs',
    'Total 120 pages, goal 12 pages/day', async () => {
      await page.getByRole('link', { name: /Bioinformatics/ }).click();
      await page.getByRole('heading', { name: 'Documents', exact: true }).waitFor();
      for (const [name, bytes] of [['week1-lecture.pdf', pdf70], ['week2-lecture.pdf', pdf50]]) {
        await page.locator('input[type=file]').setInputFiles({ name, mimeType: 'application/pdf', buffer: bytes });
        await page.getByRole('button', { name: 'Upload PDF' }).click();
        await page.getByRole('cell', { name }).waitFor();
      }
      await page.getByText('of 120 total').waitFor();
      const goal = await page.locator('.stat.highlight .stat-value').innerText();
      check(goal === '12', `goal was ${goal}`);
      await shot('05-after-upload');
      return 'Documents listed (70 + 50 pages); total 120; goal 12';
    });

  await step('ST-05', 'Reject a non-PDF upload (US-02 AC2)', 'notes.docx',
    'Error "Only PDF files are supported"; total unchanged', async () => {
      await page.locator('input[type=file]').setInputFiles({
        name: 'notes.docx',
        mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
        buffer: Buffer.from('PK this is not a pdf'),
      });
      await page.getByRole('button', { name: 'Upload PDF' }).click();
      await page.getByText('Only PDF files are supported').waitFor();
      check(await page.getByText('of 120 total').isVisible(), 'total changed');
      await shot('06-non-pdf-error');
      return 'Error shown; total still 120 pages';
    });

  await step('ST-06', 'Record study progress (FR-05)', '5 pages today',
    'Goal stays 12, 7 still to do today, progress 4%', async () => {
      await page.getByLabel('Pages').fill('5');
      await page.getByRole('button', { name: 'Save' }).click();
      await page.getByText('7 still to do today').waitFor();
      await page.getByText('5 / 120 pages · 4%').waitFor();
      await shot('07-progress-recorded');
      return '"7 still to do today", "5 / 120 pages · 4%"';
    });

  await step('ST-07', 'Reject invalid progress', '0 pages',
    'Error "Pages studied must be at least 1"', async () => {
      await page.getByLabel('Pages').fill('0');
      await page.getByRole('button', { name: 'Save' }).click();
      await page.getByText('Pages studied must be at least 1').waitFor();
      await shot('08-invalid-progress');
      return 'Error shown';
    });

  await step('ST-08', 'Dashboard with several subjects (FR-06)', `Add "Occupational Health and Safety", exam ${isoDate(4)}`,
    'Both subjects listed, sooner exam first', async () => {
      await page.getByRole('link', { name: '← All subjects' }).click();
      await page.getByLabel('Subject name').fill('Occupational Health and Safety');
      await page.getByLabel('Exam date').fill(isoDate(4));
      await page.getByRole('button', { name: 'Add subject' }).click();
      await page.getByRole('link', { name: /Occupational Health/ }).waitFor();
      const first = await page.locator('.subject-card h3').first().innerText();
      check(first === 'Occupational Health and Safety', `first card was ${first}`);
      await shot('09-dashboard-two-subjects');
      return 'Two cards; "Occupational Health and Safety" (4 days) listed first';
    });

  await step('ST-09', 'Reject a wrong password (FR-01)', `${email} / wrong password`,
    'Error "Email or password is incorrect"', async () => {
      await page.getByRole('button', { name: 'Log out' }).click();
      await page.getByRole('heading', { name: 'Log in' }).waitFor();
      await page.getByLabel('Email').fill(email);
      await page.getByLabel('Password').fill('wrong-password');
      await page.getByRole('button', { name: 'Log in' }).click();
      await page.getByText('Email or password is incorrect').waitFor();
      await shot('10-login-error');
      return 'Error shown; user stays on login page';
    });

  await step('ST-10', 'Log in again; data is kept', `${email} / correct password`,
    'Dashboard shows the two saved subjects', async () => {
      await page.getByLabel('Password').fill(password);
      await page.getByRole('button', { name: 'Log in' }).click();
      await page.getByRole('heading', { name: 'Your subjects' }).waitFor();
      const count = await page.locator('.subject-card').count();
      check(count === 2, `found ${count} subjects`);
      return `${count} subjects shown after logging in again`;
    });

  await browser.close();

  // ---------- Results table ----------
  const lines = [
    '| Test ID | Objective | Input | Expected result | Actual result | Status |',
    '|---|---|---|---|---|---|',
    ...results.map((r) => `| ${r.id} | ${r.objective} | ${r.input} | ${r.expected} | ${r.actual} | ${r.status} |`),
  ];
  const header = `# System test results\n\nRun at: ${new Date().toISOString()}\nBase URL: ${BASE_URL}\n\n`;
  await fs.writeFile(path.join(OUT, 'results.md'), header + lines.join('\n') + '\n');
  await saveJson('results.json', results);

  const failed = results.filter((r) => r.status === 'FAIL').length;
  console.log(`\n${results.length - failed} passed, ${failed} failed`);
  process.exit(failed ? 1 : 0);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});

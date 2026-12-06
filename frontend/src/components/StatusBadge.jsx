const LABELS = {
  NO_DOCUMENTS: 'No documents yet',
  IN_PROGRESS: 'In progress',
  COMPLETED: 'Completed',
  EXAM_TODAY: 'Exam today',
  EXAM_PASSED: 'Exam passed',
};

export default function StatusBadge({ status }) {
  return <span className={`badge badge-${status.toLowerCase()}`}>{LABELS[status] || status}</span>;
}

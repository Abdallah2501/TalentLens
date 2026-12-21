import type { AiStatus, ApplicationStatus, JobStatus } from "../types";
import { JOB_STATUS_LABELS, STATUS_LABELS } from "../types";

export function StatusBadge({ status }: { status: ApplicationStatus }) {
  return <span className={`badge st-${status}`}>{STATUS_LABELS[status]}</span>;
}

export function JobStatusBadge({ status }: { status: JobStatus }) {
  return <span className={`badge job-${status}`}>{JOB_STATUS_LABELS[status]}</span>;
}

export function ScoreBar({ score }: { score: number | null }) {
  if (score === null) return <span className="muted">—</span>;
  const level = score >= 70 ? "high" : score >= 40 ? "mid" : "low";
  return (
    <div className="score" title={`${score.toFixed(1)} / 100`}>
      <div className="score-track">
        <div className={`score-fill ${level}`} style={{ width: `${Math.min(100, Math.max(0, score))}%` }} />
      </div>
      <strong>{Math.round(score)}</strong>
    </div>
  );
}

export function AiStatusLabel({ status }: { status: AiStatus | null }) {
  switch (status) {
    case "PROCESSING":
      return <span className="muted">Analyse en cours…</span>;
    case "NOT_ANALYZED":
      return <span className="muted">En file d'attente</span>;
    case "FAILED":
      return <span className="error-text">Échec de l'analyse</span>;
    default:
      return null;
  }
}

export function formatDate(iso: string | null): string {
  if (!iso) return "—";
  return new Date(iso).toLocaleString("fr-FR", { dateStyle: "medium", timeStyle: "short" });
}

export function formatDay(iso: string | null): string {
  if (!iso) return "—";
  return new Date(iso).toLocaleDateString("fr-FR", { dateStyle: "medium" });
}

import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api, errorMessage } from "../api";
import type { RecruiterStats } from "../types";
import { ALL_STATUSES, STATUS_LABELS } from "../types";
import PageHeader from "../components/PageHeader";
import LoadingSkeleton from "../components/LoadingSkeleton";

export default function RecruiterDashboard() {
  const [stats, setStats] = useState<RecruiterStats | null>(null);
  const [error, setError] = useState("");

  useEffect(() => {
    api
      .stats()
      .then(setStats)
      .catch((e) => setError(errorMessage(e)));
  }, []);

  if (error) return <div className="alert error">{error}</div>;
  if (!stats) return <LoadingSkeleton />;

  const max = Math.max(1, ...Object.values(stats.applicationsByStatus));

  return (
    <>
      <PageHeader title="Tableau de bord" description="Suivez l’activité de vos recrutements." action={
        <Link className="btn" to="/recruiter/jobs/new">
          + Nouvelle offre
        </Link>
      } />

      <div className="stats">
        <div className="card stat">
          <strong>{stats.publishedJobs}</strong>
          <span>Offres publiées ({stats.totalJobs} au total)</span>
        </div>
        <div className="card stat">
          <strong>{stats.totalApplications}</strong>
          <span>Candidatures</span>
        </div>
        <div className="card stat">
          <strong>{stats.shortlisted}</strong>
          <span>Présélectionnés ou plus</span>
        </div>
        <div className="card stat">
          <strong>{stats.hireRatePercent} %</strong>
          <span>Taux de recrutement</span>
        </div>
        <div className="card stat">
          <strong>{stats.avgHiringDays === null ? "—" : `${stats.avgHiringDays} j`}</strong>
          <span>Temps moyen de recrutement</span>
        </div>
      </div>

      <div className="card">
        <h3>Répartition des candidatures</h3>
        {ALL_STATUSES.map((s) => {
          const n = stats.applicationsByStatus[s] ?? 0;
          return (
            <div key={s} className="bar-row">
              <span className="bar-label">{STATUS_LABELS[s]}</span>
              <div className="bar-track">
                <div className={`bar-fill st-${s}`} style={{ width: `${(n / max) * 100}%` }} />
              </div>
              <strong>{n}</strong>
            </div>
          );
        })}
      </div>
    </>
  );
}

import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api, errorMessage } from "../api";
import PageHeader from "../components/PageHeader";
import { StatusBadge, formatDate, formatDay } from "../components/Badges";
import type { Application } from "../types";
import type { Interview } from "../types";
import { PIPELINE } from "../types";
import CandidateProfileEditor from "../components/CandidateProfileEditor";
import LoadingSkeleton from "../components/LoadingSkeleton";
import EmptyState from "../components/EmptyState";

function Progress({ app }: { app: Application }) {
  const rejected = app.status === "REJECTED";
  // Dernière étape atteinte (pour un refus : le plus loin atteint dans l'historique)
  const reached = rejected
    ? Math.max(0, ...app.history.map((h) => PIPELINE.indexOf(h.status)))
    : PIPELINE.indexOf(app.status);
  return (
    <ol className="steps">
      {PIPELINE.map((s, i) => {
        const done = i < reached || (i === reached && !rejected && app.status === "ACCEPTED");
        const current = i === reached && !rejected && app.status !== "ACCEPTED";
        return (
          <li key={s} className={done ? "done" : current ? "current" : ""}>
            <span className="dot" />
            <small>{s === "PENDING" ? "Déposée" : s === "IN_ANALYSIS" ? "Analyse" : s === "SHORTLISTED" ? "Présélection" : s === "HR_INTERVIEW" ? "Entretien RH" : s === "TECH_INTERVIEW" ? "Entretien tech." : "Accepté"}</small>
          </li>
        );
      })}
      {rejected && (
        <li className="rejected">
          <span className="dot" />
          <small>Refusé</small>
        </li>
      )}
    </ol>
  );
}

export default function CandidateDashboard() {
  const [apps, setApps] = useState<Application[] | null>(null);
  const [error, setError] = useState("");
  const [interviews, setInterviews] = useState<Interview[]>([]);

  useEffect(() => {
    const load = () =>
      api
        .myApplications()
        .then(setApps)
        .catch((e) => setError(errorMessage(e)));
    load();
    api.myInterviews().then(setInterviews).catch(() => setInterviews([]));
    const t = setInterval(load, 20_000);
    return () => clearInterval(t);
  }, []);

  if (error) return <div className="alert error">{error}</div>;
  if (!apps) return <LoadingSkeleton />;

  const accepted = apps.filter((a) => a.status === "ACCEPTED").length;
  const rejected = apps.filter((a) => a.status === "REJECTED").length;
  const inProgress = apps.length - accepted - rejected;

  return (
    <>
      <PageHeader title="Mes candidatures" description="Suivez l’avancement de vos candidatures et les retours des recruteurs." />
      <CandidateProfileEditor />
      <div className="stats">
        <div className="card stat">
          <strong>{apps.length}</strong>
          <span>Candidatures</span>
        </div>
        <div className="card stat">
          <strong>{inProgress}</strong>
          <span>En cours</span>
        </div>
        <div className="card stat">
          <strong>{accepted}</strong>
          <span>Acceptées</span>
        </div>
        <div className="card stat">
          <strong>{rejected}</strong>
          <span>Refusées</span>
        </div>
      </div>

      {interviews.length > 0 && (
        <section className="card">
          <h3>Mes entretiens</h3>
          <ul className="history">
            {interviews.map((interview) => (
              <li key={interview.id}>
                <strong>{interview.type === "HR" ? "Entretien RH" : "Entretien technique"}</strong>
                {interview.cancelled ? " · Annulé" : ""} — {interview.jobTitle}
                <div className="muted">{formatDate(interview.scheduledAt)} · {interview.locationOrLink}</div>
              </li>
            ))}
          </ul>
        </section>
      )}

      {apps.length === 0 && (
        <EmptyState title="Aucune candidature pour le moment" description="Explorez les offres disponibles pour trouver votre prochaine opportunité." action={<Link className="btn" to="/">Voir les offres</Link>} />
      )}

      {apps.map((a) => (
        <article key={a.id} className="card app-card">
          <div className="row between">
            <div>
              <h3>
                <Link to={`/jobs/${a.jobId}`}>{a.jobTitle}</Link>
              </h3>
              <p className="muted">
                {a.jobLocation ? `${a.jobLocation} · ` : ""}Postulé le {formatDay(a.appliedAt)} · CV : {a.resumeName}
              </p>
            </div>
            <StatusBadge status={a.status} />
          </div>
          <Progress app={a} />
          <details>
            <summary>Historique</summary>
            <ul className="history">
              {[...a.history].reverse().map((h, i) => (
                <li key={i}>
                  <strong>{h.statusLabel}</strong> <small className="muted">{formatDate(h.changedAt)}</small>
                  {h.comment && <div>{h.comment}</div>}
                </li>
              ))}
            </ul>
          </details>
        </article>
      ))}
    </>
  );
}

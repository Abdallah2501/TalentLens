import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { api, errorMessage } from "../api";
import PageHeader from "../components/PageHeader";
import { JobStatusBadge, formatDay } from "../components/Badges";
import type { Job } from "../types";
import LoadingSkeleton from "../components/LoadingSkeleton";
import EmptyState from "../components/EmptyState";

export default function RecruiterJobs() {
  const [jobs, setJobs] = useState<Job[] | null>(null);
  const [error, setError] = useState("");

  const load = useCallback(() => {
    api
      .recruiterJobs()
      .then(setJobs)
      .catch((e) => setError(errorMessage(e)));
  }, []);

  useEffect(load, [load]);

  const act = async (fn: () => Promise<unknown>, confirmMsg?: string) => {
    if (confirmMsg && !window.confirm(confirmMsg)) return;
    setError("");
    try {
      await fn();
      load();
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  return (
    <>
      <PageHeader
        title="Mes offres"
        description="Retrouvez et gérez vos annonces de recrutement."
        action={<Link className="btn" to="/recruiter/jobs/new">+ Nouvelle offre</Link>}
      />
      {error && <div className="alert error">{error}</div>}
      {jobs === null && <LoadingSkeleton />}
      {jobs && jobs.length === 0 && <EmptyState title="Aucune offre pour le moment" description="Créez votre première annonce pour commencer." action={<Link className="btn" to="/recruiter/jobs/new">Créer une offre</Link>} />}
      {jobs && jobs.length > 0 && (
        <div className="card table-wrap">
          <table>
            <thead>
              <tr>
                <th>Titre</th>
                <th>Statut</th>
                <th>Candidatures</th>
                <th>Créée le</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {jobs.map((j) => (
                <tr key={j.id}>
                  <td>
                    <strong>{j.title}</strong>
                    <div className="muted">{[j.location, j.contractType].filter(Boolean).join(" · ")}</div>
                  </td>
                  <td>
                    <JobStatusBadge status={j.status} />
                  </td>
                  <td>{j.applicationsCount ?? 0}</td>
                  <td>{formatDay(j.createdAt)}</td>
                  <td className="actions">
                    <Link className="btn small" to={`/recruiter/jobs/${j.id}/applications`}>
                      Candidatures
                    </Link>
                    {j.status !== "CLOSED" && (
                      <Link className="btn small ghost" to={`/recruiter/jobs/${j.id}/edit`}>
                        Modifier
                      </Link>
                    )}
                    {j.status === "DRAFT" && (
                      <button className="btn small" onClick={() => act(() => api.publishJob(j.id))}>
                        Publier
                      </button>
                    )}
                    {j.status === "PUBLISHED" && (
                      <button
                        className="btn small danger"
                        onClick={() => act(() => api.closeJob(j.id), "Clôturer cette offre ? Plus aucune candidature ne sera acceptée.")}
                      >
                        Clôturer
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}

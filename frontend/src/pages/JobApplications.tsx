import { useCallback, useEffect, useState } from "react";
import type { FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { api, errorMessage } from "../api";
import { AiStatusLabel, JobStatusBadge, ScoreBar, StatusBadge, formatDate } from "../components/Badges";
import PageHeader from "../components/PageHeader";
import Icon from "../components/Icon";
import Toast from "../components/Toast";
import LoadingSkeleton from "../components/LoadingSkeleton";
import EmptyState from "../components/EmptyState";
import type { Application, ApplicationStatus, Job } from "../types";
import { ALL_STATUSES, STATUS_LABELS } from "../types";

const pct = (v: number) => `${Math.round(v * 100)} %`;

function DetailModal({
  app,
  onClose,
  onUpdated,
  onReanalyze,
}: {
  app: Application;
  onClose: () => void;
  onUpdated: (a: Application) => void;
  onReanalyze: (id: number) => void;
}) {
  const [status, setStatus] = useState<ApplicationStatus>(app.status);
  const [comment, setComment] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [interviewAt, setInterviewAt] = useState("");
  const [interviewType, setInterviewType] = useState<"HR" | "TECHNICAL">("HR");
  const [interviewPlace, setInterviewPlace] = useState("");
  const [interviewMessage, setInterviewMessage] = useState("");
  const d = app.matchDetails;

  const changeStatus = async (e: FormEvent) => {
    e.preventDefault();
    if (status === app.status) return;
    setBusy(true);
    setError("");
    try {
      onUpdated(await api.updateStatus(app.id, status, comment));
      setComment("");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const planInterview = async (e: FormEvent) => {
    e.preventDefault();
    setError(""); setInterviewMessage("");
    try {
      await api.planInterview(app.id, new Date(interviewAt).toISOString(), interviewType, interviewPlace);
      setInterviewMessage("Entretien planifié et notification envoyée au candidat.");
      setInterviewAt(""); setInterviewPlace("");
    } catch (err) { setError(errorMessage(err)); }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <div className="row between">
          <div>
            <h2>{app.candidateName}</h2>
            <p className="muted">
              {app.candidateEmail} · postulé le {formatDate(app.appliedAt)}
            </p>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <Icon name="close" />
          </button>
        </div>

        <div className="row">
          <button className="btn small ghost" onClick={() => api.openResume(app.id).catch((e) => setError(errorMessage(e)))}>
            <Icon name="file" /> Ouvrir le CV
          </button>
          <button className="btn small ghost" onClick={() => onReanalyze(app.id)}>
            <Icon name="refresh" /> Relancer l'analyse
          </button>
        </div>
        {error && <div className="alert error">{error}</div>}

        <h3>Analyse de l'agent IA</h3>
        {!d && (
          <p className="muted">
            {app.aiStatus === "FAILED" ? "L'analyse a échoué. Relancez-la." : "Analyse en cours ou non disponible."}
          </p>
        )}
        {d && (
          <>
            <div className="score-big">
              <ScoreBar score={app.matchScore} />
              <span className="muted">score de compatibilité sur 100 (aide à la décision)</span>
            </div>
            <div className="breakdown">
              <div>
                <small>Compétences</small>
                <strong>{pct(d.breakdown.skills)}</strong>
              </div>
              <div>
                <small>Similarité sémantique</small>
                <strong>{pct(d.breakdown.semantic)}</strong>
              </div>
              <div>
                <small>Expérience</small>
                <strong>{d.breakdown.experience === null ? "non déterminée" : pct(d.breakdown.experience)}</strong>
              </div>
            </div>

            <h4>Compétences requises</h4>
            <div className="chips">
              {d.matched_skills.map((s) => (
                <span key={s} className="chip ok">
                  <Icon name="check" /> {s}
                </span>
              ))}
              {d.missing_skills.map((s) => (
                <span key={s} className="chip ko">
                  ✗ {s}
                </span>
              ))}
              {d.matched_skills.length + d.missing_skills.length === 0 && <span className="muted">Aucune compétence requise définie</span>}
            </div>

            <h4>Explication</h4>
            <p className="pre">{d.explanation}</p>

            <h4>Passages du CV utilisés (RAG)</h4>
            {d.evidence.map((ev, i) => (
              <blockquote key={i} className="evidence">
                <small className="muted">
                  {ev.requirement} — similarité {ev.similarity.toFixed(2)}
                </small>
                <div className="pre">{ev.passage}</div>
              </blockquote>
            ))}
          </>
        )}

        <h3>Décision</h3>
        <form className="form" onSubmit={changeStatus}>
          <div className="form-row">
            <label>
              Statut
              <select value={status} onChange={(e) => setStatus(e.target.value as ApplicationStatus)}>
                {ALL_STATUSES.map((s) => (
                  <option key={s} value={s}>
                    {STATUS_LABELS[s]}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Commentaire (visible par le candidat)
              <input value={comment} onChange={(e) => setComment(e.target.value)} maxLength={500} />
            </label>
          </div>
          <button className="btn small" disabled={busy || status === app.status}>
            Mettre à jour
          </button>
        </form>

        <h3>Planifier un entretien</h3>
        {interviewMessage && <div className="alert info">{interviewMessage}</div>}
        <form className="form" onSubmit={planInterview}>
          <label>Date et heure<input type="datetime-local" required value={interviewAt} onChange={(e) => setInterviewAt(e.target.value)} /></label>
          <label>Type<select value={interviewType} onChange={(e) => setInterviewType(e.target.value as "HR" | "TECHNICAL")}><option value="HR">RH</option><option value="TECHNICAL">Technique</option></select></label>
          <label>Lieu ou lien<input required maxLength={500} value={interviewPlace} onChange={(e) => setInterviewPlace(e.target.value)} placeholder="Bureau ou lien visioconférence" /></label>
          <button className="btn" disabled={!interviewAt || !interviewPlace}>Planifier</button>
        </form>

        <h4>Historique</h4>
        <ul className="history">
          {[...app.history].reverse().map((h, i) => (
            <li key={i}>
              <strong>{h.statusLabel}</strong> <small className="muted">{formatDate(h.changedAt)}</small>
              {h.comment && <div>{h.comment}</div>}
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}

export default function JobApplications() {
  const { id } = useParams();
  const jobId = Number(id);
  const [job, setJob] = useState<Job | null>(null);
  const [apps, setApps] = useState<Application[] | null>(null);
  const [minScore, setMinScore] = useState("");
  const [appliedMin, setAppliedMin] = useState<number | undefined>(undefined);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [info, setInfo] = useState("");
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);

  const load = useCallback(async () => {
    try {
      const result = await api.jobApplications(jobId, appliedMin, page);
      setApps(result.content); setTotalPages(result.totalPages);
    } catch (e) {
      setError(errorMessage(e));
    }
  }, [jobId, appliedMin, page]);

  useEffect(() => {
    api
      .recruiterJob(jobId)
      .then(setJob)
      .catch((e) => setError(errorMessage(e)));
  }, [jobId]);

  useEffect(() => {
    load();
  }, [load]);

  // Rafraîchissement automatique tant que des analyses IA sont en cours
  const pending = apps?.some((a) => a.aiStatus === "PROCESSING" || a.aiStatus === "NOT_ANALYZED") ?? false;
  useEffect(() => {
    if (!pending) return;
    const t = setInterval(load, 4000);
    return () => clearInterval(t);
  }, [pending, load]);

  const replace = (updated: Application) =>
    setApps((prev) => (prev ? prev.map((a) => (a.id === updated.id ? updated : a)) : prev));

  const quickStatus = async (a: Application, status: ApplicationStatus) => {
    setError("");
    try {
      replace(await api.updateStatus(a.id, status));
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  const reanalyze = async (appId: number) => {
    setError("");
    try {
      await api.analyze(appId);
      setInfo("Analyse relancée : les résultats se mettent à jour automatiquement.");
      setTimeout(load, 1500);
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  const reanalyzeAll = async () => {
    setError("");
    try {
      const r = await api.analyzeAll(jobId);
      setInfo(`${r.queued} analyse(s) relancée(s).`);
      setTimeout(load, 1500);
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  const applyFilter = (e: FormEvent) => {
    e.preventDefault();
    const n = Number(minScore);
    setAppliedMin(minScore.trim() !== "" && n > 0 ? n : undefined);
    setPage(0);
  };

  const selected = apps?.find((a) => a.id === selectedId) ?? null;

  return (
    <>
      <PageHeader
        eyebrow="Candidatures reçues"
        title={job ? job.title : "Offre"}
        description={job ? `Compétences requises : ${job.requiredSkills.join(", ") || "—"}${job.minExperienceYears > 0 ? ` · ${job.minExperienceYears} an(s) min.` : ""}` : undefined}
        action={<div className="row"><Link to="/recruiter/jobs" className="btn ghost">← Mes offres</Link><button className="btn" onClick={reanalyzeAll}><Icon name="refresh" /> Relancer les analyses</button></div>}
      />
      {job && <div className="page-status"><JobStatusBadge status={job.status} /></div>}

      {error && <div className="alert error">{error}</div>}
      {info && <Toast message={info} onDismiss={() => setInfo("")} />}

      <form className="row filter" onSubmit={applyFilter}>
        <label className="inline">
          Score minimum
          <input type="number" min={0} max={100} value={minScore} onChange={(e) => setMinScore(e.target.value)} placeholder="ex. 60" />
        </label>
        <button className="btn small">Filtrer</button>
        {appliedMin !== undefined && (
          <button
            type="button"
            className="btn small ghost"
            onClick={() => {
              setMinScore("");
              setAppliedMin(undefined);
              setPage(0);
            }}
          >
            Réinitialiser
          </button>
        )}
      </form>

      {apps === null && <LoadingSkeleton />}
      {apps && apps.length === 0 && <EmptyState title={appliedMin ? "Aucune candidature avec ce score" : "Aucune candidature pour le moment"} />}
      {apps && apps.length > 0 && (
        <div className="card table-wrap">
          <table>
            <thead>
              <tr>
                <th>#</th>
                <th>Candidat</th>
                <th>Score IA</th>
                <th>Compétences</th>
                <th>Statut</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {apps.map((a, i) => (
                <tr key={a.id}>
                  <td>{i + 1}</td>
                  <td>
                    <strong>{a.candidateName}</strong>
                    <div className="muted">{a.candidateEmail}</div>
                  </td>
                  <td>
                    {a.matchScore !== null ? <ScoreBar score={a.matchScore} /> : <AiStatusLabel status={a.aiStatus} />}
                  </td>
                  <td>
                    {a.matchDetails ? (
                      <>
                        <span className="chip ok"><Icon name="check" /> {a.matchDetails.matched_skills.length}</span>{" "}
                        <span className="chip ko"><Icon name="close" /> {a.matchDetails.missing_skills.length}</span>
                      </>
                    ) : (
                      <span className="muted">—</span>
                    )}
                  </td>
                  <td>
                    <StatusBadge status={a.status} />
                    <select className="inline-select" value={a.status} onChange={(e) => quickStatus(a, e.target.value as ApplicationStatus)}>
                      {ALL_STATUSES.map((s) => (
                        <option key={s} value={s}>
                          {STATUS_LABELS[s]}
                        </option>
                      ))}
                    </select>
                  </td>
                  <td className="actions">
                    <button className="btn small" onClick={() => setSelectedId(a.id)}>
                      Détails
                    </button>
                    <button className="btn small ghost" onClick={() => api.openResume(a.id).catch((e) => setError(errorMessage(e)))}>
                      CV
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {totalPages > 1 && <div className="row center">
        <button className="btn ghost" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>Précédent</button>
        <span className="muted">Page {page + 1} sur {totalPages}</span>
        <button className="btn ghost" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>Suivant</button>
      </div>}

      {selected && (
        <DetailModal app={selected} onClose={() => setSelectedId(null)} onUpdated={replace} onReanalyze={reanalyze} />
      )}
    </>
  );
}

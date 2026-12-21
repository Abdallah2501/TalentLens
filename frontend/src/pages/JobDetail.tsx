import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { api, errorMessage } from "../api";
import { useAuth } from "../auth";
import { formatDay } from "../components/Badges";
import LoadingSkeleton from "../components/LoadingSkeleton";
import type { Job } from "../types";

export default function JobDetail() {
  const { id } = useParams();
  const jobId = Number(id);
  const { user } = useAuth();
  const navigate = useNavigate();
  const [job, setJob] = useState<Job | null>(null);
  const [error, setError] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [coverLetter, setCoverLetter] = useState("");
  const [busy, setBusy] = useState(false);
  const [applyError, setApplyError] = useState("");

  useEffect(() => {
    api
      .getJob(jobId)
      .then(setJob)
      .catch((e) => setError(errorMessage(e)));
  }, [jobId]);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!file) {
      setApplyError("Veuillez choisir votre CV au format PDF.");
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      setApplyError("Le fichier dépasse 5 Mo.");
      return;
    }
    setApplyError("");
    setBusy(true);
    try {
      await api.apply(jobId, file, coverLetter);
      navigate("/candidate");
    } catch (err) {
      setApplyError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (error) return <div className="alert error">{error}</div>;
  if (!job) return <LoadingSkeleton />;

  return (
    <div className="two-col">
      <article className="card">
        <Link to="/" className="muted">
          ← Toutes les offres
        </Link>
        <h2>{job.title}</h2>
        <p className="muted">
          {[job.location, job.contractType].filter(Boolean).join(" · ")} · Publiée le {formatDay(job.publishedAt)}
        </p>
        <h4>Description</h4>
        <p className="pre">{job.description}</p>
        <h4>Compétences requises</h4>
        <div className="chips">
          {job.requiredSkills.map((s) => (
            <span key={s} className="chip">
              {s}
            </span>
          ))}
        </div>
        {job.minExperienceYears > 0 && <p>Expérience minimale : {job.minExperienceYears} an(s)</p>}
        {user && <Link className="btn ghost" to={`/chat?offre=${job.id}`}>Poser une question sur cette offre</Link>}
      </article>

      <aside className="card">
        <h3>Postuler</h3>
        {!user && (
          <p>
            <Link to="/login" state={{ from: `/jobs/${job.id}` }}>
              Connectez-vous
            </Link>{" "}
            ou <Link to="/register">créez un compte</Link> pour postuler.
          </p>
        )}
        {user && user.role !== "CANDIDATE" && (
          <p className="muted">Seuls les comptes candidats peuvent postuler.</p>
        )}
        {user?.role === "CANDIDATE" && (
          <form className="form" onSubmit={submit}>
            {applyError && <div className="alert error">{applyError}</div>}
            <label>
              Votre CV (PDF, 5 Mo max)
              <input type="file" accept="application/pdf,.pdf" onChange={(e) => setFile(e.target.files?.[0] ?? null)} />
            </label>
            <label>
              Lettre de motivation (optionnel)
              <textarea rows={5} value={coverLetter} onChange={(e) => setCoverLetter(e.target.value)} />
            </label>
            <button className="btn" disabled={busy}>
              {busy ? "Envoi…" : "Envoyer ma candidature"}
            </button>
          </form>
        )}
      </aside>
    </div>
  );
}

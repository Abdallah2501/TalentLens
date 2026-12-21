import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { api, errorMessage } from "../api";
import type { Job, JobRequest } from "../types";
import { CONTRACT_TYPES } from "../types";
import PageHeader from "../components/PageHeader";
import { companyApi } from "../companyApi";
import type { Company } from "../companyApi";
import { useAuth } from "../auth";

export default function JobForm() {
  const { id } = useParams();
  const editId = id ? Number(id) : null;
  const { user } = useAuth();
  const [companies, setCompanies] = useState<Company[]>([]);
  const [companyId, setCompanyId] = useState<number | null>(null);
  const navigate = useNavigate();
  const [existing, setExisting] = useState<Job | null>(null);
  const [title, setTitle] = useState("");
  const [description, setDescription] = useState("");
  const [skills, setSkills] = useState("");
  const [minYears, setMinYears] = useState("0");
  const [location, setLocation] = useState("");
  const [contractType, setContractType] = useState("CDI");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (user?.role === "ADMIN") companyApi.list().then(setCompanies).catch(e => setError(errorMessage(e)));
  }, [user?.role]);

  useEffect(() => {
    if (editId === null) return;
    api
      .recruiterJob(editId)
      .then((j) => {
        setExisting(j);
        setTitle(j.title);
        setDescription(j.description);
        setSkills(j.requiredSkills.join(", "));
        setMinYears(String(j.minExperienceYears));
        setLocation(j.location ?? "");
        setContractType(j.contractType ?? "CDI");
        setCompanyId(j.companyId);
      })
      .catch((e) => setError(errorMessage(e)));
  }, [editId]);

  const payload = (): JobRequest => ({
    title,
    description,
    requiredSkills: skills
      .split(/[,;\n]/)
      .map((s) => s.trim())
      .filter(Boolean),
    minExperienceYears: Number(minYears) || 0,
    location,
    contractType,
    companyId,
  });

  const save = async (publish: boolean) => {
    setError("");
    setBusy(true);
    try {
      const saved = editId === null ? await api.createJob(payload()) : await api.updateJob(editId, payload());
      if (publish) await api.publishJob(saved.id);
      navigate("/recruiter/jobs");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const onSubmit = (e: FormEvent) => {
    e.preventDefault();
    save(false);
  };

  const canPublish = editId === null || existing?.status === "DRAFT";

  return (
    <form className="card form" onSubmit={onSubmit}>
      <PageHeader title={editId === null ? "Nouvelle offre" : "Modifier l'offre"} description="Présentez clairement le poste, les compétences attendues et les conditions." />
      {error && <div className="alert error">{error}</div>}
      {user?.role === "ADMIN" && editId === null && <label>Entreprise
        <select required value={companyId ?? ""} onChange={e => setCompanyId(e.target.value ? Number(e.target.value) : null)}>
          <option value="">Choisir une entreprise</option>
          {companies.map(c => <option key={c.id} value={c.id}>{c.name}</option>)}
        </select>
      </label>}
      <label>
        Titre du poste
        <input value={title} onChange={(e) => setTitle(e.target.value)} required maxLength={200} />
      </label>
      <label>
        Description (missions, profil recherché…)
        <textarea rows={8} value={description} onChange={(e) => setDescription(e.target.value)} required />
      </label>
      <label>
        Compétences requises (séparées par des virgules)
        <input value={skills} onChange={(e) => setSkills(e.target.value)} placeholder="Java, Spring Boot, PostgreSQL, Docker" />
      </label>
      <div className="form-row">
        <label>
          Expérience minimale (années)
          <input type="number" min={0} step={0.5} value={minYears} onChange={(e) => setMinYears(e.target.value)} />
        </label>
        <label>
          Localisation
          <input value={location} onChange={(e) => setLocation(e.target.value)} placeholder="Casablanca" />
        </label>
        <label>
          Type de contrat
          <select value={contractType} onChange={(e) => setContractType(e.target.value)}>
            {CONTRACT_TYPES.map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
        </label>
      </div>
      <p className="muted">
        Les compétences requises sont utilisées par l'agent IA pour calculer le score de chaque candidat : listez-les
        avec leur nom exact (ex. « Spring Boot »).
      </p>
      <div className="row">
        <button className="btn" disabled={busy}>
          Enregistrer
        </button>
        {canPublish && (
          <button type="button" className="btn ghost" disabled={busy} onClick={() => save(true)}>
            Enregistrer et publier
          </button>
        )}
      </div>
    </form>
  );
}

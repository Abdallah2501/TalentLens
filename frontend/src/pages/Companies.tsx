import { useCallback, useEffect, useState } from "react";
import type { FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { api, errorMessage, rawFetch, request } from "../api";
import { companyApi } from "../companyApi";
import type { Company, CompanyDocument, CompanyRequest } from "../companyApi";
import type { Job, User } from "../types";
import { useAuth } from "../auth";
import PageHeader from "../components/PageHeader";
import Toast from "../components/Toast";
import EmptyState from "../components/EmptyState";
import LoadingSkeleton from "../components/LoadingSkeleton";

const empty: CompanyRequest = { name: "", description: "", sector: "", address: "", city: "", country: "", website: "", logo: "", contactEmail: "", phone: "" };
const fields: [keyof CompanyRequest, string][] = [
  ["name", "Nom"], ["description", "Description"], ["sector", "Secteur"], ["address", "Adresse"],
  ["city", "Ville"], ["country", "Pays"], ["website", "Site web"], ["logo", "URL du logo"],
  ["contactEmail", "Email de contact"], ["phone", "Téléphone"],
];

export default function Companies() {
  const { user } = useAuth();
  const admin = user?.role === "ADMIN";
  const [companies, setCompanies] = useState<Company[]>([]);
  const [loaded, setLoaded] = useState(false);
  const [users, setUsers] = useState<User[]>([]);
  const [unassigned, setUnassigned] = useState<Job[]>([]);
  const [selected, setSelected] = useState<number | null>(null);
  const [form, setForm] = useState<CompanyRequest>(empty);
  const [recruiter, setRecruiter] = useState("");
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const load = useCallback(() => {
    companyApi.list().then(setCompanies).catch(e => setError(errorMessage(e))).finally(() => setLoaded(true));
    if (admin) api.users().then(setUsers).catch(e => setError(errorMessage(e)));
    if (admin) request<Job[]>("/api/admin/offres-sans-entreprise")
      .then(setUnassigned).catch(e => setError(errorMessage(e)));
  }, [admin]);
  useEffect(load, [load]);
  const save = async (e: FormEvent) => {
    e.preventDefault(); setError("");
    try { await companyApi.save(form, selected ?? undefined); setNotice("Entreprise enregistrée."); setSelected(null); setForm(empty); load(); }
    catch (e) { setError(errorMessage(e)); }
  };
  const remove = async (id: number) => {
    if (!window.confirm("Supprimer cette entreprise ?")) return;
    try { await companyApi.remove(id); load(); } catch (e) { setError(errorMessage(e)); }
  };
  const assign = async () => {
    if (!selected || !recruiter) return;
    try { await companyApi.assign(selected, Number(recruiter)); setRecruiter(""); load(); }
    catch (e) { setError(errorMessage(e)); }
  };
  const assignOffer = async (id: number) => {
    if (!selected) return;
    try {
      await rawFetch(`/api/admin/entreprises/${selected}/offres/${id}`, { method: "PUT" }); load();
    } catch (e) { setError(errorMessage(e)); }
  };
  return <>
    <PageHeader title="Entreprises" description="Découvrez les entreprises et leurs opportunités." />
    {notice && <Toast message={notice} onDismiss={() => setNotice("")} />}
    {error && <div className="alert error">{error}</div>}
    {admin && <form className="card form" onSubmit={save}>
      <h3>{selected ? "Modifier l’entreprise" : "Ajouter une entreprise"}</h3>
      <div className="form-row">{fields.map(([key, label]) => <label key={key}>{label}
        {key === "description" ? <textarea value={form[key] ?? ""} onChange={e => setForm({ ...form, [key]: e.target.value })} />
          : <input required={key === "name"} type={key === "contactEmail" ? "email" : "text"} value={form[key] ?? ""} onChange={e => setForm({ ...form, [key]: e.target.value })} />}
      </label>)}</div>
      <div className="row"><button className="btn">Enregistrer</button>
        {selected && <button type="button" className="btn ghost" onClick={() => { setSelected(null); setForm(empty); }}>Annuler</button>}</div>
      {selected && <div className="row"><label>Associer un recruteur
        <select value={recruiter} onChange={e => setRecruiter(e.target.value)}><option value="">Choisir</option>
          {users.filter(u => u.role === "RECRUITER" && (!u.companyId || u.companyId === selected)).map(u => <option key={u.id} value={u.id}>{u.fullName} · {u.email}</option>)}
        </select></label><button type="button" className="btn ghost" onClick={assign} disabled={!recruiter}>Associer</button></div>}
      {selected && unassigned.length > 0 && <div><h4>Anciennes offres sans entreprise</h4>
        {unassigned.map(j => <div className="row" key={j.id}><span>{j.title}</span>
          <button type="button" className="btn ghost" onClick={() => assignOffer(j.id)}>Associer</button></div>)}
      </div>}
    </form>}
    <div className="company-grid">{companies.map(c => <article className="card" key={c.id}>
      {c.logo && (c.logo.startsWith("https://") || c.logo.startsWith("http://")) && <img className="company-logo" src={c.logo} alt="" />}
      <h3><Link to={`/entreprises/${c.id}`}>{c.name}</Link></h3><p className="muted">{[c.sector, c.city, c.country].filter(Boolean).join(" · ")}</p>
      <p>{c.description}</p>
      {admin && <div className="row">
        <button className="btn ghost" onClick={() => { setSelected(c.id); setForm(c); setRecruiter(""); window.scrollTo({ top: 0, behavior: "smooth" }); }}>Modifier / recruteurs</button>
        <Link className="btn ghost" to={`/admin/documents/${c.id}`}>Documents</Link>
        <button className="btn ghost" onClick={() => remove(c.id)}>Supprimer</button>
      </div>}
    </article>)}</div>
    {!loaded && <LoadingSkeleton label="Chargement des entreprises…" />}
    {loaded && !error && !companies.length && <EmptyState title="Aucune entreprise enregistrée" description={admin ? "Utilisez le formulaire pour ajouter une entreprise." : "Les entreprises apparaîtront ici lorsqu’elles seront disponibles."} />}
  </>;
}

export function CompanyDetail() {
  const { id } = useParams();
  const [company, setCompany] = useState<Company | null>(null);
  const [jobs, setJobs] = useState<Job[]>([]);
  const [error, setError] = useState("");
  useEffect(() => {
    if (!id) return;
    companyApi.get(Number(id)).then(setCompany).catch(e => setError(errorMessage(e)));
    request<Job[]>(`/api/entreprises/${id}/offres`).then(setJobs).catch(e => setError(errorMessage(e)));
  }, [id]);
  return <><PageHeader title={company?.name ?? "Entreprise"} description={company?.sector ?? ""} />
    {error && <div className="alert error">{error}</div>}
    {company && <div className="card">{company.logo && (company.logo.startsWith("https://") || company.logo.startsWith("http://")) && <img className="company-logo" src={company.logo} alt="" />}<p>{company.description}</p><p>{[company.address, company.city, company.country].filter(Boolean).join(", ")}</p>
      <p>{company.contactEmail} {company.phone}</p>{company.website && <p>{company.website}</p>}</div>}
    <h3>Offres publiées</h3>{jobs.map(j => <div className="card" key={j.id}><Link to={`/jobs/${j.id}`}>{j.title}</Link> · {j.location}</div>)}
    {!jobs.length && <p className="muted">Aucune offre publiée.</p>}
  </>;
}

export function CompanyDocuments() {
  const { id } = useParams();
  const companyId = Number(id);
  const [company, setCompany] = useState<Company | null>(null);
  const [docs, setDocs] = useState<CompanyDocument[]>([]);
  const [files, setFiles] = useState<FileList | null>(null);
  const [visible, setVisible] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const load = useCallback(() => {
    companyApi.documents(companyId).then(setDocs).catch(e => setError(errorMessage(e)));
  }, [companyId]);
  useEffect(() => { companyApi.get(companyId).then(setCompany).catch(e => setError(errorMessage(e))); load(); }, [companyId, load]);
  useEffect(() => {
    if (!docs.some(d => d.status === "EN_ATTENTE" || d.status === "EN_COURS")) return;
    const timer = setInterval(load, 4000); return () => clearInterval(timer);
  }, [docs, load]);
  const upload = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault(); if (!files?.length) return;
    const form = e.currentTarget; setBusy(true); setError("");
    try { for (const file of Array.from(files)) await companyApi.upload(companyId, file, visible); form.reset(); setFiles(null); load(); }
    catch (e) { setError(errorMessage(e)); load(); } finally { setBusy(false); }
  };
  const action = async (fn: () => Promise<unknown>) => {
    setError(""); try { await fn(); load(); } catch (e) { setError(errorMessage(e)); }
  };
  return <><PageHeader title={`Documents · ${company?.name ?? ""}`} description="Import et suivi de l’indexation documentaire." />
    <Link to="/entreprises">Retour aux entreprises</Link>
    {error && <div className="alert error">{error}</div>}
    <form className="card form" onSubmit={upload}><label>Documents PDF, DOCX, TXT ou MD
      <input type="file" accept=".pdf,.docx,.txt,.md" multiple required onChange={e => setFiles(e.target.files)} /></label>
      <label className="check-label"><input type="checkbox" checked={visible} onChange={e => setVisible(e.target.checked)} /> Accessible aux candidats</label>
      <button className="btn" disabled={busy}>{busy ? "Import…" : "Importer"}</button>
    </form>
    {docs.map(d => <div className="card" key={d.id}><h3>{d.name}</h3>
      <p>{d.status} · {(d.sizeBytes / 1024).toFixed(0)} Ko · {d.publicAccess ? "Public" : "Interne"} · version {d.version}</p>
      {d.errorMessage && <p className="alert error">{d.errorMessage}</p>}
      <div className="row">
        <button className="btn ghost" onClick={() => action(() => companyApi.openDocument(d.id, d.name))}>Télécharger</button>
        <button className="btn ghost" onClick={() => action(() => companyApi.reindex(d.id))}>Réindexer</button>
        <label className="replace-file btn ghost">Remplacer<input type="file" accept=".pdf,.docx,.txt,.md" onChange={e => {
          const file = e.target.files?.[0]; if (file) action(() => companyApi.replace(d.id, file, d.publicAccess));
        }} /></label>
        <button className="btn ghost" onClick={() => { if (window.confirm("Supprimer ce document ?")) action(() => companyApi.deleteDocument(d.id)); }}>Supprimer</button>
      </div></div>)}
  </>;
}


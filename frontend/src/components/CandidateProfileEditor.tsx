import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import { api, errorMessage } from "../api";
import type { CandidateProfile, CandidateProfileRequest, ProfileCompetency, ProfileDiploma, ProfileExperience, ProfileTraining } from "../types";
import Toast from "./Toast";
import LoadingSkeleton from "./LoadingSkeleton";

const empty: CandidateProfileRequest = { experiences: [], diplomas: [], trainings: [], competencies: [] };

export default function CandidateProfileEditor() {
  const [profile, setProfile] = useState<CandidateProfile | null>(null);
  const [draft, setDraft] = useState<CandidateProfileRequest>(empty);
  const [error, setError] = useState("");
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api.candidateProfile().then((value) => {
      setProfile(value);
      setDraft({ experiences: value.experiences, diplomas: value.diplomas, trainings: value.trainings, competencies: value.competencies });
    }).catch((e) => setError(errorMessage(e)));
  }, []);

  const updateAt = <T,>(key: keyof CandidateProfileRequest, index: number, patch: Partial<T>) => {
    setDraft((current) => ({ ...current, [key]: (current[key] as T[]).map((item, i) => i === index ? { ...item, ...patch } : item) }));
    setSaved(false);
  };
  const removeAt = (key: keyof CandidateProfileRequest, index: number) => {
    setDraft((current) => ({ ...current, [key]: (current[key] as unknown[]).filter((_, i) => i !== index) }));
    setSaved(false);
  };
  const add = (key: keyof CandidateProfileRequest, value: ProfileExperience | ProfileDiploma | ProfileTraining | ProfileCompetency) => {
    setDraft((current) => ({ ...current, [key]: [...(current[key] as unknown[]), value] }));
    setSaved(false);
  };

  const save = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true); setError(""); setSaved(false);
    try {
      const updated = await api.updateCandidateProfile(draft);
      setProfile(updated);
      setDraft({ experiences: updated.experiences, diplomas: updated.diplomas, trainings: updated.trainings, competencies: updated.competencies });
      setSaved(true);
    } catch (e) { setError(errorMessage(e)); }
    finally { setBusy(false); }
  };

  if (!profile && !error) return <LoadingSkeleton label="Chargement du profil…" />;

  return (
    <section className="card candidate-profile">
      <div className="row between">
        <div><h2>Profil professionnel</h2><p className="muted">Ces informations enrichissent votre profil et ne sont pas recopiées dans chaque candidature.</p></div>
        {profile?.extractedAt && <small className="muted">Prérempli à partir d’un CV</small>}
      </div>
      {error && <div className="alert error" role="alert">{error}</div>}
      <form className="form" onSubmit={save}>
        <details open>
          <summary>Expériences ({draft.experiences.length})</summary>
          <div className="profile-list">
            {draft.experiences.map((item, i) => <fieldset className="profile-entry" key={item.id ?? i}>
              <div className="form-row">
                <label>Poste<input required value={item.position} onChange={(e) => updateAt<ProfileExperience>("experiences", i, { position: e.target.value })} /></label>
                <label>Entreprise<input value={item.company ?? ""} onChange={(e) => updateAt<ProfileExperience>("experiences", i, { company: e.target.value || null })} /></label>
                <label>Début<input type="date" value={item.startDate ?? ""} onChange={(e) => updateAt<ProfileExperience>("experiences", i, { startDate: e.target.value || null })} /></label>
                <label>Fin<input type="date" disabled={item.current} value={item.endDate ?? ""} onChange={(e) => updateAt<ProfileExperience>("experiences", i, { endDate: e.target.value || null })} /></label>
              </div>
              <label className="inline"><input type="checkbox" checked={item.current} onChange={(e) => updateAt<ProfileExperience>("experiences", i, { current: e.target.checked, endDate: null })} /> Poste actuel</label>
              <label>Description<textarea rows={3} value={item.description ?? ""} onChange={(e) => updateAt<ProfileExperience>("experiences", i, { description: e.target.value || null })} /></label>
              <button className="btn small ghost" type="button" onClick={() => removeAt("experiences", i)}>Supprimer cette expérience</button>
            </fieldset>)}
            <button className="btn small ghost" type="button" onClick={() => add("experiences", { position: "", company: null, description: null, startDate: null, endDate: null, current: false })}>+ Ajouter une expérience</button>
          </div>
        </details>

        <details>
          <summary>Diplômes ({draft.diplomas.length})</summary>
          <div className="profile-list">
            {draft.diplomas.map((item, i) => <fieldset className="profile-entry" key={item.id ?? i}>
              <div className="form-row">
                <label>Intitulé<input required value={item.title} onChange={(e) => updateAt<ProfileDiploma>("diplomas", i, { title: e.target.value })} /></label>
                <label>Établissement<input value={item.institution ?? ""} onChange={(e) => updateAt<ProfileDiploma>("diplomas", i, { institution: e.target.value || null })} /></label>
                <label>Domaine<input value={item.field ?? ""} onChange={(e) => updateAt<ProfileDiploma>("diplomas", i, { field: e.target.value || null })} /></label>
                <label>Niveau<input value={item.level ?? ""} onChange={(e) => updateAt<ProfileDiploma>("diplomas", i, { level: e.target.value || null })} /></label>
                <label>Année d’obtention<input type="number" min="1950" max="2100" value={item.graduationYear ?? ""} onChange={(e) => updateAt<ProfileDiploma>("diplomas", i, { graduationYear: e.target.value ? Number(e.target.value) : null })} /></label>
              </div>
              <button className="btn small ghost" type="button" onClick={() => removeAt("diplomas", i)}>Supprimer ce diplôme</button>
            </fieldset>)}
            <button className="btn small ghost" type="button" onClick={() => add("diplomas", { title: "", institution: null, field: null, level: null, graduationYear: null })}>+ Ajouter un diplôme</button>
          </div>
        </details>

        <details>
          <summary>Formations ({draft.trainings.length})</summary>
          <div className="profile-list">
            {draft.trainings.map((item, i) => <fieldset className="profile-entry" key={item.id ?? i}>
              <div className="form-row">
                <label>Intitulé<input required value={item.title} onChange={(e) => updateAt<ProfileTraining>("trainings", i, { title: e.target.value })} /></label>
                <label>Organisme<input value={item.provider ?? ""} onChange={(e) => updateAt<ProfileTraining>("trainings", i, { provider: e.target.value || null })} /></label>
                <label>Début<input type="date" value={item.startDate ?? ""} onChange={(e) => updateAt<ProfileTraining>("trainings", i, { startDate: e.target.value || null })} /></label>
                <label>Fin<input type="date" value={item.endDate ?? ""} onChange={(e) => updateAt<ProfileTraining>("trainings", i, { endDate: e.target.value || null })} /></label>
              </div>
              <label>Description<textarea rows={2} value={item.description ?? ""} onChange={(e) => updateAt<ProfileTraining>("trainings", i, { description: e.target.value || null })} /></label>
              <button className="btn small ghost" type="button" onClick={() => removeAt("trainings", i)}>Supprimer cette formation</button>
            </fieldset>)}
            <button className="btn small ghost" type="button" onClick={() => add("trainings", { title: "", provider: null, description: null, startDate: null, endDate: null })}>+ Ajouter une formation</button>
          </div>
        </details>

        <details>
          <summary>Compétences ({draft.competencies.length})</summary>
          <div className="profile-list">
            {draft.competencies.map((item, i) => <div className="form-row profile-entry" key={item.id ?? i}>
              <label>Compétence<input required value={item.name} onChange={(e) => updateAt<ProfileCompetency>("competencies", i, { name: e.target.value })} /></label>
              <label>Niveau<input placeholder="Débutant, intermédiaire, avancé…" value={item.level ?? ""} onChange={(e) => updateAt<ProfileCompetency>("competencies", i, { level: e.target.value || null })} /></label>
              <button className="btn small ghost" type="button" onClick={() => removeAt("competencies", i)}>Supprimer</button>
            </div>)}
            <button className="btn small ghost" type="button" onClick={() => add("competencies", { name: "", level: null })}>+ Ajouter une compétence</button>
          </div>
        </details>
        {saved && <Toast message="Profil enregistré." onDismiss={() => setSaved(false)} />}
        <button className="btn" disabled={busy || !profile}>{busy ? "Enregistrement…" : "Enregistrer le profil"}</button>
      </form>
    </section>
  );
}

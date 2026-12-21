import { useCallback, useEffect, useState } from "react";
import type { FormEvent } from "react";
import { Link } from "react-router-dom";
import { api, errorMessage } from "../api";
import { formatDay } from "../components/Badges";
import type { Job, JobSearchFilters } from "../types";
import { CONTRACT_TYPES } from "../types";
import Icon from "../components/Icon";
import LoadingSkeleton from "../components/LoadingSkeleton";

const EMPTY_FILTERS: JobSearchFilters = {
  q: "",
  location: "",
  contractType: "",
  maxExperience: "",
  skill: "",
};

export default function Jobs() {
  const [filters, setFilters] = useState<JobSearchFilters>(EMPTY_FILTERS);
  const [activeFilters, setActiveFilters] = useState<JobSearchFilters>(EMPTY_FILTERS);
  const [jobs, setJobs] = useState<Job[] | null>(null);
  const [error, setError] = useState("");
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const load = useCallback(async (criteria: JobSearchFilters, pageNumber: number) => {
    setError("");
    setJobs(null);
    try {
      const result = await api.searchJobs(criteria, pageNumber);
      setJobs(result.content);
      setPage(result.number);
      setTotalPages(result.totalPages);
      setTotalElements(result.totalElements);
    } catch (err) {
      setError(errorMessage(err));
      setJobs([]);
      setTotalPages(0);
      setTotalElements(0);
    }
  }, []);

  useEffect(() => {
    void load(activeFilters, page);
  }, [activeFilters, page, load]);

  const updateFilter = (key: keyof JobSearchFilters, value: string) => {
    setFilters((current) => ({ ...current, [key]: value }));
  };

  const submit = (event: FormEvent) => {
    event.preventDefault();
    setPage(0);
    setActiveFilters({ ...filters });
  };

  const reset = () => {
    setFilters(EMPTY_FILTERS);
    setPage(0);
    setActiveFilters({ ...EMPTY_FILTERS });
  };

  const hasActiveFilters = Object.values(activeFilters).some((value) => value.trim() !== "");

  return (
    <div className="jobs-page">
      <section className="jobs-hero">
        <div className="jobs-hero-content">
          <span className="hero-eyebrow">CARRIÈRES · OPPORTUNITÉS</span>
          <h1>Le prochain chapitre<br />de votre carrière commence ici.</h1>
          <p>Explorez des postes qui correspondent à vos compétences et à vos ambitions.</p>
        </div>
      </section>

      <form className="jobs-filter-panel" onSubmit={submit} aria-label="Filtres des offres">
        <div className="jobs-search-row">
          <label className="jobs-field jobs-keyword-field">
            <span>Poste ou mot-clé</span>
            <input
              type="search"
              value={filters.q}
              onChange={(event) => updateFilter("q", event.target.value)}
              placeholder="Ex. développeur Java"
            />
          </label>
          <label className="jobs-field">
            <span>Ville ou région</span>
            <input
              value={filters.location}
              onChange={(event) => updateFilter("location", event.target.value)}
              placeholder="Ex. Casablanca"
            />
          </label>
          <button className="btn jobs-search-button" type="submit"><Icon name="search" /> Rechercher</button>
        </div>

        <div className="jobs-filter-divider" />

        <div className="jobs-filter-grid">
          <label className="jobs-field">
            <span>Type de contrat</span>
            <select value={filters.contractType} onChange={(event) => updateFilter("contractType", event.target.value)}>
              <option value="">Tous les contrats</option>
              {CONTRACT_TYPES.map((type) => <option key={type} value={type}>{type}</option>)}
            </select>
          </label>
          <label className="jobs-field">
            <span>Expérience maximale demandée</span>
            <select value={filters.maxExperience} onChange={(event) => updateFilter("maxExperience", event.target.value)}>
              <option value="">Indifférent</option>
              <option value="0">Aucune expérience</option>
              <option value="1">1 an ou moins</option>
              <option value="3">3 ans ou moins</option>
              <option value="5">5 ans ou moins</option>
            </select>
          </label>
          <label className="jobs-field">
            <span>Compétence</span>
            <input
              value={filters.skill}
              onChange={(event) => updateFilter("skill", event.target.value)}
              placeholder="Ex. React, SQL…"
            />
          </label>
          <div className="jobs-filter-actions">
            <button className="btn ghost jobs-reset-button" type="button" onClick={reset} disabled={!hasActiveFilters && Object.values(filters).every((value) => !value)}>
              Effacer les filtres
            </button>
          </div>
        </div>
      </form>

      {error && <div className="alert error" role="alert">{error}</div>}

      <section className="jobs-results" aria-live="polite">
        <div className="jobs-results-heading">
          <div>
            <p className="results-kicker">VOTRE RECHERCHE</p>
            <h2>Offres disponibles</h2>
          </div>
          {jobs !== null && !error && (
            <span className="results-count">
              {totalElements} {totalElements === 1 ? "opportunité" : "opportunités"}
            </span>
          )}
        </div>

        {jobs === null && <LoadingSkeleton label="Recherche des offres…" />}
        {jobs && jobs.length === 0 && !error && (
          <div className="jobs-empty-state">
            <span className="empty-mark"><Icon name="search" /></span>
            <h3>Aucune offre ne correspond à ces critères</h3>
            <p>Essayez un autre mot-clé ou élargissez vos filtres.</p>
            <button className="btn ghost" type="button" onClick={reset}>Réinitialiser la recherche</button>
          </div>
        )}

        <div className="jobs-grid">
          {jobs?.map((job) => (
            <details key={job.id} className="opportunity-card">
              <summary>
                <div className="opportunity-topline">
                  <span className="opportunity-contract">{job.contractType || "Opportunité"}</span>
                  <span className="opportunity-date">{formatDay(job.publishedAt)}</span>
                </div>
                <h3>{job.title}</h3>
                <p className="opportunity-company">{job.recruiterName || "Entreprise recruteuse"}</p>
                <div className="opportunity-meta">
                  <span>{job.location || "Lieu à définir"}</span>
                  <span>{job.minExperienceYears > 0 ? `${job.minExperienceYears} an(s) d’expérience min.` : "Débutant accepté"}</span>
                </div>
                <div className="opportunity-skills">
                  {job.requiredSkills.slice(0, 4).map((skill) => <span className="skill-tag" key={skill}>{skill}</span>)}
                  {job.requiredSkills.length > 4 && <span className="skill-tag skill-more">+{job.requiredSkills.length - 4}</span>}
                </div>
                <div className="opportunity-bottom">
                  <span className="opportunity-prompt"><span className="when-closed">Aperçu rapide</span><span className="when-open">Réduire l’aperçu</span></span>
                  <span className="opportunity-arrow"><Icon name="chevron-down" /></span>
                </div>
              </summary>
              <div className="opportunity-expanded">
                <p>{job.description}</p>
                <Link to={`/jobs/${job.id}`} className="btn opportunity-cta">Ouvrir l’offre complète <Icon name="arrow-up-right" /></Link>
              </div>
            </details>
          ))}
        </div>

        {totalPages > 1 && (
          <nav className="jobs-pagination" aria-label="Pagination des offres">
            <button className="btn ghost" disabled={page === 0 || jobs === null} onClick={() => setPage((current) => Math.max(0, current - 1))}>
              Précédent
            </button>
            <span>Page <strong>{page + 1}</strong> sur {totalPages}</span>
            <button className="btn ghost" disabled={page + 1 >= totalPages || jobs === null} onClick={() => setPage((current) => current + 1)}>
              Suivant
            </button>
          </nav>
        )}
      </section>
    </div>
  );
}

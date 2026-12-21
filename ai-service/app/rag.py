"""Pipeline RAG de matching : retrieval des preuves dans le CV + score + explication."""
import re

from . import config, extraction, llm, store
from .schemas import Evidence, MatchRequest, MatchResponse, ScoreBreakdown

# Calibration de la similarité cosinus du modèle MiniLM : ~0.20 = sans rapport, ~0.60 = très proche.
SIM_LOW, SIM_HIGH = config.SIM_LOW, config.SIM_HIGH


def _rescale(sim: float) -> float:
    if SIM_HIGH <= SIM_LOW:
        raise ValueError("SIM_HIGH doit être supérieur à SIM_LOW.")
    return max(0.0, min(1.0, (sim - SIM_LOW) / (SIM_HIGH - SIM_LOW)))


def _responsibilities(job) -> list[str]:
    """Phrases de la description de l'offre (missions/exigences) utilisées pour le retrieval."""
    sentences = [s.strip() for s in re.split(r"[.\n;•]+", job.description) if len(s.strip()) > 25]
    return sentences[:8] or [job.title]


def _line_with(chunks: list[str], skill: str) -> str | None:
    """Ligne exacte du CV qui mentionne la compétence (preuve littérale)."""
    pattern = re.compile(rf"(?<![\w.+#]){re.escape(skill)}(?![\w+#])", re.IGNORECASE)
    for chunk in chunks:
        for line in chunk.split("\n"):
            if pattern.search(line):
                return line.strip()
    return None


def _match_required_skills(resume_id: int, chunks: list[str], required_skills: list[str], resume_hash: str | None = None):
    """Matche les exigences de l'offre sans dépendre du catalogue statique de compétences.

    Les mentions littérales sont prioritaires. Pour les synonymes, traductions et
    formulations proches, on recherche les passages du CV avec les embeddings RAG.
    """
    known_skills = {s.casefold() for s in extraction.extract_skills("\n".join(chunks))}
    matched: list[str] = []
    missing: list[str] = []
    confidences: list[float] = []
    evidence: list[Evidence] = []

    for raw_skill in required_skills:
        skill = extraction.normalize_skill(raw_skill)
        literal_line = _line_with(chunks, skill)
        if skill.casefold() in known_skills or literal_line:
            matched.append(skill)
            confidences.append(1.0)
            passage = literal_line or next(
                (chunk for chunk in chunks if skill.casefold() in chunk.casefold()), None
            )
            if passage:
                evidence.append(Evidence(
                    requirement=f"{skill} (mention dans le CV)",
                    passage=passage.strip(),
                    similarity=1.0,
                ))
            continue

        # Le modèle multilingue compare aussi les formulations équivalentes dans
        # des domaines différents, par exemple « Google Analytics » et « GA4 ».
        hits = store.search(resume_id, f"Compétence professionnelle : {skill}", k=3, resume_hash=resume_hash)
        if not hits:
            confidences.append(0.0)
            missing.append(skill)
            continue

        passage, cosine = max(
            hits,
            key=lambda hit: 0.7 * _rescale(hit[1]) + 0.3 * _lexical_score(skill, hit[0]),
        )
        confidence = _rescale(cosine)
        confidences.append(confidence)
        if confidence >= config.SKILL_MATCH_THRESHOLD:
            matched.append(skill)
            evidence.append(Evidence(
                requirement=f"{skill} (correspondance sémantique)",
                passage=passage.strip(),
                similarity=round(confidence, 3),
            ))
        else:
            missing.append(skill)

    score = sum(confidences) / len(confidences) if confidences else 1.0
    return matched, missing, score, evidence


def _lexical_score(query: str, passage: str) -> float:
    """Recouvrement lexical pondéré léger, complémentaire au retrieval vectoriel."""
    tokens = {t for t in re.findall(r"[\w+#.]+", query.lower()) if len(t) > 2}
    if not tokens:
        return 0.0
    words = set(re.findall(r"[\w+#.]+", passage.lower()))
    return len(tokens & words) / len(tokens)


def match(req: MatchRequest) -> MatchResponse:
    job = req.job
    chunks = store.load_chunks(req.resume_id, req.resume_hash)
    if not chunks:
        raise ValueError("CV non indexé : appeler /index-resume d'abord.")
    cv_text = "\n".join(chunks)

    # 1) Compétences : mentions littérales + équivalences vectorielles par exigence.
    matched, missing, skills_score, skill_evidence = _match_required_skills(
        req.resume_id, chunks, job.required_skills, req.resume_hash
    )

    # 2) Retrieval sémantique : meilleur passage du CV pour chaque mission de l'offre
    sem_evidence: list[Evidence] = []
    for r in _responsibilities(job):
        hits = store.search(req.resume_id, r, k=3, resume_hash=req.resume_hash)
        if hits:
            passage, cosine = max(hits, key=lambda hit: 0.65 * _rescale(hit[1]) + 0.35 * _lexical_score(r, hit[0]))
            hybrid = 0.65 * _rescale(cosine) + 0.35 * _lexical_score(r, passage)
            sem_evidence.append(Evidence(requirement=r, passage=passage, similarity=round(hybrid, 3)))
    rescaled = [e.similarity for e in sem_evidence]
    semantic_score = sum(rescaled) / len(rescaled) if rescaled else 0.0

    # 3) Expérience : None si non déterminable (alors non pénalisée, poids redistribués)
    years = extraction.extract_experience_years(cv_text)
    if job.min_experience_years <= 0:
        exp_score: float | None = 1.0
    elif years is None:
        exp_score = None
    else:
        exp_score = min(1.0, years / job.min_experience_years)

    ws, wm, we = config.W_SKILLS, config.W_SEMANTIC, config.W_EXPERIENCE
    active_we = 0.0 if exp_score is None else we
    total_weight = ws + wm + active_we
    if total_weight <= 0:
        raise ValueError("La somme des poids de score doit être positive.")
    weighted = ws * skills_score + wm * semantic_score
    if exp_score is not None:
        weighted += we * exp_score
    score = 100 * weighted / total_weight

    top_sem = sorted(sem_evidence, key=lambda e: e.similarity, reverse=True)[:3]
    evidence = skill_evidence[:3] + top_sem

    explanation = llm.explain(job, score, matched, missing, evidence)
    if exp_score is None:
        explanation += " (Expérience non déterminée automatiquement : critère non pénalisé, à vérifier par le recruteur.)"

    return MatchResponse(
        resume_id=req.resume_id,
        score=round(score, 1),
        breakdown=ScoreBreakdown(
            skills=round(skills_score, 3),
            semantic=round(semantic_score, 3),
            experience=None if exp_score is None else round(exp_score, 3),
        ),
        matched_skills=matched,
        missing_skills=missing,
        evidence=evidence,
        explanation=explanation,
    )

"""Génération de l'explication (partie « G » du RAG). Le fournisseur est interchangeable."""
import httpx

from . import config
from .schemas import Evidence, JobOffer

SYSTEM = (
    "Tu es un assistant RH. Tu expliques un score de compatibilité candidat/offre en français, "
    "en 5 à 8 lignes, uniquement à partir des éléments fournis. N'invente aucune information "
    "absente des extraits du CV. Indique les points forts, les manques et une recommandation "
    "(l'humain décide). Ne tiens compte d'aucun critère personnel (âge, genre, origine, etc.)."
)


def _prompt(job: JobOffer, score: float, matched: list[str], missing: list[str], evidence: list[Evidence]) -> str:
    ev = "\n".join(f"- Exigence: {e.requirement}\n  Extrait du CV: {e.passage[:300]}" for e in evidence)
    return (
        f"Offre: {job.title}\nCompétences requises: {', '.join(job.required_skills)}\n"
        f"Expérience minimale: {job.min_experience_years} ans\n\n"
        f"Score: {score:.0f}/100\nCompétences trouvées: {', '.join(matched) or 'aucune'}\n"
        f"Compétences manquantes: {', '.join(missing) or 'aucune'}\n\nExtraits du CV:\n{ev}"
    )


def template_explanation(score: float, matched: list[str], missing: list[str]) -> str:
    txt = f"Score de compatibilité : {score:.0f}/100. "
    txt += f"Compétences requises présentes : {', '.join(matched)}. " if matched else "Aucune compétence requise détectée. "
    if missing:
        txt += f"Compétences manquantes : {', '.join(missing)}."
    return txt


def explain(job: JobOffer, score: float, matched: list[str], missing: list[str], evidence: list[Evidence]) -> str:
    fallback = template_explanation(score, matched, missing)
    prompt = _prompt(job, score, matched, missing, evidence)
    try:
        if config.LLM_PROVIDER == "anthropic" and config.ANTHROPIC_API_KEY:
            r = httpx.post(
                "https://api.anthropic.com/v1/messages",
                headers={"x-api-key": config.ANTHROPIC_API_KEY, "anthropic-version": "2023-06-01"},
                json={"model": config.ANTHROPIC_MODEL, "max_tokens": 600, "system": SYSTEM,
                      "messages": [{"role": "user", "content": prompt}]},
                timeout=60,
            )
            r.raise_for_status()
            return r.json()["content"][0]["text"].strip()
        if config.LLM_PROVIDER == "ollama":
            r = httpx.post(
                f"{config.OLLAMA_URL}/api/chat",
                json={"model": config.OLLAMA_MODEL, "stream": False,
                      "messages": [{"role": "system", "content": SYSTEM}, {"role": "user", "content": prompt}]},
                timeout=120,
            )
            r.raise_for_status()
            return r.json()["message"]["content"].strip()
    except Exception:
        pass  # on retombe sur l'explication par gabarit
    return fallback

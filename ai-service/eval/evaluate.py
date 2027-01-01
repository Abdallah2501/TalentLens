"""Évaluation hors ligne du moteur actuel; nécessite PostgreSQL/pgvector et le modèle d'embeddings."""
import json
import os
import sys
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

EVAL = Path(__file__).resolve().parent


def evaluation_database_url():
    database_url = os.getenv("TALENTLENS_EVAL_DATABASE_URL", "")
    if not database_url:
        raise SystemExit("Définir TALENTLENS_EVAL_DATABASE_URL vers une base dédiée de test (*_test ou *_eval).")
    database_name = urlparse(database_url).path.rsplit("/", 1)[-1].lower()
    if not (database_name.endswith("_test") or database_name.endswith("_eval")):
        raise SystemExit("Refus d’écrire les CV synthétiques : le nom de base doit finir par _test ou _eval.")
    return database_url


def ndcg(ranking, predicted, k=5):
    rel = {name: len(ranking) - i for i, name in enumerate(ranking)}
    dcg = sum((2 ** rel.get(name, 0) - 1) / __import__('math').log2(i + 2) for i, name in enumerate(predicted[:k]))
    ideal = sum((2 ** rel.get(name, 0) - 1) / __import__('math').log2(i + 2) for i, name in enumerate(ranking[:k]))
    return dcg / ideal if ideal else 0


def spearman(expected, predicted):
    n = len(expected)
    a, b = {x: i + 1 for i, x in enumerate(expected)}, {x: i + 1 for i, x in enumerate(predicted)}
    d2 = sum((a[x] - b[x]) ** 2 for x in expected)
    return 1 - 6 * d2 / (n * (n * n - 1)) if n > 1 else 1.0


def main():
    os.environ["DATABASE_URL"] = evaluation_database_url()

    from app import extraction, rag, store  # noqa: E402
    from app.schemas import JobOffer, MatchRequest  # noqa: E402

    truth = json.loads((EVAL / "ground_truth.json").read_text(encoding="utf-8"))
    profiles = {}
    for i, path in enumerate(sorted((EVAL / "cvs").glob("*.txt")), start=910000):
        text = path.read_text(encoding="utf-8")
        profiles[path.stem] = (i, text)
        store.save_chunks(i, extraction.chunk_text(text, size=260, overlap=40))
    rank_rows = []
    tp = fp = fn = 0
    for name, (_, text) in profiles.items():
        predicted = {s.lower() for s in extraction.extract_skills(text)}
        expected = {s.lower() for s in truth["cv_skills"][name]}
        tp += len(predicted & expected)
        fp += len(predicted - expected)
        fn += len(expected - predicted)
    for job in truth["jobs"]:
        scored = []
        for name, (resume_id, text) in profiles.items():
            result = rag.match(MatchRequest(resume_id=resume_id, job=JobOffer(
                title=job["title"], description=job["description"], required_skills=job["skills"],
                min_experience_years=job["min_experience_years"])))
            scored.append((name, result.score))
        expected = job["ranking"]
        predicted = [name for name, _ in sorted(scored, key=lambda x: x[1], reverse=True)]
        rank_rows.append((job["id"], spearman(expected, predicted), ndcg(expected, predicted)))
    p = tp / (tp + fp) if tp + fp else 1
    r = tp / (tp + fn) if tp + fn else 1
    report = ["# Évaluation du moteur de matching", "", "Corpus synthétique : 12 CV texte (FR/EN), 3 offres, ordre de pertinence annoté manuellement. Les métriques sont calculées sur l'extraction des compétences des CV et sur le classement du score final.", "", "## Extraction de compétences", "", "| Offre | Précision | Rappel |", "|---|---:|---:|"]
    report += [f"| 12 CV annotés | {p:.3f} | {r:.3f} |", "", "## Classement", "", "| Offre | Spearman ρ | NDCG@5 |", "|---|---:|---:|"]
    report += [f"| {j} | {a:.3f} | {b:.3f} |" for j, a, b in rank_rows]
    report += ["", "## Réglages et limites", "", f"Poids configurés : compétences {rag.config.W_SKILLS:.2f}, sémantique {rag.config.W_SEMANTIC:.2f}, expérience {rag.config.W_EXPERIENCE:.2f}; calibration cosinus {rag.SIM_LOW:.2f}–{rag.SIM_HIGH:.2f}. Le retrieval hybride combine 65 % de similarité calibrée et 35 % de recouvrement lexical avant de moyenner les missions. Ces valeurs sont des valeurs initiales explicites, pas une optimisation sur ce petit corpus. Les résultats reflètent des CV synthétiques et ne prédisent pas la performance sur de vrais dossiers.", "", "Les identités ne sont pas utilisées par la fonction de score. Une revue humaine reste nécessaire; le score ne prend aucune décision de recrutement.", ""]
    (EVAL / "report.md").write_text("\n".join(report), encoding="utf-8")
    print(f"Rapport écrit: {EVAL / 'report.md'} | précision={p:.3f}, rappel={r:.3f}")


if __name__ == "__main__":
    main()

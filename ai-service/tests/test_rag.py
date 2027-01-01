from app.schemas import JobOffer, MatchRequest
from app import extraction, rag


def test_score_redistributes_weight_when_experience_unknown(monkeypatch):
    monkeypatch.setattr(rag.store, "load_chunks", lambda _id, _hash=None: ["Java Spring Boot PostgreSQL React"])
    monkeypatch.setattr(rag.store, "search", lambda *_args, **_kwargs: [("Java Spring Boot", .4)])
    monkeypatch.setattr(rag.extraction, "extract_skills", lambda _: ["Java", "Spring Boot", "PostgreSQL", "React"])
    monkeypatch.setattr(rag.extraction, "extract_experience_years", lambda _: None)
    monkeypatch.setattr(rag.llm, "explain", lambda *_: "Explication factuelle")
    result = rag.match(MatchRequest(resume_id=1, job=JobOffer(
        title="Ingénieur", description="Développer le service backend Java Spring Boot",
        required_skills=["Java", "Spring Boot", "PostgreSQL", "React", "Docker"], min_experience_years=2)))
    assert 0 <= result.score <= 100
    assert result.breakdown.experience is None
    assert result.missing_skills == ["Docker"]
    assert result.evidence


def test_candidate_name_does_not_change_score(monkeypatch):
    monkeypatch.setattr(rag.store, "load_chunks", lambda _id, _hash=None: ["Java Spring Boot PostgreSQL React"])
    monkeypatch.setattr(rag.store, "search", lambda *_args, **_kwargs: [("Java Spring Boot", .4)])
    monkeypatch.setattr(rag.extraction, "extract_experience_years", lambda _: 2.0)
    monkeypatch.setattr(rag.llm, "explain", lambda *_: "Explication")
    job = JobOffer(title="Dev", description="Backend Java Spring Boot", required_skills=["Java", "Spring Boot"], min_experience_years=1)
    score = rag.match(MatchRequest(resume_id=1, job=job)).score
    # The real skill extractor sees the same relevant content with a different name.
    monkeypatch.setattr(rag.store, "load_chunks", lambda _id, _hash=None: ["Amina El Amrani. Java Spring Boot PostgreSQL React"])
    changed_name_score = rag.match(MatchRequest(resume_id=1, job=job)).score
    assert changed_name_score == score


def test_marketing_cv_matches_literal_open_vocabulary_skills(monkeypatch):
    required = [
        "Google Ads", "Google Analytics", "Content Marketing", "Data Analysis", "SEO",
        "Social Media Management", "Meta Ads", "SEA", "Marketing Digital", "Communication",
    ]
    cv = """Responsable Marketing Digital
Google Ads et Meta Ads
Google Analytics 4, SEO, SEA
Content Marketing et Data Analysis
Social Media Management et Communication
"""
    monkeypatch.setattr(rag.store, "load_chunks", lambda _id, _hash=None: [cv])
    monkeypatch.setattr(rag.store, "search", lambda *_args, **_kwargs: [])
    monkeypatch.setattr(rag.extraction, "extract_experience_years", lambda _: 3.0)
    monkeypatch.setattr(rag.llm, "explain", lambda *_: "Test synthétique")
    result = rag.match(MatchRequest(resume_id=910001, job=JobOffer(
        title="Responsable Marketing Digital", description="Piloter la stratégie marketing digitale.",
        required_skills=required, min_experience_years=3)))

    assert result.matched_skills == required
    assert result.missing_skills == []
    assert result.breakdown.skills == 1.0

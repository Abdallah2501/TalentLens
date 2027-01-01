from fastapi.testclient import TestClient

from app.main import app, rag
from app.schemas import MatchResponse, ScoreBreakdown


def test_resume_index_route_requires_internal_token(monkeypatch):
    monkeypatch.setenv("INTERNAL_SERVICE_TOKEN", "test-only-token")
    with TestClient(app) as client:
        response = client.post(
            "/index-resume",
            data={"resume_id": "1"},
            files={"file": ("resume.pdf", b"%PDF test", "application/pdf")},
        )
    assert response.status_code == 403


def test_resume_index_accepts_token_before_pdf_validation(monkeypatch):
    monkeypatch.setenv("INTERNAL_SERVICE_TOKEN", "test-only-token")
    with TestClient(app) as client:
        response = client.post(
            "/index-resume",
            headers={"X-Internal-Token": "test-only-token"},
            data={"resume_id": "1"},
            files={"file": ("resume.pdf", b"not a pdf", "application/pdf")},
        )
    assert response.status_code == 400


def test_match_route_requires_internal_token(monkeypatch):
    monkeypatch.setenv("INTERNAL_SERVICE_TOKEN", "test-only-token")
    with TestClient(app) as client:
        response = client.post("/match", json={
            "resume_id": 1,
            "job": {"title": "Développeur", "description": "Java", "required_skills": ["Java"]},
        })
    assert response.status_code == 403


def test_match_route_accepts_configured_internal_token(monkeypatch):
    monkeypatch.setenv("INTERNAL_SERVICE_TOKEN", "test-only-token")
    monkeypatch.setattr(rag, "match", lambda req: MatchResponse(
        resume_id=req.resume_id, score=75, breakdown=ScoreBreakdown(skills=1, semantic=0.5, experience=0.5),
        matched_skills=["Java"], missing_skills=[], evidence=[], explanation="Test",
    ))
    with TestClient(app) as client:
        response = client.post(
            "/match",
            headers={"X-Internal-Token": "test-only-token"},
            json={"resume_id": 1, "job": {"title": "Développeur", "description": "Java", "required_skills": ["Java"]}},
        )
    assert response.status_code == 200
    assert response.json()["score"] == 75


def test_chat_context_limit_is_ten():
    from pydantic import ValidationError
    from app.gemini_chat import GenerateRequest

    GenerateRequest(question="Test", mode="OFFRES", context=[{}] * 10)
    try:
        GenerateRequest(question="Test", mode="OFFRES", context=[{}] * 11)
    except ValidationError:
        return
    raise AssertionError("Le onzième élément de contexte doit être refusé")

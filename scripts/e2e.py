"""Smoke E2E du parcours recrutement. Exécuter après docker compose up --build."""
import json
import os
import time
from datetime import datetime, timedelta, timezone
import urllib.error
import urllib.request
from pathlib import Path

BASE = os.getenv("BASE_URL", "http://localhost:8080")
FIXTURE = Path(__file__).parent / "fixtures" / "cv-test.pdf"


def request(path, method="GET", token=None, data=None, content_type="application/json", expected=None):
    headers = {"Content-Type": content_type}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=20) as response:
            status, body = response.status, response.read()
    except urllib.error.HTTPError as error:
        status, body = error.code, error.read()
    if expected and status not in expected:
        raise AssertionError(f"{method} {path}: attendu {expected}, obtenu {status}: {body[:300]!r}")
    return status, json.loads(body) if body and "json" in content_type else body


def json_call(path, method="GET", token=None, payload=None, expected=(200,)):
    data = None if payload is None else json.dumps(payload).encode()
    return request(path, method, token, data, expected=expected)[1]


def login(email, password):
    return json_call("/api/auth/login", "POST", payload={"email": email, "password": password})["token"]


def multipart(token, path, filename, payload, mime="application/pdf"):
    boundary = "----RecrutementE2EBoundary"
    body = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{filename}\"\r\n"
            f"Content-Type: {mime}\r\n\r\n").encode() + payload + f"\r\n--{boundary}--\r\n".encode()
    return request(path, "POST", token, body, f"multipart/form-data; boundary={boundary}", expected=(201, 400, 413, 409))[0]


def main():
    recruiter = login("recruteur@recrutement.ma", "Recruteur@12345")
    offer = json_call("/api/recruiter/jobs", "POST", recruiter, {
        "title": "Développeur full-stack e2e", "description": "Développer des services Java Spring Boot et interfaces React. Collaborer sur PostgreSQL.",
        "requiredSkills": ["Java", "Spring Boot", "PostgreSQL", "Docker", "React"],
        "minExperienceYears": 1, "location": "Casablanca", "contractType": "CDI"
    }, (201,))
    job_id = offer["id"]
    json_call(f"/api/recruiter/jobs/{job_id}/publish", "POST", recruiter)

    email = f"candidat.e2e.{int(time.time())}@example.ma"
    candidate = json_call("/api/auth/register", "POST", payload={"fullName": "Candidat E2E", "email": email, "password": "Candidat@12345"})["token"]
    payload = FIXTURE.read_bytes()
    _, applied = request(f"/api/jobs/{job_id}/apply", "POST", candidate,
                         (f"--B\r\nContent-Disposition: form-data; name=\"file\"; filename=\"cv-test.pdf\"\r\nContent-Type: application/pdf\r\n\r\n".encode()+payload+b"\r\n--B--\r\n"),
                         "multipart/form-data; boundary=B", (201,))
    application_id = applied["id"]

    deadline = time.time() + 180
    rows = []
    while time.time() < deadline:
        rows = json_call(f"/api/recruiter/jobs/{job_id}/applications", token=recruiter)["content"]
        app = next((x for x in rows if x["id"] == application_id), None)
        if app and app.get("aiStatus") == "DONE":
            break
        time.sleep(3)
    assert app and app.get("matchScore") is not None and 0 <= app["matchScore"] <= 100, app
    details = app.get("matchDetails") or {}
    assert "Docker" in details.get("missing_skills", details.get("missingSkills", [])), details
    assert details.get("evidence"), details
    assert app.get("matchExplanation"), app

    mine = json_call("/api/candidate/applications", token=candidate)
    own = next(x for x in mine if x["id"] == application_id)
    for key in ("matchScore", "matchExplanation", "matchDetails", "aiStatus"):
        assert own.get(key) is None, f"Le champ confidentiel {key} est visible"
    json_call(f"/api/applications/{application_id}/status", "PATCH", recruiter,
              {"status": "SHORTLISTED", "comment": "Profil retenu pour un entretien"}, (200,))
    mine = json_call("/api/candidate/applications", token=candidate)
    own = next(x for x in mine if x["id"] == application_id)
    assert own["status"] == "SHORTLISTED" and any(h.get("comment") == "Profil retenu pour un entretien" for h in own["history"])
    assert any(n.get("applicationId") == application_id for n in json_call("/api/notifications", token=candidate))
    interview = json_call(f"/api/applications/{application_id}/interviews", "POST", recruiter, {
        "scheduledAt": (datetime.now(timezone.utc) + timedelta(days=7)).isoformat(),
        "type": "HR", "locationOrLink": "https://example.ma/entretien-e2e"
    }, (201,))
    assert any(i["id"] == interview["id"] for i in json_call("/api/candidate/interviews", token=candidate))
    updated_interview = json_call(f"/api/interviews/{interview['id']}", "PUT", recruiter, {
        "scheduledAt": (datetime.now(timezone.utc) + timedelta(days=8)).isoformat(),
        "type": "TECHNICAL", "locationOrLink": "https://example.ma/entretien-tech-e2e"
    }, (200,))
    assert updated_interview["type"] == "TECHNICAL"
    request(f"/api/interviews/{interview['id']}", "DELETE", recruiter, expected=(204,))
    assert next(i for i in json_call("/api/candidate/interviews", token=candidate) if i["id"] == interview["id"])["cancelled"]
    request(f"/api/recruiter/jobs", token=candidate, expected=(403, 404))
    request(f"/api/recruiter/jobs", expected=(401,))
    admin = login("admin@recrutement.ma", "Admin@12345")
    other_user = json_call("/api/admin/users", "POST", admin, {
        "fullName": "Recruteur E2E", "email": f"recruteur.e2e.{int(time.time())}@example.ma",
        "password": "Recruteur@12345", "role": "RECRUITER"
    }, (201,))
    other_recruiter = login(other_user["email"], "Recruteur@12345")
    request(f"/api/recruiter/jobs/{job_id}/applications", token=other_recruiter, expected=(404,))
    other_candidate = json_call("/api/auth/register", "POST", payload={"fullName": "Autre candidat", "email": f"autre.e2e.{int(time.time())}@example.ma", "password": "Candidat@12345"})["token"]
    request(f"/api/applications/{application_id}", token=other_candidate, expected=(404,))
    request(f"/api/applications/{application_id}/resume", token=other_candidate, expected=(404,))
    assert multipart(candidate, f"/api/jobs/{job_id}/apply", "bad.txt", b"not a pdf", "text/plain") == 400
    assert multipart(candidate, f"/api/jobs/{job_id}/apply", "huge.pdf", b"%PDF-" + b"0"*(5*1024*1024+1)) == 413
    request(f"/api/jobs/{job_id}/apply", "POST", candidate,
            b"--B\r\nContent-Disposition: form-data; name=\"file\"; filename=\"cv.pdf\"\r\nContent-Type: application/pdf\r\n\r\n"+payload+b"\r\n--B--\r\n",
            "multipart/form-data; boundary=B", (409,))
    stats = json_call("/api/recruiter/stats", token=recruiter)
    assert stats["totalJobs"] >= 1 and stats["totalApplications"] >= 1
    assert request("/actuator/health")[0] == 200
    assert request("/swagger-ui.html")[0] in (200, 302)
    print("E2E OK: analyse IA, confidentialité, statut, entretien, notifications et contrôles d'accès principaux")


if __name__ == "__main__":
    main()

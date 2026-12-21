"""Crée et publie des offres de démonstration via l'API locale."""
import json
import os
import urllib.error
import urllib.request

BASE_URL = os.getenv("BASE_URL", "http://localhost:8080").rstrip("/")
EMAIL = os.getenv("RECRUITER_EMAIL", "recruteur@recrutement.ma")
PASSWORD = os.getenv("RECRUITER_PASSWORD", "Recruteur@12345")

OFFERS = [
    {
        "title": "Test IA — Développeur Java Backend",
        "description": "Concevoir des API REST et des microservices Java. Développer avec Spring Boot, PostgreSQL et Docker. Participer aux revues de code et à l'intégration continue.",
        "requiredSkills": ["Java", "Spring Boot", "PostgreSQL", "Docker", "REST"],
        "minExperienceYears": 2, "location": "Casablanca", "contractType": "CDI",
    },
    {
        "title": "Test IA — Développeur Frontend React",
        "description": "Créer des interfaces accessibles et réactives avec React et TypeScript. Collaborer avec les équipes produit et backend. Écrire des tests d'interface.",
        "requiredSkills": ["React", "TypeScript", "JavaScript", "HTML", "CSS"],
        "minExperienceYears": 1, "location": "Rabat", "contractType": "CDI",
    },
    {
        "title": "Test IA — Data Scientist NLP",
        "description": "Préparer des jeux de données et entraîner des modèles de machine learning en Python. Appliquer NLP, évaluer les résultats et présenter les analyses.",
        "requiredSkills": ["Python", "Machine Learning", "NLP", "Pandas", "scikit-learn"],
        "minExperienceYears": 2, "location": "Casablanca", "contractType": "CDI",
    },
    {
        "title": "Test IA — Ingénieur DevOps Kubernetes",
        "description": "Automatiser les déploiements, maintenir les pipelines CI/CD et exploiter des applications conteneurisées sur Kubernetes et AWS.",
        "requiredSkills": ["Docker", "Kubernetes", "CI/CD", "Linux", "AWS"],
        "minExperienceYears": 3, "location": "Tanger", "contractType": "CDI",
    },
    {
        "title": "Test IA — Développeur Python FastAPI",
        "description": "Construire des services backend en Python avec FastAPI. Concevoir des API, intégrer PostgreSQL et écrire des tests automatisés.",
        "requiredSkills": ["Python", "FastAPI", "PostgreSQL", "REST", "Docker"],
        "minExperienceYears": 1, "location": "À distance", "contractType": "Freelance",
    },
    {
        "title": "Test IA — Développeur Mobile Flutter",
        "description": "Développer des applications mobiles multiplateformes en Flutter et Dart. Intégrer Firebase et collaborer avec les designers produit.",
        "requiredSkills": ["Flutter", "Dart", "Firebase", "Git"],
        "minExperienceYears": 1, "location": "Marrakech", "contractType": "CDI",
    },
    {
        "title": "Test IA — Ingénieur Machine Learning Junior",
        "description": "Contribuer à des projets d'intelligence artificielle en Python. Préparer les données, entraîner des modèles et documenter les expérimentations.",
        "requiredSkills": ["Python", "Machine Learning", "NumPy", "scikit-learn"],
        "minExperienceYears": 0, "location": "Rabat", "contractType": "Stage PFE",
    },
    {
        "title": "Test IA — Développeur Java Senior",
        "description": "Définir l'architecture de services Java distribués. Maîtriser Spring Boot, Kafka, PostgreSQL et Kubernetes, et accompagner les développeurs.",
        "requiredSkills": ["Java", "Spring Boot", "Kafka", "PostgreSQL", "Kubernetes"],
        "minExperienceYears": 6, "location": "Casablanca", "contractType": "CDI",
    },
    {
        "title": "Test IA — Analyste Business Intelligence",
        "description": "Construire des tableaux de bord décisionnels, analyser les indicateurs métier et consolider des sources SQL avec Power BI.",
        "requiredSkills": ["SQL", "Power BI", "PostgreSQL", "Excel"],
        "minExperienceYears": 2, "location": "Fès", "contractType": "CDD",
    },
    {
        "title": "Test IA — Développeur Full Stack Junior",
        "description": "Participer à la réalisation d'applications web avec React, JavaScript, Java et Spring Boot. Apprendre les pratiques Git et les bases SQL.",
        "requiredSkills": ["React", "JavaScript", "Java", "Spring Boot", "SQL"],
        "minExperienceYears": 0, "location": "Agadir", "contractType": "Stage",
    },
]


def call(path, method="GET", token=None, payload=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = json.dumps(payload).encode("utf-8") if payload is not None else None
    request = urllib.request.Request(BASE_URL + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            body = response.read()
            return json.loads(body) if body else None
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"{method} {path} a échoué ({error.code}) : {detail}") from error


def main():
    auth = call("/api/auth/login", "POST", payload={"email": EMAIL, "password": PASSWORD})
    token = auth["token"]
    existing = {job["title"]: job for job in call("/api/recruiter/jobs", token=token)}
    created = published = skipped = 0

    for offer in OFFERS:
        job = existing.get(offer["title"])
        if job is None:
            job = call("/api/recruiter/jobs", "POST", token, offer)
            created += 1
        if job["status"] == "DRAFT":
            call(f"/api/recruiter/jobs/{job['id']}/publish", "POST", token)
            published += 1
            print(f"Publiée : {offer['title']} (id={job['id']})")
        else:
            skipped += 1
            print(f"Déjà présente ({job['status']}) : {offer['title']} (id={job['id']})")

    print(f"Terminé : {created} offre(s) créée(s), {published} publiée(s), {skipped} déjà publiées ou clôturées.")


if __name__ == "__main__":
    main()

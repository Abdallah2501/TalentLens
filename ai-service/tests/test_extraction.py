from app.extraction import (
    chunk_text, extract_contacts, extract_diplomas, extract_experience_years,
    extract_experiences, extract_profile_skills, extract_skills, extract_trainings,
)


def test_contacts_and_moroccan_phone():
    emails, phones = extract_contacts("Contact: sara.dev@example.ma | +212 612 34 56 78")
    assert emails == ["sara.dev@example.ma"]
    assert phones == ["+212 612 34 56 78"]


def test_skill_aliases():
    assert set(extract_skills("Postgres, JS, React et Spring dans un projet.")) >= {
        "PostgreSQL", "JavaScript", "React", "Spring Boot"
    }


def test_chunk_text_and_date_experience():
    chunks = chunk_text("A" * 80 + "\n" + "B" * 80, size=100, overlap=10)
    assert len(chunks) == 2
    assert extract_experience_years("Développeuse, 01/2022 - 01/2024") == 2.0


def test_structured_profile_extraction_in_french():
    cv = """EXPÉRIENCE PROFESSIONNELLE
Responsable marketing — Atlas Conseil | 2022 – 2025
Pilotage de campagnes et analyse de performance.

FORMATION
Master Marketing Digital — Université de Rabat | 2020

CERTIFICATIONS
Google Analytics — Google | 2023

COMPÉTENCES
Google Ads, Analyse de données, Gestion de projet
"""
    experience = extract_experiences(cv)
    diploma = extract_diplomas(cv)
    training = extract_trainings(cv)
    skills = extract_profile_skills(cv)

    assert len(experience) == 1
    assert experience[0].position == "Responsable marketing"
    assert experience[0].company == "Atlas Conseil"
    assert experience[0].start_date.isoformat() == "2022-01-01"
    assert len(diploma) == 1 and diploma[0].graduation_year == 2020
    assert len(training) == 1 and training[0].title == "Google Analytics"
    assert {"Google Ads", "Analyse de données", "Gestion de projet"} <= set(skills)


def test_marketing_skills_are_extracted_from_cv_section():
    cv = """PROFIL
Responsable Marketing Digital avec trois ans d’expérience.

COMPÉTENCES
Google Ads, Meta Ads, Google Analytics 4, SEO, SEA,
Content Marketing, Data Analysis, Social Media Management, Communication.
"""
    skills = set(extract_profile_skills(cv))
    assert {
        "Google Ads", "Meta Ads", "Google Analytics 4", "SEO", "SEA",
        "Content Marketing", "Data Analysis", "Social Media Management", "Communication",
    } <= skills

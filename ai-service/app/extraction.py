"""Extraction du texte des CV PDF et structuration (NLP léger)."""
import io
import json
import os
import re
import subprocess
import tempfile
import calendar
import unicodedata
from datetime import date
from pathlib import Path

import spacy
from pypdf import PdfReader
from spacy.matcher import PhraseMatcher

from .schemas import ExtractedDiploma, ExtractedExperience, ExtractedTraining

# Tokenizer français seul : pas de modèle à télécharger. On pourra passer à fr_core_news_md plus tard.
_nlp = spacy.blank("fr")
_SKILLS = json.loads((Path(__file__).parent / "skills.json").read_text(encoding="utf-8"))
_matcher = PhraseMatcher(_nlp.vocab, attr="LOWER")
_matcher.add("SKILL", [_nlp.make_doc(s) for s in _SKILLS])
_CANON = {s.lower(): s for s in _SKILLS}
_ALIASES = {
    "spring": "Spring Boot", "springboot": "Spring Boot", "js": "JavaScript",
    "ts": "TypeScript", "postgres": "PostgreSQL", "postgresql": "PostgreSQL",
    "k8s": "Kubernetes", "reactjs": "React", "nodejs": "Node.js",
    "scikit learn": "scikit-learn", "sklearn": "scikit-learn",
}
for _alias, _canonical in _ALIASES.items():
    _CANON[_alias] = _canonical
_matcher.add("SKILL_ALIASES", [_nlp.make_doc(s) for s in _ALIASES])

EMAIL_RE = re.compile(r"[\w.+-]+@[\w-]+\.[\w.-]+")
PHONE_RE = re.compile(r"(?:\+212|0)[\s.-]?[5-7](?:[\s.-]?\d{2}){4}")
EXP_RE = re.compile(r"(\d{1,2})\s*(?:\+)?\s*(?:ans|an|years|year)\b", re.IGNORECASE)
DATE_RE = re.compile(r"\b(\d{1,2})[./-](\d{4})\s*(?:-|–|à|to)\s*(?:(\d{1,2})[./-](\d{4})|(présent|present|aujourd'hui|current|now))\b", re.I)
YEAR_RANGE_RE = re.compile(r"\b(19\d{2}|20\d{2})\s*(?:-|–|à|to)\s*(?:(19\d{2}|20\d{2})|(présent|present|aujourd'hui|current|now))\b", re.I)
MONTH_YEAR_RE = re.compile(r"\b(?:janv(?:ier)?|févr(?:ier)?|mars|avr(?:il)?|mai|juin|juil(?:let)?|août|sept(?:embre)?|oct(?:obre)?|nov(?:embre)?|déc(?:embre)?|jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(\d{4})\b", re.I)
MONTHS = {"janv": 1, "janvier": 1, "jan": 1, "january": 1, "févr": 2, "février": 2, "feb": 2, "february": 2, "mars": 3, "mar": 3, "march": 3, "avr": 4, "avril": 4, "apr": 4, "april": 4, "mai": 5, "may": 5, "juin": 6, "jun": 6, "june": 6, "juil": 7, "juillet": 7, "jul": 7, "july": 7, "août": 8, "aug": 8, "august": 8, "sept": 9, "septembre": 9, "sep": 9, "september": 9, "oct": 10, "octobre": 10, "october": 10, "nov": 11, "novembre": 11, "november": 11, "déc": 12, "décembre": 12, "dec": 12, "december": 12}
MONTH_TOKEN = r"(?:janv(?:ier)?|févr(?:ier)?|mars|avr(?:il)?|mai|juin|juil(?:let)?|août|sept(?:embre)?|oct(?:obre)?|nov(?:embre)?|déc(?:embre)?|jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)"
MONTH_RANGE_RE = re.compile(rf"\b({MONTH_TOKEN})\s+(\d{{4}})\s*(?:-|–|à|to)\s*(?:({MONTH_TOKEN})\s+(\d{{4}})|(présent|present|aujourd'hui|current|now))\b", re.I)


def extract_text(pdf_bytes: bytes) -> str:
    reader = PdfReader(io.BytesIO(pdf_bytes))
    pages = [(p.extract_text() or "") for p in reader.pages]
    text = "\n".join(pages)
    if len(text.strip()) < 50 and os.getenv("OCR_ENABLED", "false").lower() == "true":
        # OCR is opt-in: the base image stays small and only needs ocrmypdf when enabled.
        with tempfile.TemporaryDirectory(prefix="recrutement-ocr-") as tmp:
            source, target = Path(tmp) / "source.pdf", Path(tmp) / "ocr.pdf"
            source.write_bytes(pdf_bytes)
            subprocess.run(["ocrmypdf", "--skip-text", str(source), str(target)],
                           check=True, capture_output=True, timeout=120)
            text = "\n".join((p.extract_text() or "") for p in PdfReader(str(target)).pages)
    return re.sub(r"[ \t]+", " ", text).strip()


def extract_skills(text: str) -> list[str]:
    doc = _nlp.make_doc(text)
    found = {_CANON[doc[s:e].text.lower()] for _, s, e in _matcher(doc)}
    return sorted(found)


def _section_key(line: str) -> str | None:
    normalized = "".join(c for c in unicodedata.normalize("NFKD", line.casefold())
                        if not unicodedata.combining(c))
    normalized = re.sub(r"[^a-z0-9 ]", " ", normalized)
    normalized = " ".join(normalized.split())
    if len(normalized) > 70:
        return None
    if re.search(r"\b(experience|experiences|parcours professionnel|professional experience|work history|employment)\b", normalized):
        return "experience"
    if re.search(r"\b(certifications?|formations? continues?|professional training|courses)\b", normalized):
        return "training"
    if re.search(r"\b(formation|formations|education|educational background|diplomes?|academic background)\b", normalized):
        return "diploma"
    if re.search(r"\b(competences?|skills|expertise|technical skills|key skills)\b", normalized):
        return "skills"
    return None


def _sections(text: str) -> dict[str, list[str]]:
    result: dict[str, list[str]] = {"experience": [], "diploma": [], "training": [], "skills": []}
    active: str | None = None
    for raw in text.splitlines():
        line = raw.strip(" \t•·-\u2022")
        if not line:
            continue
        heading = _section_key(line.rstrip(":"))
        if heading:
            active = heading
            continue
        # A short all-caps heading that is not one of the target sections ends
        # the active block and prevents unrelated sections being absorbed.
        letters = re.sub(r"[^A-Za-zÀ-ÿ]", "", line)
        if len(line) < 60 and len(letters) >= 4 and letters.isupper():
            active = None
        if active:
            result[active].append(line)
    return result


def _date_range(line: str) -> tuple[str | None, str | None, bool, str]:
    """Parse common month/year and year-only ranges; keep unknown dates null."""
    match = DATE_RE.search(line)
    if match:
        sm, sy = int(match.group(1)), int(match.group(2))
        start = f"{sy:04d}-{sm:02d}-01" if 1 <= sm <= 12 else None
        current = bool(match.group(5))
        if match.group(3) and match.group(4):
            em, ey = int(match.group(3)), int(match.group(4))
            end = f"{ey:04d}-{em:02d}-{calendar.monthrange(ey, em)[1]}" if 1 <= em <= 12 else None
        else:
            end = None if current else None
        return start, end, current, line[:match.start()] + " " + line[match.end():]

    match = MONTH_RANGE_RE.search(line)
    if match:
        sm, sy = MONTHS[match.group(1).lower()], int(match.group(2))
        start = f"{sy:04d}-{sm:02d}-01"
        current = bool(match.group(5))
        if match.group(3) and match.group(4):
            em, ey = MONTHS[match.group(3).lower()], int(match.group(4))
            end = f"{ey:04d}-{em:02d}-{calendar.monthrange(ey, em)[1]}"
        else:
            end = None
        return start, end, current, line[:match.start()] + " " + line[match.end():]

    match = YEAR_RANGE_RE.search(line)
    if match:
        sy = int(match.group(1))
        current = bool(match.group(3))
        end = None if current else (f"{int(match.group(2)):04d}-12-31" if match.group(2) else None)
        return f"{sy:04d}-01-01", end, current, line[:match.start()] + " " + line[match.end():]
    return None, None, False, line


def _split_heading(line: str) -> tuple[str, str | None]:
    parts = [part.strip(" ,|–—-·") for part in re.split(r"\s*[|•]\s*|\s+[–—]\s+", line) if part.strip(" ,|–—-·")]
    return (parts[0], parts[1] if len(parts) > 1 else None) if parts else (line.strip(), None)


def extract_experiences(text: str) -> list[ExtractedExperience]:
    records: list[tuple[str, list[str], str | None, str | None, bool]] = []
    current: tuple[str, list[str], str | None, str | None, bool] | None = None
    for line in _sections(text)["experience"]:
        start, end, is_current, header = _date_range(line)
        if start:
            if current:
                records.append(current)
            position, company = _split_heading(header)
            current = (position, [], start, end, is_current)
            # Store company separately in the working list with a sentinel line.
            if company:
                current[1].append(f"\0COMPANY:{company}")
        elif current:
            current[1].append(line)
    if current:
        records.append(current)

    output = []
    for position, lines, start, end, is_current in records:
        company = next((line.split(":", 1)[1] for line in lines if line.startswith("\0COMPANY:")), None)
        description = " ".join(line for line in lines if not line.startswith("\0COMPANY:")).strip() or None
        if position:
            output.append(ExtractedExperience(position=position[:200], company=company[:200] if company else None,
                                              description=description, start_date=start, end_date=end, current=is_current))
    return output


def extract_diplomas(text: str) -> list[ExtractedDiploma]:
    output = []
    for line in _sections(text)["diploma"]:
        match = re.search(r"\b(19\d{2}|20\d{2})\b", line)
        if not match:
            continue
        header = (line[:match.start()] + " " + line[match.end():]).strip(" |,–—-·")
        title, institution = _split_heading(header)
        if not title:
            continue
        level_match = re.search(r"\b(bac\s*\+\s*\d|master|licence|bachelor|doctorat|phd|dipl[oô]me|technicien)\b", title, re.I)
        output.append(ExtractedDiploma(title=title[:240], institution=institution[:240] if institution else None,
                                       field=None, level=level_match.group(0) if level_match else None,
                                       graduation_year=int(match.group(1))))
    return output


def extract_trainings(text: str) -> list[ExtractedTraining]:
    output = []
    for line in _sections(text)["training"]:
        start, end, _, header = _date_range(line)
        title, provider = _split_heading(header)
        if title:
            output.append(ExtractedTraining(title=title[:240], provider=provider[:240] if provider else None,
                                            description=None, start_date=start, end_date=end))
    return output


def extract_profile_skills(text: str) -> list[str]:
    """Combine the known skill catalogue with terms explicitly listed in CV skill sections."""
    found = set(extract_skills(text))
    for line in _sections(text)["skills"]:
        content = line.split(":", 1)[1] if ":" in line else line
        for value in re.split(r"[,;|•·/]+", content):
            skill = re.sub(r"^\s*[-–—*]+\s*", "", value).strip(" .:-")
            if 2 <= len(skill) <= 100 and re.search(r"[A-Za-zÀ-ÿ]", skill):
                found.add(skill)
    return sorted(found, key=str.casefold)


def normalize_skill(skill: str) -> str:
    clean = skill.strip().lower()
    return _CANON.get(clean, _CANON.get(clean.replace(" ", ""), skill.strip()))


def extract_experience_years(text: str) -> float | None:
    values = [int(m.group(1)) for m in EXP_RE.finditer(text)]
    values = [v for v in values if v <= 40]
    if values:
        return float(max(values))
    ranges = []
    current_year = date.today().year
    for match in DATE_RE.finditer(text):
        start_month, start_year = int(match.group(1)), int(match.group(2))
        if not 1 <= start_month <= 12:
            continue
        if match.group(4):
            end_month, end_year = int(match.group(3)), int(match.group(4))
            if not 1 <= end_month <= 12:
                continue
        else:
            end_month, end_year = date.today().month, current_year
        if end_year >= start_year:
            ranges.append((start_year * 12 + start_month, end_year * 12 + end_month))
    for match in MONTH_RANGE_RE.finditer(text):
        start_month, start_year = MONTHS[match.group(1).lower()], int(match.group(2))
        if match.group(3):
            end_month, end_year = MONTHS[match.group(3).lower()], int(match.group(4))
        else:
            end_month, end_year = date.today().month, current_year
        if end_year >= start_year:
            ranges.append((start_year * 12 + start_month, end_year * 12 + end_month))
    for match in YEAR_RANGE_RE.finditer(text):
        start_year = int(match.group(1))
        end_year = int(match.group(2)) if match.group(2) else current_year
        # Ignore year-only matches contained in a more precise month/year range.
        if not any((start - 1) // 12 == start_year for start, _ in ranges) and end_year >= start_year:
            ranges.append((start_year * 12 + 1, end_year * 12 + (date.today().month if not match.group(2) else 12)))
    ranges.sort()
    merged = []
    for start, end in ranges:
        if merged and start <= merged[-1][1]:
            merged[-1] = (merged[-1][0], max(merged[-1][1], end))
        else:
            merged.append((start, end))
    months = sum(max(0, end - start) for start, end in merged)
    # Forme courante « Juillet 2025 - Présent » : durée calculée au mois près.
    if not ranges and MONTH_YEAR_RE.search(text) and re.search(r"présent|present|aujourd'hui|current|now", text, re.I):
        start_year = int(MONTH_YEAR_RE.search(text).group(1))
        months = max(0, (current_year - start_year) * 12 + date.today().month - 1)
    return min(40.0, round(months / 12, 1)) if months else None


def extract_contacts(text: str) -> tuple[list[str], list[str]]:
    return sorted(set(EMAIL_RE.findall(text))), sorted(set(p.strip() for p in PHONE_RE.findall(text)))


def chunk_text(text: str, size: int = 500, overlap: int = 80) -> list[str]:
    """Découpe par lignes puis regroupe jusqu'à ~size caractères."""
    paragraphs = [p.strip() for p in re.split(r"\n+", text) if p.strip()]
    chunks, current = [], ""
    for p in paragraphs:
        if len(p) > size:
            if current:
                chunks.append(current)
                current = ""
            step = max(1, size - overlap)
            chunks.extend(p[i:i + size] for i in range(0, len(p), step))
            continue
        if len(current) + len(p) + 1 <= size:
            current = f"{current}\n{p}".strip()
        else:
            if current:
                chunks.append(current)
            current = (current[-overlap:] + "\n" + p).strip() if current else p
    if current:
        chunks.append(current)
    return chunks

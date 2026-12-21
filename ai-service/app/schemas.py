from datetime import date

from pydantic import BaseModel, Field


class JobOffer(BaseModel):
    title: str
    description: str
    required_skills: list[str] = Field(default_factory=list)
    min_experience_years: float = 0


class MatchRequest(BaseModel):
    resume_id: int
    resume_hash: str | None = None
    job: JobOffer


class Evidence(BaseModel):
    requirement: str
    passage: str
    similarity: float


class ScoreBreakdown(BaseModel):
    skills: float
    semantic: float
    experience: float | None          # None = non déterminée (non pénalisée)


class MatchResponse(BaseModel):
    resume_id: int
    score: float                      # 0 à 100
    breakdown: ScoreBreakdown         # sous-scores 0 à 1
    matched_skills: list[str]
    missing_skills: list[str]
    evidence: list[Evidence]          # passages du CV qui justifient le score
    explanation: str


class ExtractedExperience(BaseModel):
    position: str
    company: str | None = None
    description: str | None = None
    start_date: date | None = None
    end_date: date | None = None
    current: bool = False


class ExtractedDiploma(BaseModel):
    title: str
    institution: str | None = None
    field: str | None = None
    level: str | None = None
    graduation_year: int | None = None


class ExtractedTraining(BaseModel):
    title: str
    provider: str | None = None
    description: str | None = None
    start_date: date | None = None
    end_date: date | None = None


class IndexResponse(BaseModel):
    resume_id: int
    resume_hash: str | None = None
    chunks: int
    emails: list[str]
    phones: list[str]
    skills: list[str]
    experience_years: float | None
    text_preview: str
    experiences: list[ExtractedExperience] = Field(default_factory=list)
    diplomas: list[ExtractedDiploma] = Field(default_factory=list)
    trainings: list[ExtractedTraining] = Field(default_factory=list)

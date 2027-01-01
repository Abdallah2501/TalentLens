from fastapi import FastAPI, File, Form, Header, HTTPException, UploadFile

from . import extraction, rag, store
from .company_documents import authorize, router as documents_router
from .gemini_chat import router as chat_router
from .schemas import IndexResponse, MatchRequest, MatchResponse

app = FastAPI(title="Service IA - Recrutement", version="0.1.0")
app.include_router(documents_router)
app.include_router(chat_router)

MAX_PDF_BYTES = 5 * 1024 * 1024


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/index-resume", response_model=IndexResponse)
async def index_resume(resume_id: int = Form(...), file: UploadFile = File(...), resume_hash: str | None = Form(None),
                       x_internal_token: str | None = Header(None)):
    """Extrait, structure, découpe et indexe un CV PDF (vecteurs dans pgvector)."""
    authorize(x_internal_token)
    data = await file.read()
    if not data.startswith(b"%PDF"):
        raise HTTPException(400, "Le fichier doit être un PDF valide.")
    if len(data) > MAX_PDF_BYTES:
        raise HTTPException(413, "PDF trop volumineux (max 5 Mo).")

    if resume_hash:
        cached = store.get_cached_extraction(resume_hash)
        if cached:
            cached["resume_id"] = resume_id
            cached["resume_hash"] = resume_hash
            return IndexResponse.model_validate(cached)

    text = extraction.extract_text(data)
    if len(text) < 50:
        raise HTTPException(422, "Aucun texte exploitable (PDF scanné ? OCR non géré pour l'instant).")

    chunks = extraction.chunk_text(text)
    store.save_chunks(resume_id, chunks, resume_hash)
    emails, phones = extraction.extract_contacts(text)
    result = IndexResponse(
        resume_id=resume_id,
        resume_hash=resume_hash,
        chunks=len(chunks),
        emails=emails,
        phones=phones,
        skills=extraction.extract_profile_skills(text),
        experience_years=extraction.extract_experience_years(text),
        text_preview=text[:300],
        experiences=extraction.extract_experiences(text),
        diplomas=extraction.extract_diplomas(text),
        trainings=extraction.extract_trainings(text),
    )
    if resume_hash:
        store.save_cached_extraction(resume_hash, result.model_dump(mode="json"))
    return result


@app.post("/match", response_model=MatchResponse)
def match(req: MatchRequest, x_internal_token: str | None = Header(None)):
    """Score de compatibilité CV/offre avec preuves et explication."""
    authorize(x_internal_token)
    try:
        return rag.match(req)
    except ValueError as e:
        raise HTTPException(404, str(e))

"""Index documentaire indépendant des CV, avec isolation par entreprise."""
import io
import os
import re
import secrets
import zipfile

import psycopg
from fastapi import APIRouter, File, Form, Header, HTTPException, UploadFile
from pydantic import BaseModel, Field
from pypdf import PdfReader
from docx import Document

from . import config, extraction, store

router = APIRouter()
MAX_BYTES = 10 * 1024 * 1024


def authorize(token: str | None):
    expected = os.getenv("INTERNAL_SERVICE_TOKEN", "")
    if not expected or not token or not secrets.compare_digest(expected, token):
        raise HTTPException(403, "Accès interne requis")


def pages(data: bytes, kind: str) -> list[tuple[int | None, str]]:
    if kind == "pdf":
        return [(i + 1, p.extract_text() or "") for i, p in enumerate(PdfReader(io.BytesIO(data)).pages)]
    if kind == "docx":
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            if sum(i.file_size for i in z.infolist()) > 50 * 1024 * 1024:
                raise ValueError("Document compressé trop volumineux")
        doc = Document(io.BytesIO(data))
        lines = [p.text for p in doc.paragraphs]
        lines.extend(cell.text for table in doc.tables for row in table.rows for cell in row.cells)
        return [(None, "\n".join(lines))]
    if kind in ("txt", "md"):
        return [(None, data.decode("utf-8-sig"))]
    raise ValueError("Format non pris en charge")


@router.post("/documents/index")
async def index_document(document_id: int = Form(...), version: int = Form(...),
                         file: UploadFile = File(...), x_internal_token: str | None = Header(None)):
    authorize(x_internal_token)
    data = await file.read(MAX_BYTES + 1)
    if len(data) > MAX_BYTES:
        raise HTTPException(413, "Document trop volumineux")
    kind = (file.filename or "").rsplit(".", 1)[-1].lower()
    try:
        segments = []
        for page, text in pages(data, kind):
            text = re.sub(r"[ \t]+", " ", text).strip()
            for chunk in extraction.chunk_text(text, size=1000, overlap=150):
                if chunk.strip():
                    segments.append((page, chunk))
        if not segments or len(segments) > 3000:
            raise ValueError("Texte absent ou document trop long")
        vectors = store.embed([s[1] for s in segments])
        with psycopg.connect(config.DATABASE_URL) as conn:
            from pgvector.psycopg import register_vector
            register_vector(conn)
            row = conn.execute(
                "SELECT company_id, name FROM company_documents WHERE id=%s AND version=%s AND status='EN_COURS' FOR UPDATE",
                (document_id, version)).fetchone()
            if not row:
                raise HTTPException(409, "Version du document obsolète")
            conn.execute("DELETE FROM company_document_chunks WHERE document_id=%s", (document_id,))
            with conn.cursor() as cur:
                cur.executemany(
                    "INSERT INTO company_document_chunks(document_id,company_id,document_name,page,chunk_index,content,embedding) "
                    "VALUES (%s,%s,%s,%s,%s,%s,%s)",
                    [(document_id, row[0], row[1], page, i, chunk, vec) for i, ((page, chunk), vec) in enumerate(zip(segments, vectors))])
        return {"chunks": len(segments)}
    except HTTPException:
        raise
    except Exception:
        raise HTTPException(422, "Extraction ou indexation impossible") from None


class SearchRequest(BaseModel):
    company_id: int
    query: str = Field(min_length=1, max_length=4000)
    public_only: bool = True


@router.post("/documents/search")
def search_document(req: SearchRequest, x_internal_token: str | None = Header(None)):
    authorize(x_internal_token)
    vector = store.embed([req.query])[0]
    with store._conn() as conn:
        rows = conn.execute(
            "SELECT c.document_id,c.document_name,c.page,c.content,1-(c.embedding <=> %s),d.version "
            "FROM company_document_chunks c JOIN company_documents d ON d.id=c.document_id AND d.company_id=c.company_id "
            "WHERE c.company_id=%s AND d.status='INDEXE' AND (NOT %s OR d.public_access) "
            "ORDER BY c.embedding <=> %s LIMIT 6",
            (vector, req.company_id, req.public_only, vector)).fetchall()
    threshold = float(os.getenv("DOCUMENT_MIN_SIMILARITY", "0.35"))
    return {"chunks": [{"documentId": r[0], "name": r[1], "page": r[2], "content": r[3], "similarity": float(r[4]), "version": r[5]}
                       for r in rows if float(r[4]) >= threshold]}


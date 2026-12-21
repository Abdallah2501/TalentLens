"""Embeddings + base vectorielle (pgvector)."""
from functools import lru_cache
import json

import numpy as np
import psycopg
from pgvector.psycopg import register_vector
from sentence_transformers import SentenceTransformer

from . import config


@lru_cache(maxsize=1)
def get_model() -> SentenceTransformer:
    return SentenceTransformer(config.EMBEDDING_MODEL)


def embed(texts: list[str]) -> np.ndarray:
    return get_model().encode(texts, normalize_embeddings=True, convert_to_numpy=True)


def _conn():
    conn = psycopg.connect(config.DATABASE_URL, autocommit=True)
    register_vector(conn)
    return conn


@lru_cache(maxsize=1)
def ensure_cache_schema() -> None:
    """Idempotent upgrade for databases created before content-addressed CV caching."""
    with psycopg.connect(config.DATABASE_URL, autocommit=True) as conn:
        conn.execute("ALTER TABLE resume_chunk ADD COLUMN IF NOT EXISTS resume_hash VARCHAR(64)")
        conn.execute("CREATE INDEX IF NOT EXISTS idx_resume_chunk_hash ON resume_chunk (resume_hash, chunk_index)")
        conn.execute("CREATE UNIQUE INDEX IF NOT EXISTS uq_resume_chunk_hash_index ON resume_chunk (resume_hash, chunk_index)")
        conn.execute("""
            CREATE TABLE IF NOT EXISTS resume_document (
                resume_hash VARCHAR(64) PRIMARY KEY,
                extraction JSONB NOT NULL,
                created_at TIMESTAMPTZ NOT NULL DEFAULT now()
            )
        """)


def save_chunks(resume_id: int, chunks: list[str], resume_hash: str | None = None) -> bool:
    ensure_cache_schema()
    if resume_hash:
        with _conn() as conn, conn.cursor() as cur:
            cur.execute("SELECT 1 FROM resume_chunk WHERE resume_hash=%s LIMIT 1", (resume_hash,))
            if cur.fetchone():
                return False
    vectors = embed(chunks)
    with _conn() as conn, conn.cursor() as cur:
        cur.execute("DELETE FROM resume_chunk WHERE resume_id = %s", (resume_id,))
        for i, (content, vec) in enumerate(zip(chunks, vectors)):
            cur.execute(
                "INSERT INTO resume_chunk (resume_id, resume_hash, chunk_index, content, embedding) VALUES (%s,%s,%s,%s,%s) "
                "ON CONFLICT DO NOTHING",
                (resume_id, resume_hash, i, content, vec),
            )
    return True


def load_chunks(resume_id: int, resume_hash: str | None = None) -> list[str]:
    ensure_cache_schema()
    with _conn() as conn, conn.cursor() as cur:
        if resume_hash:
            cur.execute("SELECT content FROM resume_chunk WHERE resume_hash=%s ORDER BY chunk_index", (resume_hash,))
        else:
            cur.execute("SELECT content FROM resume_chunk WHERE resume_id=%s ORDER BY chunk_index", (resume_id,))
        return [r[0] for r in cur.fetchall()]


def search(resume_id: int, query: str, k: int = 1, resume_hash: str | None = None) -> list[tuple[str, float]]:
    """Retrieval : top-k segments du CV les plus proches de la requête (similarité cosinus)."""
    ensure_cache_schema()
    qvec = embed([query])[0]
    with _conn() as conn, conn.cursor() as cur:
        if resume_hash:
            cur.execute("SELECT content, 1 - (embedding <=> %s) AS sim FROM resume_chunk "
                        "WHERE resume_hash=%s ORDER BY embedding <=> %s LIMIT %s",
                        (qvec, resume_hash, qvec, k))
        else:
            cur.execute("SELECT content, 1 - (embedding <=> %s) AS sim FROM resume_chunk "
                        "WHERE resume_id=%s ORDER BY embedding <=> %s LIMIT %s",
                        (qvec, resume_id, qvec, k))
        return [(row[0], float(row[1])) for row in cur.fetchall()]


def get_cached_extraction(resume_hash: str) -> dict | None:
    ensure_cache_schema()
    with _conn() as conn, conn.cursor() as cur:
        cur.execute("SELECT extraction FROM resume_document WHERE resume_hash=%s", (resume_hash,))
        row = cur.fetchone()
        return row[0] if row else None


def save_cached_extraction(resume_hash: str, extraction: dict) -> None:
    ensure_cache_schema()
    with _conn() as conn, conn.cursor() as cur:
        cur.execute("INSERT INTO resume_document(resume_hash, extraction) VALUES (%s,%s) "
                    "ON CONFLICT(resume_hash) DO NOTHING", (resume_hash, json.dumps(extraction)))

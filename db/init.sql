-- Extension pgvector (base vectorielle du RAG)
CREATE EXTENSION IF NOT EXISTS vector;

-- Segments de CV indexés par le service IA.
-- resume_id correspond à l'id du CV géré par le backend Spring Boot (pas de FK pour garder les services découplés).
CREATE TABLE IF NOT EXISTS resume_chunk (
    id           BIGSERIAL PRIMARY KEY,
    resume_id    BIGINT       NOT NULL,
    resume_hash  VARCHAR(64),
    chunk_index  INT          NOT NULL,
    content      TEXT         NOT NULL,
    embedding    vector(384)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (resume_id, chunk_index)
);

CREATE INDEX IF NOT EXISTS idx_resume_chunk_resume ON resume_chunk (resume_id);
CREATE INDEX IF NOT EXISTS idx_resume_chunk_hash ON resume_chunk (resume_hash, chunk_index);
CREATE UNIQUE INDEX IF NOT EXISTS uq_resume_chunk_hash_index ON resume_chunk (resume_hash, chunk_index);
CREATE INDEX IF NOT EXISTS idx_resume_chunk_embedding
    ON resume_chunk USING hnsw (embedding vector_cosine_ops);

CREATE TABLE IF NOT EXISTS resume_document (
    resume_hash VARCHAR(64) PRIMARY KEY,
    extraction JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

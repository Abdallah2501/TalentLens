CREATE EXTENSION IF NOT EXISTS vector;
CREATE TABLE companies (
 id BIGSERIAL PRIMARY KEY, name VARCHAR(200) NOT NULL, description TEXT, sector VARCHAR(200),
 address VARCHAR(300), city VARCHAR(120), country VARCHAR(120), website VARCHAR(500),
 logo TEXT, contact_email VARCHAR(254), phone VARCHAR(60), archived BOOLEAN NOT NULL DEFAULT false,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE users ADD COLUMN company_id BIGINT REFERENCES companies(id);
ALTER TABLE job_offers ADD COLUMN company_id BIGINT REFERENCES companies(id);
CREATE INDEX idx_users_company ON users(company_id);
CREATE INDEX idx_jobs_company ON job_offers(company_id, status);
CREATE TABLE company_documents (
 id BIGSERIAL PRIMARY KEY, company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
 name VARCHAR(255) NOT NULL, file_type VARCHAR(10) NOT NULL, file_path VARCHAR(255) NOT NULL,
 size_bytes BIGINT NOT NULL, sha256 VARCHAR(64) NOT NULL, status VARCHAR(20) NOT NULL,
 public_access BOOLEAN NOT NULL DEFAULT false, version INTEGER NOT NULL DEFAULT 1,
 imported_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 error_message VARCHAR(500), UNIQUE(company_id, sha256)
);
CREATE TABLE company_document_chunks (
 id BIGSERIAL PRIMARY KEY, document_id BIGINT NOT NULL REFERENCES company_documents(id) ON DELETE CASCADE,
 company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
 document_name VARCHAR(255) NOT NULL, page INTEGER, chunk_index INTEGER NOT NULL,
 content TEXT NOT NULL, embedding vector(384) NOT NULL, UNIQUE(document_id, chunk_index)
);
CREATE INDEX idx_company_chunks_scope ON company_document_chunks(company_id, document_id);
CREATE INDEX idx_company_chunks_vector ON company_document_chunks USING hnsw (embedding vector_cosine_ops);
CREATE TABLE chat_conversations (
 id BIGSERIAL PRIMARY KEY, user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
 title VARCHAR(200) NOT NULL, company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
 offer_id BIGINT REFERENCES job_offers(id) ON DELETE SET NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(), updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_owner ON chat_conversations(user_id, updated_at DESC);
CREATE TABLE chat_messages (
 id BIGSERIAL PRIMARY KEY, conversation_id BIGINT NOT NULL REFERENCES chat_conversations(id) ON DELETE CASCADE,
 content TEXT NOT NULL, message_type VARCHAR(20) NOT NULL, mode VARCHAR(20) NOT NULL, sources TEXT NOT NULL DEFAULT '[]',
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_chat_messages ON chat_messages(conversation_id, id);


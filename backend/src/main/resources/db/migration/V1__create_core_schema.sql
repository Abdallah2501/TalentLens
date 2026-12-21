CREATE TABLE IF NOT EXISTS users (
  id BIGSERIAL PRIMARY KEY,
  full_name VARCHAR(255) NOT NULL,
  email VARCHAR(255) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(255) NOT NULL,
  enabled BOOLEAN NOT NULL DEFAULT TRUE,
  reset_token VARCHAR(255),
  reset_token_expiry TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS job_offers (
  id BIGSERIAL PRIMARY KEY,
  title VARCHAR(200) NOT NULL,
  description TEXT NOT NULL,
  min_experience_years DOUBLE PRECISION NOT NULL DEFAULT 0,
  location VARCHAR(255),
  contract_type VARCHAR(255),
  status VARCHAR(255) NOT NULL,
  recruiter_id BIGINT NOT NULL REFERENCES users(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  published_at TIMESTAMPTZ,
  closed_at TIMESTAMPTZ
);
CREATE TABLE IF NOT EXISTS job_offer_skills (
  job_offer_id BIGINT NOT NULL REFERENCES job_offers(id) ON DELETE CASCADE,
  skill VARCHAR(255)
);
CREATE TABLE IF NOT EXISTS applications (
  id BIGSERIAL PRIMARY KEY,
  job_offer_id BIGINT NOT NULL REFERENCES job_offers(id),
  candidate_id BIGINT NOT NULL REFERENCES users(id),
  resume_path VARCHAR(255) NOT NULL,
  resume_original_name VARCHAR(255) NOT NULL,
  cover_letter TEXT,
  status VARCHAR(255) NOT NULL,
  ai_status VARCHAR(255) NOT NULL,
  match_score DOUBLE PRECISION,
  match_explanation TEXT,
  match_details TEXT,
  applied_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  decided_at TIMESTAMPTZ,
  CONSTRAINT uq_application_job_candidate UNIQUE(job_offer_id, candidate_id)
);
CREATE TABLE IF NOT EXISTS status_history (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
  status VARCHAR(255) NOT NULL,
  note VARCHAR(500),
  changed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE IF NOT EXISTS notifications (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users(id),
  message VARCHAR(500) NOT NULL,
  application_id BIGINT,
  seen BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_jobs_recruiter_created ON job_offers(recruiter_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_applications_job ON applications(job_offer_id);
CREATE INDEX IF NOT EXISTS idx_applications_candidate ON applications(candidate_id);

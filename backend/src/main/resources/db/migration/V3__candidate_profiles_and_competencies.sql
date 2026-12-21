-- Profil professionnel distinct des candidatures, compétences partagées,
-- et référence relationnelle des notifications vers leurs candidatures.
CREATE TABLE candidate_profiles (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
  resume_sha256 VARCHAR(64),
  extracted_at TIMESTAMPTZ
);

CREATE TABLE professional_experiences (
  id BIGSERIAL PRIMARY KEY,
  profile_id BIGINT NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
  position VARCHAR(200) NOT NULL,
  company VARCHAR(200),
  description TEXT,
  start_date DATE,
  end_date DATE,
  current BOOLEAN NOT NULL DEFAULT FALSE,
  CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date)
);

CREATE TABLE diplomas (
  id BIGSERIAL PRIMARY KEY,
  profile_id BIGINT NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
  title VARCHAR(240) NOT NULL,
  institution VARCHAR(240),
  field VARCHAR(160),
  level VARCHAR(120),
  graduation_year INTEGER
);

CREATE TABLE professional_trainings (
  id BIGSERIAL PRIMARY KEY,
  profile_id BIGINT NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
  title VARCHAR(240) NOT NULL,
  provider VARCHAR(240),
  description TEXT,
  start_date DATE,
  end_date DATE,
  CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date)
);

CREATE TABLE competencies (
  id BIGSERIAL PRIMARY KEY,
  name VARCHAR(200) NOT NULL UNIQUE
);
CREATE UNIQUE INDEX uq_competencies_name_ci ON competencies (lower(name));

CREATE TABLE candidate_profile_competencies (
  id BIGSERIAL PRIMARY KEY,
  profile_id BIGINT NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
  competency_id BIGINT NOT NULL REFERENCES competencies(id),
  level VARCHAR(80),
  CONSTRAINT uq_profile_competency UNIQUE(profile_id, competency_id)
);

CREATE TABLE job_offer_competencies (
  job_offer_id BIGINT NOT NULL REFERENCES job_offers(id) ON DELETE CASCADE,
  competency_id BIGINT NOT NULL REFERENCES competencies(id),
  PRIMARY KEY (job_offer_id, competency_id)
);

-- Migre l'ancien vocabulaire libre sans perdre les compétences déjà saisies.
INSERT INTO competencies(name)
SELECT DISTINCT ON (lower(trim(skill))) trim(skill)
FROM job_offer_skills
WHERE skill IS NOT NULL AND trim(skill) <> ''
ORDER BY lower(trim(skill)), trim(skill);

INSERT INTO job_offer_competencies(job_offer_id, competency_id)
SELECT DISTINCT old.job_offer_id, c.id
FROM job_offer_skills old
JOIN competencies c ON lower(c.name) = lower(trim(old.skill))
WHERE old.skill IS NOT NULL AND trim(old.skill) <> ''
ON CONFLICT DO NOTHING;

DROP TABLE job_offer_skills;

-- Nettoie uniquement les anciennes références déjà orphelines avant d'ajouter la FK.
UPDATE notifications n SET application_id = NULL
WHERE n.application_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM applications a WHERE a.id = n.application_id);
ALTER TABLE notifications
  ADD CONSTRAINT fk_notifications_application
  FOREIGN KEY (application_id) REFERENCES applications(id) ON DELETE SET NULL;
CREATE INDEX idx_notifications_application ON notifications(application_id);

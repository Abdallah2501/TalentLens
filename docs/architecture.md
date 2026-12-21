# Architecture

```mermaid
flowchart LR
  C[Candidat / navigateur] --> F[React + Vite]
  R[Recruteur / navigateur] --> F
  F -->|REST + JWT| B[API Spring Boot]
  B --> PG[(PostgreSQL + pgvector)]
  B -->|Après commit, tâche asynchrone| AI[FastAPI RAG]
  AI -->|Extraction + embeddings| PG
  AI -->|Recherche top-k + score| PG
  AI -->|Résultat| B
  B --> U[(CV PDF)]
```

## Dépôt de candidature et analyse

```mermaid
sequenceDiagram
  actor C as Candidat
  participant B as Backend
  participant DB as PostgreSQL
  participant AI as Service IA
  participant R as Recruteur
  C->>B: POST /api/jobs/{id}/apply + PDF
  B->>B: Valider MIME, signature PDF et taille
  B->>DB: Enregistrer candidature et historique
  B-->>C: 201 Candidature déposée
  B-->>AI: Événement après commit (asynchrone)
  AI->>AI: Extraction, découpage et embeddings
  AI->>DB: Indexer chunks dans pgvector
  AI->>DB: Retrieval des passages pertinents
  AI-->>B: Score, sous-scores, preuves, explication
  B->>DB: Sauvegarder résultat IA
  R->>B: Consulter candidatures de son offre
  B-->>R: Résultats IA (jamais exposés au candidat)
```

## Modèle de données

```mermaid
erDiagram
  USERS ||--o{ JOB_OFFERS : recrute
  USERS ||--o{ APPLICATIONS : candidate
  JOB_OFFERS ||--o{ JOB_OFFER_SKILLS : requiert
  JOB_OFFERS ||--o{ APPLICATIONS : reçoit
  APPLICATIONS ||--o{ STATUS_HISTORY : historise
  APPLICATIONS ||--o{ INTERVIEWS : organise
  USERS ||--o{ NOTIFICATIONS : reçoit
  USERS { bigint id PK string email string role }
  JOB_OFFERS { bigint id PK bigint recruiter_id FK string status }
  JOB_OFFER_SKILLS { bigint job_offer_id FK string skill }
  APPLICATIONS { bigint id PK bigint job_offer_id FK bigint candidate_id FK string ai_status float match_score }
  STATUS_HISTORY { bigint id PK bigint application_id FK string status }
  INTERVIEWS { bigint id PK bigint application_id FK datetime scheduled_at string type string location_or_link boolean cancelled }
  NOTIFICATIONS { bigint id PK bigint user_id FK string message }
  RESUME_CHUNK { bigint id PK bigint resume_id string content vector embedding }
```

`resume_chunk` est indépendante des tables JPA et reste créée par `db/init.sql`.

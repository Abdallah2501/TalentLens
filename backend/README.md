# Backend Spring Boot (Java 17)

## Lancer seul (sans Docker)
Prérequis : Java 17, Maven, PostgreSQL (`docker compose up -d db`), et le service IA sur :8001.
```bash
cd backend
mvn spring-boot:run
```
Swagger : http://localhost:8080/swagger-ui.html (bouton **Authorize** → coller le token JWT).

## Rôles
- **CANDIDATE** : s'inscrit lui-même ; consulte les offres, postule avec un CV PDF, suit ses candidatures.
- **RECRUITER** : créé par l'admin ; gère ses offres, voit les candidatures classées par score IA, change les statuts.
- **ADMIN** : gère les utilisateurs ; accès à toutes les offres/candidatures.

## Endpoints
| Méthode | URL | Accès |
|---|---|---|
| POST | /api/auth/register, /login, /forgot-password, /reset-password | public |
| GET | /api/auth/me | connecté |
| GET | /api/jobs?q=&location=&contractType=&maxExperience=&skill=&page=0&size=12 , /api/jobs/{id} | public (offres filtrées et paginées) |
| POST | /api/jobs/{id}/apply (multipart `file` PDF + `coverLetter`) | candidat |
| GET | /api/candidate/applications | candidat (dashboard) |
| GET | /api/recruiter/jobs , /api/recruiter/jobs/{id} | recruteur |
| POST/PUT | /api/recruiter/jobs , /api/recruiter/jobs/{id} | recruteur |
| POST | /api/recruiter/jobs/{id}/publish , /close , /analyze-all | recruteur |
| GET | /api/recruiter/jobs/{id}/applications?minScore=&page=0&size=20 | recruteur (classé par score, paginé) |
| GET | /api/applications/{id} , /api/applications/{id}/resume | candidat propriétaire, recruteur de l'offre, admin |
| PATCH | /api/applications/{id}/status | recruteur |
| POST | /api/applications/{id}/analyze | recruteur |
| GET | /api/recruiter/stats | recruteur |
| GET/POST | /api/notifications , /api/notifications/{id}/read | connecté |
| GET/POST/PATCH | /api/admin/users , /api/admin/users/{id}/enabled?value= | admin |
| GET | /api/candidate/interviews | candidat (ses entretiens) |
| POST | /api/applications/{id}/interviews | recruteur propriétaire/admin (planifier) |
| PUT/DELETE | /api/interviews/{id} | recruteur propriétaire/admin (modifier/annuler) |
| GET | /actuator/health | public (health check) |

## Scénario de test (Swagger)
1. `POST /api/auth/login` avec le recruteur de démo → copier `token` → **Authorize**.
2. `POST /api/recruiter/jobs` (titre, description, `requiredSkills`) puis `POST /api/recruiter/jobs/{id}/publish`.
3. Se déconnecter, `POST /api/auth/register` (candidat) → **Authorize** avec son token.
4. `POST /api/jobs/{id}/apply` avec un CV PDF.
5. `GET /api/candidate/applications` : le candidat voit le statut (sans le score IA).
6. Retour recruteur : `GET /api/recruiter/jobs/{id}/applications` → score, compétences manquantes, preuves, explication
   (l'analyse est asynchrone : `aiStatus` passe de PROCESSING à DONE en quelques secondes).
7. `PATCH /api/applications/{id}/status` → `{"status":"SHORTLISTED","comment":"..."}`.

## Choix de conception
- Le score IA n'est **jamais** renvoyé au candidat (seulement au recruteur/admin) : c'est une aide à la décision.
- L'analyse IA est asynchrone (`@Async` après commit) : le dépôt de candidature reste rapide.
- Réinitialisation du mot de passe : le jeton est écrit dans les logs du backend (configuration SMTP à ajouter avant production).
- Schéma SQL versionné par Flyway; `ddl-auto: validate` vérifie la cohérence au démarrage.
- Une limitation simple bloque un identifiant après cinq échecs de connexion pendant cinq minutes.

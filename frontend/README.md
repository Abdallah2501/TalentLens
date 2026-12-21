# Frontend (React + TypeScript + Vite)

```bash
npm install
npm run dev      # http://localhost:5173
npm run build    # vérifie les types puis compile dans dist/
```
`VITE_API_URL` (fichier `.env`) : URL du backend, par défaut http://localhost:8080.

## Écrans
| Rôle | Route | Contenu |
|---|---|---|
| Public | `/` | Liste des offres publiées, recherche (poste, ville) |
| Public | `/jobs/:id` | Détail d'une offre ; formulaire de candidature (candidat connecté) |
| Public | `/login`, `/register`, `/forgot-password`, `/reset-password` | Authentification |
| Candidat | `/candidate` | Dashboard : candidatures, parcours visuel, historique (aucun score IA affiché) |
| Recruteur | `/recruiter` | Statistiques et répartition par statut |
| Recruteur | `/recruiter/jobs` | Gestion des offres (publier, clôturer, modifier) |
| Recruteur | `/recruiter/jobs/new`, `/:id/edit` | Formulaire d'offre |
| Recruteur | `/recruiter/jobs/:id/applications` | Classement par score IA, filtre, détails (sous-scores, compétences, passages du CV, explication), changement de statut, CV |
| Admin | `/admin/users` | Création et activation des comptes |

Le jeton JWT est conservé dans `localStorage` (suffisant pour un PFA ; en production, préférer un cookie HttpOnly).

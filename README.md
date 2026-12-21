# Plateforme de recrutement intelligente (PFA 2DSI)

```
recrutement-ia/
├── docker-compose.yml     # PostgreSQL+pgvector, service IA, backend, frontend
├── db/init.sql            # extension vector + table resume_chunk
├── ai-service/            # FastAPI : extraction CV, RAG, scoring        (étape 1)
├── backend/               # Spring Boot 3 / Java 17 : API REST + JWT      (étape 2)
└── frontend/              # React + TypeScript (Vite)                     (étape 3)
```

## Lancer
```bash
docker compose up --build
```
- Service IA : http://localhost:8001/docs
- Backend (Swagger) : http://localhost:8080/swagger-ui.html
- **Application web : http://localhost:5173**

Comptes de démonstration créés au premier démarrage :
| Rôle | Email | Mot de passe |
|---|---|---|
| Admin | admin@recrutement.ma | Admin@12345 |
| Recruteur | recruteur@recrutement.ma | Recruteur@12345 |

Les candidats s'inscrivent via `POST /api/auth/register`.
Voir `backend/README.md` pour la liste des endpoints et un scénario de test.

Pour un environnement local, copiez `.env.example` vers `.env`, puis remplacez les mots de passe. En profil de production (`SPRING_PROFILES_ACTIVE=prod`), le backend refuse le secret JWT de développement ou tout secret de moins de 32 caractères.

## Vérifications

```bash
docker compose up --build
docker compose ps
curl http://localhost:8001/health
curl http://localhost:8080/actuator/health
```

Le scénario automatisé utilise les comptes de démonstration et le vrai PDF synthétique fourni :

```bash
python scripts/e2e.py
```

Builds et tests par partie : `cd backend && mvn test`, `cd ai-service && pip install -r requirements.txt pytest && pytest`, `cd frontend && npm ci && npm run build`. L'évaluation IA se lance par `python ai-service/eval/evaluate.py` après le démarrage de la base et du service IA; voir [le rapport](ai-service/eval/report.md).

`backend/src/main/resources/db/migration` contient les migrations Flyway. `db/init.sql` installe pgvector et crée la table indépendante des embeddings `resume_chunk`.

## Frontend en mode développement (rechargement à chaud)
```bash
docker compose up -d db ai-service backend
cd frontend
npm install
npm run dev        # http://localhost:5173
```
L'URL de l'API se règle dans `frontend/.env` (`VITE_API_URL`).
# Assistant documentaire RecrutIA

Le chatbot utilise les documents des entreprises, les offres publiées et Gemini. Les embeddings des CV restent séparés des fragments documentaires.

## Configuration

Dans le fichier `.env` à la racine, renseigner la clé Google AI Studio sans la partager ni la placer dans le frontend.

```env
GEMINI_API_KEY=
GEMINI_MODEL=gemini-3.8-flash
GEMINI_TIMEOUT_SECONDS=60
```

Le fichier contient aussi `INTERNAL_SERVICE_TOKEN`, généré pour les échanges internes. Conserver une valeur aléatoire propre à chaque installation. Le modèle peut être changé selon les modèles accessibles à la clé.

Après modification du fichier `.env`, lancer

```powershell
docker compose up -d --build
```

Si seule la clé change, utiliser `docker compose up -d --force-recreate ai-service backend`.

## Utilisation

1. Se connecter comme administrateur et ouvrir Entreprises.
2. Créer une entreprise, puis choisir Modifier / recruteurs pour associer un compte recruteur. Ses anciennes offres sans entreprise sont rattachées lors de cette association.
3. Ouvrir Documents pour importer des fichiers PDF, DOCX, TXT ou MD de 10 Mo maximum. Cocher « Accessible aux candidats » pour autoriser leur utilisation par les candidats. Les autres documents restent réservés aux administrateurs et aux recruteurs de cette entreprise.
4. Attendre le statut INDEXE. Une erreur d'extraction peut être suivie d'une réindexation. Les PDF scannés sans texte exploitable nécessitent une version avec texte.
5. Ouvrir Assistant IA, choisir une entreprise et poser une question. Le mode automatique peut être remplacé par Documents, Offres ou Conseils généraux. Une fiche offre permet aussi d'ouvrir une conversation liée à cette offre.

Les références documentaires indiquent le fichier et la page lorsqu'elle est disponible. Le téléchargement et les conversations sont contrôlés par le backend. Les données documentaires autorisées sont envoyées à Gemini lors de la génération.

## Validation isolée

Cette composition utilise une base temporaire et des ports locaux distincts. Elle nécessite Docker et un accès au modèle d'embeddings lors de sa première utilisation.

```powershell
docker compose -f scripts/compose.chat-check.yml up -d --build
python scripts/check_chat.py
docker compose -f scripts/compose.chat-check.yml down
```

Les scénarios isolés vérifient l'indexation, l'isolation, les rôles, les conversations, les offres et l'erreur de configuration Gemini. Pour vérifier la génération réelle, renseigner une clé dans l'installation normale et poser une question dans l'interface.

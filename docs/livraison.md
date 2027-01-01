# Livraison et exploitation locale

## Docker Compose

`docker-compose.yml` décrit quatre services : PostgreSQL avec pgvector (`5433` sur l'hôte), le service IA (`8001`), le backend Spring Boot (`8080`) et le frontend (`5173`). Les dépendances attendent les healthchecks des services requis. La configuration locale est fournie par `.env`; garder les vraies valeurs hors de Git.

Démarrer l'ensemble depuis la racine du dépôt :

```powershell
docker compose up -d --build
docker compose ps
```

Pour examiner un service après un échec :

```powershell
docker compose logs --tail=100 ai-service backend
```

Ne pas joindre des logs contenant des secrets ou des données personnelles à une issue ou une pull request.

## Pipeline GitHub Actions

Le workflow `.github/workflows/ci.yml` se déclenche sur `push` et `pull_request`. Il exécute trois jobs indépendants : `mvn test` pour le backend, `pytest` pour le service IA et `npm ci` suivi de `npm run build` pour le frontend. Le pipeline ne démarre pas PostgreSQL, ne teste pas une clé Gemini réelle et ne constitue pas une validation complète du parcours utilisateur.

Avant une PR, lancer les contrôles pertinents localement si l'environnement le permet, puis indiquer dans la PR exactement lesquels ont été exécutés. Un résultat CI doit être qualifié d'après le run GitHub correspondant, pas supposé à partir du fichier YAML.

## Terraform et monitoring

Le dépôt ne contient pas actuellement de configuration Terraform, de fournisseur d'infrastructure sélectionné, ni de stack de métriques ou d'alertes. Avant d'implémenter ce volet, décider de la cible de déploiement, des ressources à gérer, des données observées, de la rétention, des seuils d'alerte et du stockage des secrets. La tâche correspondante est inscrite dans [la planification](gestion-projet.md); aucune ressource cloud n'est créée par ce dépôt.

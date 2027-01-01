# Organisation du projet TalentLens

Ce document fournit une base commune pour planifier le travail dans Jira ou Trello. Il décrit l'état vérifiable du dépôt et distingue les tâches déjà présentes des évolutions à réaliser.

## Tableau de suivi

Utiliser les mêmes colonnes dans Jira et Trello : **Backlog**, **À faire**, **En cours**, **En revue**, **Terminé**. Dans Jira, chaque ligne peut devenir une issue rattachée à une Epic. Dans Trello, créer une carte avec le même titre, la même description et les mêmes critères d'acceptation.

| Epic | Tâche | Critères d'acceptation | État dans le dépôt |
|---|---|---|---|
| Plateforme | Démarrer les services avec Docker Compose | PostgreSQL, service IA, backend et frontend démarrent avec les variables d'environnement documentées et des healthchecks | Présent dans `docker-compose.yml` |
| Qualité | Automatiser les contrôles backend, IA et frontend | Les tests Java, les tests Python et le build frontend s'exécutent lors d'un push et d'une pull request | Présent dans `.github/workflows/ci.yml` |
| Recrutement | Vérifier le parcours de candidature | Un candidat peut consulter une offre et déposer une candidature; le recruteur peut consulter et traiter les candidatures | Fonctionnalité applicative; conserver des fiches de recette datées après exécution réelle |
| Assistant IA | Vérifier le chatbot avec une clé de test | Les scénarios sans clé, avec clé valide et en cas d'indisponibilité sont documentés; les secrets ne figurent ni dans Git ni dans les captures | Fonctionnalité présente; validation Gemini à exécuter avec une clé locale |
| Infrastructure | Choisir une cible Terraform et une solution de monitoring | La cible (cloud ou autre), les métriques, les alertes, le stockage et les secrets sont décidés avant d'ajouter des ressources Terraform | À planifier; aucun déploiement Terraform ou monitoring n'est fourni dans ce dépôt |

## Démarrage du tableau

1. Créer un projet Jira ou un tableau Trello nommé **TalentLens**.
2. Ajouter les cinq colonnes indiquées plus haut.
3. Créer une Epic ou une étiquette par domaine : Plateforme, Qualité, Recrutement, Assistant IA et Infrastructure.
4. Reprendre les tâches du tableau ci-dessus. Les tâches « À planifier » restent dans Backlog jusqu'à ce que les choix techniques soient validés.
5. Lorsqu'une tâche commence, lui associer un responsable, une estimation et une définition de fini. Déplacer ensuite la carte selon son état réel.

## Règles Git et pull requests

- Partir de `main` et créer une branche courte, par exemple `feature/chatbot-tests` ou `fix/candidate-filter`.
- Faire des commits cohérents avec des messages qui décrivent le changement. Les dates des commits reflètent la date réelle de création.
- Ouvrir une pull request vers `main`, relier la tâche Jira/Trello et décrire les changements, les vérifications exécutées et les limites restantes.
- Fusionner après revue et après réussite des contrôles CI requis par le dépôt.
- Ne jamais ajouter `.env`, une clé Gemini, un jeton ou des données personnelles aux commits.

Les cartes décrites ici sont un modèle d'amorçage : elles ne sont pas automatiquement créées dans un compte Jira ou Trello.

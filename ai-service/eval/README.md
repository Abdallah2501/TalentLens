# Évaluer le classement des candidatures

Le jeu de données de ce dossier est synthétique. Le script écrit des CV temporaires dans PostgreSQL : utilise une base dédiée nommée avec le suffixe `_test` ou `_eval`, jamais la base de l’application.

Depuis PowerShell, configure l’URL de cette base dédiée puis lance l’évaluation :

```powershell
$env:TALENTLENS_EVAL_DATABASE_URL = "postgresql://<utilisateur>:<mot-de-passe>@localhost:5432/talentlens_eval"
python ai-service/eval/evaluate.py
```

La base doit déjà exister et disposer de l’extension `vector` ainsi que du schéma attendu par le service IA. Le script refuse de démarrer si la variable est absente ou si le nom de base ne finit pas par `_test` ou `_eval`.

Le rapport `report.md` est mis à jour par le script après une exécution réussie. Il contient la précision et le rappel d’extraction, puis Spearman et NDCG@5 pour le classement. Ces métriques décrivent uniquement le petit corpus synthétique annoté dans ce dossier.

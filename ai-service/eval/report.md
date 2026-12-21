# Évaluation du moteur de matching

Le corpus de 12 CV synthétiques FR/EN et de 3 offres, avec annotations manuelles, est prêt dans ce dossier. Le rapport chiffré n'a pas encore été produit : l'exécution de `evaluate.py` nécessite PostgreSQL avec pgvector et le modèle Sentence Transformers. Le moteur de base de données Docker n'était pas joignable pendant cette session. Aucune métrique n'est donc présentée comme mesurée.

Lancer `python ai-service/eval/evaluate.py` après `docker compose up -d db ai-service` (ou dans l'environnement du service IA). Le script indexe les CV, calcule précision/rappel de l'extraction, Spearman et NDCG@5, puis remplace ce rapport par les valeurs observées.

Réglages actuellement retenus comme valeurs initiales : poids compétences 0,50, sémantique 0,35, expérience 0,15; calibration cosinus 0,20–0,60; seuil de correspondance sémantique d'une compétence 0,55 après calibration. Les compétences listées dans l'offre sont comparées directement au texte du CV, même si elles ne figurent pas dans `skills.json`; en l'absence de mention littérale, le retrieval vectoriel cherche une formulation équivalente dans les trois meilleurs passages. Pour chaque mission, le retrieval combine 65 % similarité vectorielle calibrée et 35 % recouvrement lexical. Ces paramètres initiaux doivent être calibrés sur des offres et CV réels de plusieurs domaines avant de considérer les scores comme validés.

Limites : le jeu est synthétique, petit, et son classement est annoté à la main. Il ne représente pas les CV réels ni une validation statistique de l'équité. La durée d'expérience déduite de plages de dates additionne les périodes détectées et peut compter des périodes qui se chevauchent; elle doit rester un indice à vérifier par le recruteur.

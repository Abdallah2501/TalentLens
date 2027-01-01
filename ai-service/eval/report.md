# Évaluation du moteur de matching

L’évaluation n’a pas été exécutée dans cet état du projet. Aucune valeur de précision, rappel, Spearman ou NDCG@5 n’est donc publiée.

Le jeu préparé contient 12 CV synthétiques français et anglais, 3 offres et des classements annotés manuellement. Le script calcule la précision et le rappel de l’extraction des compétences, puis Spearman et NDCG@5 sur le classement produit par le score. Ces données de petite taille ne permettent pas de généraliser les résultats à des CV réels.

Par sécurité, l’exécution exige `TALENTLENS_EVAL_DATABASE_URL` vers une base dédiée dont le nom se termine par `_test` ou `_eval`. Le script refuse de poursuivre si cette variable est absente ou si le nom ne respecte pas cette convention. Il faut créer cette base avant l’évaluation et ne pas utiliser la base contenant les données applicatives.

Paramètres configurés : poids compétences 0,50, sémantique 0,35, expérience 0,15; calibration cosinus 0,20–0,60; seuil sémantique 0,55 après calibration. Le retrieval des missions combine 65 % de similarité calibrée et 35 % de recouvrement lexical. Ce sont des valeurs configurées, pas des paramètres optimisés sur le corpus.

Limites : le corpus synthétique est petit et annoté manuellement. Les expériences extraites à partir de plages de dates peuvent additionner des périodes qui se chevauchent. Le score reste une aide à l’analyse et demande une revue humaine.

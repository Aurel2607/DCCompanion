# CLAUDE.md — consignes pour les agents IA

Projet : **D&C Companion** (application Android, Kotlin / Compose). Lire avant toute modification : `README.md` (vision, fonctionnalités), `ARCHITECTURE.md` (composants, données, conventions techniques), `ROADMAP.md` (état fonctionnel, prévu, à arbitrer) ; avant toute évolution fonctionnelle, lire aussi `REX-01.md` (retour d'expérience, décisions produit, règles métier).

## Documentation à maintenir

Dès qu'une évolution impacte `README.md`, `ARCHITECTURE.md` ou `ROADMAP.md`, les mettre à jour dans la même livraison :

- `README.md` : fonctionnalités visibles, environnement, construction ;
- `ARCHITECTURE.md` : composants, modèle de données, formats persistés et migrations, conventions techniques ;
- `ROADMAP.md` : état fonctionnel des évolutions (réalisé, en cours, prévu, à arbitrer). Pas de journal Git : ni hash de commit, ni historique de branches.

Éviter la duplication : chaque information vit dans un seul document, les autres y renvoient.

## Travail avec Git

- Une branche `feature/…` par fonctionnalité, créée depuis un `main` synchronisé avec `origin/main`.
- Aucun commit avant la validation fonctionnelle du propriétaire du projet.
- Les branches de travail `feature/…` sont poussées vers `origin` à titre de sauvegarde distante, une fois leurs commits validés, puis régulièrement ; avant toute fusion dans `main`, la branche est d'abord poussée. Cette règle s'applique même si la demande de clôture ne cite que `main` : la branche de travail est poussée en premier, puis fusionnée, et la branche locale n'est supprimée qu'après ces deux étapes (la branche distante est conservée). Seuls les commits validés sont poussés.
- Ne pas fusionner dans `main`, ni pousser `main`, sans demande explicite.
- Dépôt de données privé `DCCompanionData` : dépôt frère, cloné à côté de ce dépôt. Jamais de sous-module Git, de chemin absolu ni de dépendance du code applicatif vers lui ; son contenu n'est pas modifié sans demande explicite.
- Les fichiers locaux `.idea/` ne font pas partie des commits.

## Environnement de test

- Ne pas accéder à l'appareil physique de test (tablette) sans demande explicite.
- Avant livraison : tests JVM (`testDebugUnitTest`) puis `assembleDebug`. Si `JAVA_HOME` n'est pas défini, utiliser le JDK embarqué d'Android Studio (`jbr`).

## Périmètre

- Respecter les conventions existantes (voir `ARCHITECTURE.md`, section « Conventions de développement »).
- Rester dans le périmètre demandé : pas d'entité, de refactoring général ni de dépendance non demandés.
- Ne pas modifier un fichier de données ou un format persisté sans suivre la politique de migration de `ARCHITECTURE.md`.

## Contenus protégés

- Ne jamais intégrer au dépôt applicatif de contenu protégé issu du matériel de jeu (textes du livret, listes de talents, dons ou sorts, fiches, illustrations, cartes, contenus de scénarios), ni dans le code, ni dans les ressources, ni dans les fixtures ou données de test.
- Les tests et exemples utilisent des données fictives. Les contenus réels vivent dans le dépôt de données privé `DCCompanionData`, jamais copiés ici.
- Le moteur ne dépend d'aucun contenu de jeu embarqué.

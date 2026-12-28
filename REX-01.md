# REX-01 — Première partie réelle

Retour d'expérience de la première partie réelle de D&C Companion : deux scènes jouées en famille avec des enfants. Ce document sépare quatre niveaux, à ne pas confondre :

- **Observations réelles** : ce qui a été constaté pendant la partie ;
- **Besoins anticipés** : besoins déduits de l'usage prévisible, pas encore constatés en jeu ;
- **Décisions produit** : orientations et règles métier retenues par le propriétaire du projet ;
- **Pistes exploratoires** : sujets à étudier, sans décision.

Le suivi d'avancement des incréments qui en découlent est dans [`ROADMAP.md`](ROADMAP.md) ; ce document n'est pas mis à jour au fil du développement.

## Contexte

- Usage : privé et familial, conteur et joueurs autour d'une table, jeu physique au premier plan.
- Périmètre jugé : tirage, suivi des personnages, bibliothèque de fiches (l'onglet Carte était en cours de développement).
- Limites : une seule partie, deux scènes. Les observations sont à confirmer lors des prochaines parties.

## 1. Observations réelles

| # | Observation | Enseignement |
| --- | --- | --- |
| O1 | Les enfants apprécient de lancer leurs dés physiques et de calculer eux-mêmes leurs succès. | « Physical Dice First » confirmé. |
| O2 | Le calculateur de succès est peu utilisé pendant la partie. | L'écran de tirage n'est pas le cœur de la valeur ; son enrichissement n'est pas prioritaire. |
| O3 | La disposition des cartes personnages doit correspondre au placement réel des joueurs autour de la table. | L'ordre des cartes est un besoin d'usage. |
| O4 | Les talents et les objets du sac de voyage sont régulièrement utilisés. | Absents des fiches actuelles (nom et trois Qualités seulement). |
| O5 | La préparation du scénario et l'aide à l'improvisation sont des besoins majeurs. | La valeur se situe avant et pendant la narration plus que dans le calcul. |

## 2. Besoins anticipés

Non constatés directement lors de cette partie (déduits de l'usage prévisible ou de la lecture des règles) ; à confirmer à l'usage.

| # | Besoin | Conséquence attendue |
| --- | --- | --- |
| B1 | Les enfants réutilisent leurs personnages d'une aventure à l'autre. | Un personnage doit durer au-delà d'une partie. |
| B2 | La composition du groupe peut varier entre les sessions. | Le groupe n'est pas une donnée fixe. |
| B3 | Les dons de naissance constituent des leviers narratifs (besoin identifié par la lecture des règles). | Leur description est utile au conteur en cours de partie. |

## 3. Décisions produit

### Vision

D&C Companion évolue d'un outil d'assistance aux règles vers un **compagnon du conteur**, à usage privé et familial. Principes : Game First, Conteur First (réduire la charge mentale du maître du jeu), Physical Dice First, Local First, KISS (voir `README.md`, « Philosophie »).

### Séparation du logiciel et des données

Deux dépôts Git indépendants :

- **dépôt applicatif public** (`Aurel2607/DCCompanion`) : moteur applicatif, interfaces, architecture, documentation technique, contrats et formats de données, tests et données **fictives** ;
- **dépôt de données privé** (`Aurel2607/DCCompanionData`) : référentiels de talents, dons et sorts, fiches et illustrations, cartes et contenus scénaristiques issus du matériel de jeu acquis.

Les contenus protégés ne doivent apparaître ni dans le dépôt applicatif, ni dans ses ressources, ni dans ses fixtures de test. Le moteur ne dépend d'aucun contenu de jeu embarqué. Le déploiement des données sur la tablette et la persistance des données évolutives des personnages restent à concevoir.

### Règles métier identifiées

Ces règles sont issues du propriétaire du projet. Ce sont des **synthèses** : elles ne reproduisent aucun contenu du jeu (listes de talents, de dons, textes) et sont à confronter au livre de base avant toute implémentation. Leur place définitive reste à décider.

**Talents**

- Référentiel externe en lecture seule : identifiant stable, libellé, description.
- Un personnage possède une collection de talents acquis.
- Les talents ne sont associés à aucune Qualité.
- Un talent pertinent donne un avantage (un dé supplémentaire par rapport au jet normal).
- La pertinence est appréciée par le MJ.

**Sac de voyage**

- Cinq objets importants au maximum, librement décrits.
- Acquisition, perte et remplacement possibles.
- Un objet pertinent permet une relance.

**Don de naissance**

- Libellé et description ; capacité narrative propre au personnage.
- Lorsqu'il est pertinent, il permet une relance.

**Résolution des actions**

- Qualité : seuil de réussite d'un dé.
- Avantage : ajout d'un dé. Désavantage : retrait d'un dé.
- Objet important ou don pertinent : relance. Les relances peuvent se cumuler si plusieurs éléments sont pertinents.
- La pertinence n'est pas automatisée : elle reste une appréciation du MJ.

**Progression**

- Expérience actuelle et expérience totale ; acquisition de nouveaux talents.
- Modalités complètes à vérifier dans le livre de base.

### Cycle de vie des personnages

Décisions métier :

- une joueuse est durablement associée à un seul Chaton, et réciproquement ;
- le MJ peut exceptionnellement interpréter un Chaton, notamment son propre personnage ;
- les personnages existent indépendamment des sessions ; une session référence les personnages participants, qui peuvent varier ;
- un personnage absent conserve intégralement ses acquis et son historique ;
- le placement autour de la table appartient à la session ;
- la chronologie réelle des sessions est distincte de la chronologie narrative.

Concepts à distinguer (réflexion préalable, aucune modélisation arrêtée) : modèle de personnage réutilisable, personnage permanent, joueuse, scénario, scène, session de jeu, campagne si nécessaire.

Exemple d'entrée d'historique : « 26/12/2026 — 10h45 — Scénario « La Grande Sieste » — Scène 1 » (scénario fictif). L'historique pourra conserver participations aux aventures, gains et dépenses d'expérience, talents acquis, objets trouvés, perdus ou échangés, rencontres et événements narratifs importants.

Ni classes, ni relations techniques, ni formats de persistance ne sont figés à ce stade ; pas d'Event Sourcing prématuré.

## 4. Pistes exploratoires

- Gestion des secrets, des origines mystérieuses et des révélations progressives, notamment pour le personnage du MJ.
- Pense-bêtes et indices, nuages de mots et aides à l'improvisation (forme à définir).
- Vue synthétique et fiche détaillée d'un personnage.
- Avenir de l'écran de tirage au vu de O1 et O2.
- Modélisation des sessions, de l'historique et des personnages permanents (voir cycle de vie ci-dessus).

## Suite

Les incréments correspondants sont dans [`ROADMAP.md`](ROADMAP.md). Leur ordre sera fixé après la réflexion sur le cycle de vie des personnages.

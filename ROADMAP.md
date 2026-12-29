# Feuille de route

État du projet : prototype en cours de consolidation. Ce document suit l'**avancement** ; le fonctionnement est décrit dans [`ARCHITECTURE.md`](ARCHITECTURE.md). Les pistes ne constituent pas un engagement : elles sont guidées par les retours des parties.

## Réalisé

- Tirage : résolution des tests (dés physiques saisis, difficulté, avantages/désavantages, triples, Points d'amitié), pense-bête des règles.
- Suivi des personnages : création, modification, suppression, Qualités, compteurs de cœur et d'amitié, indicateur hors-jeu.
- Sauvegarde et restauration des personnages (`characters.json`), validée sur tablette.
- Bibliothèque de fiches réutilisables (`characterTemplates.json`), mise en jeu depuis l'onglet de suivi, protections de cohérence entre les deux fichiers.
- Audit indépendant AUDIT-01 (revue Codex), corrections fusionnées dans `main` :
  - DC-01 cohérence groupe/bibliothèque (suppression et mise en jeu conditionnées à la confirmation disque) ;
  - DC-02, DC-09 propriétaire unique par fichier, sauvegardes non annulées par la destruction d'un ViewModel ;
  - DC-04 unicité des UUID ; DC-07 états du sélecteur de fiches ; DC-08 tests d'ordonnancement ; DC-11 invariants métier et mutations validées.
- Marges système (insets) respectées et mise en page adaptée aux tablettes.
- **Nom de la joueuse** associé à chaque Chaton : attribution automatique `JoueuseN` sans collision, migration des sauvegardes existantes ; affichage en ligne « **Chaton** (Joueuse) » sur la fiche de suivi.

- **Harmonisation graphique des fiches** : compteurs et Qualités en pictogrammes, actions Modifier/Supprimer en icônes (zones tactiles de 56 dp), indicateur de sommeil hors-jeu, en-têtes alignés entre suivi et bibliothèque, espacements verticaux réguliers. Référence : `ARCHITECTURE.md`, « Référence graphique (UI) ».

- **Carte** : onglet de visualisation d'une image choisie (sélecteur de fichiers Android), zoom et déplacement, référence conservée au redémarrage, gestion d'une image inaccessible ; validée sur tablette. Hors périmètre : marqueurs, itinéraires, plusieurs cartes, import PDF.

- **DEV-01 — Cycle de vie du Chaton** (chantier global, validé fonctionnellement et fusionné dans `main` ; voir « Chantier préalable » et `REX-01.md`). Incréments :
  - **DEV-01.1 — Réorganisation de la navigation** : *validé fonctionnellement*. Onglets réordonnés **Partie** (ex-Suivi, affiché au démarrage), **Chatons** (ex-Bibliothèque), **Carte**, **Tirage**. Navigation et vocabulaire visible uniquement : modèle, formats persistés et cartes personnages inchangés.
  - **DEV-01.2 — Cycle de vie du Chaton** : *validé fonctionnellement sur la tablette* (confirmation avant retrait du jeu comprise). Collection unique de Chatons (`chatons.json`, v1) ; états Disponible, Attribué et En jeu dérivés ; attribution à une joueuse (une joueuse, un Chaton) ; mise en jeu sans copie ; retrait du jeu réversible à la place de la suppression ; création uniquement dans l'onglet Chatons ; migration automatique et sans perte des anciens fichiers (qui restent intacts), bloquée en cas de données ambiguës. Détails : `ARCHITECTURE.md`. Hors périmètre, à concevoir : transfert direct vers une autre joueuse, procédure de résolution des doublons de joueuses à la migration.
  - **DEV-01.3 — Désattribution du Chaton** : *validé fonctionnellement*, ajustements graphiques de l'onglet Chatons compris (panneaux de sections teintés, actions en icônes, indicateurs sur une ligne aux dimensions de l'onglet Partie). Action « Désattribuer » (avec confirmation) sur les Chatons attribués hors jeu : seule l'association à la joueuse disparaît, toutes les données sont conservées, la joueuse est libérée, aucune réinitialisation. Un Chaton en jeu doit d'abord être retiré du jeu ; seul un Chaton disponible peut être supprimé. Format de persistance inchangé. Cycle de vie : diagramme dans `ARCHITECTURE.md`.

- **Sacs à dos des Chatons** (chantier global, validé fonctionnellement sur tablette et fusionné dans `main`) : un sac par Chaton (nom, capacité entière strictement positive sans borne maximale, 5 par défaut, objets en texte libre), indépendant du statut. Incréments :
  - **BP-1 — Modèle, mutation, persistance** : *validé fonctionnellement* (aucune interface). `Backpack`, `CharacterManager.onBackpackChanged`, nom et capacité à la création, format `chatons.json` v2 et migration depuis la v1 à la première sauvegarde suivant une modification. Détails : `ARCHITECTURE.md`.
  - **BP-2 — Interface individuelle** : *validé fonctionnellement sur tablette*. Nom et capacité du contenant à la création (préremplis) ; icône de sac à dos sur toutes les cartes des onglets Partie et Chatons, sur la ligne des compteurs, à droite (pas dans l'en-tête) ; fenêtre d'édition : nom, capacité, indicateur d'occupation (dans la fenêtre seulement), liste défilante des objets (ajout, modification, suppression), un seul appel à l'enregistrement, refus affiché sans perdre le brouillon, Annuler abandonne le brouillon ; le brouillon et la fenêtre survivent à une rotation. Détails : `ARCHITECTURE.md`.
  - **BP-3 — Inventaire collectif** : *validé fonctionnellement sur tablette*. Fenêtre en lecture seule, depuis l'onglet Partie (icône « Inventaire du groupe ») : sacs des Chatons en jeu, par Chaton (nom et nom du contenant), dans l'ordre de l'écran Partie, sacs vides indiqués, message si aucun Chaton en jeu, sans compteur d'occupation.
  - Hors périmètre : quantités, poids, catalogue, catégories, transfert entre Chatons, historique.

- **Gestion des talents** (chantier global, validé fonctionnellement sur tablette et fusionné dans `main`). Règles retenues : deux talents initiaux par Chaton (y compris créé manuellement), identifiants des talents initiaux et acquis stockés séparément, identifiants inconnus du référentiel conservés, aucun plafond, ni gestion de l'expérience ni lien avec le tirage. Incréments :

- **TAL-1A — Configuration du dossier de données externe** : *validé fonctionnellement sur tablette* (scénarios nominaux, ergonomie, non-régression des onglets existants et des données des Chatons). Icône dossier dans la ligne des onglets, choix et changement du dossier (SAF, lecture seule, conservé au redémarrage), états non configuré / accessible / inaccessible, « Réessayer », rétablissement d'une permission perdue en rechoisissant le dossier, conservation de la configuration précédente en cas d'annulation ou d'échec, état dégradé explicite si l'enregistrement et son retour arrière échouent. Ni `chatons.json`, ni catalogue, ni lecture de `referentiels/talents.json`. Détails : `ARCHITECTURE.md`.
  - **Limite de la recette** : les scénarios de fonctionnement dégradé (carte SD indisponible, perte de permission, rétablissement de l'accès) n'ont **pas** été joués sur tablette. Ils ne sont couverts que par les tests JVM (doublures du stockage et de l'accès SAF) ; le comportement réel du fournisseur de documents dans ces cas (retrait de la carte, permission révoquée, état dégradé après échec d'écriture) reste **à confirmer sur cible** lors d'une prochaine occasion, avant de s'appuyer dessus pour TAL-1B.
- **TAL-1B — Référentiel des talents** : *réalisé, recette fonctionnelle nominale validée*. Onglet « Talents » (après Chatons) : liste défilante du nom et de la description de chaque talent, lue en lecture seule dans `referentiels/talents.json` sous la racine configurée (SAF) ; validation stricte du format, de la version (1) et des identifiants (`[a-z][a-z0-9_]*`, uniques) ; états distincts (dossier non configuré ou inaccessible, fichier absent, fichier invalide ou ambigu, catalogue disponible) ; icône d'actualisation toujours disponible, « Réessayer » et accès à la configuration du dossier ; relecture au changement de dossier, jamais de données d'un ancien dossier ; composant de description mutualisable pour TAL-3. Ni `Character` ni `chatons.json` ni le tirage ne sont touchés ; aucune acquisition de talent. Le fichier réel appartient au dépôt de données privé et n'est pas dans ce dépôt. Détails : `ARCHITECTURE.md`.
  - **Vérifié sur cible** (émulateur et tablette Lenovo) : parcours nominal, c'est-à-dire lecture du fichier réel depuis le dossier configuré et affichage du catalogue dans l'onglet Talents.
  - **Couvert uniquement par les tests JVM, non vérifié sur cible** : fichier absent ou invalide, ambiguïté de noms, fichier trop volumineux, changement de dossier sans données périmées, lectures lentes ou tardives.
  - **Non vérifié sur cible** : scénarios SAF dégradés (carte SD retirée, permission perdue, accès rétabli) ; `SafRootFileReader` n'est couvert par aucun test JVM, seule la résolution des noms (`resolveChild`) l'est.
- **TAL-2A — Modèle métier et persistance des talents individuels** : *réalisé, bilan technique validé* (aucune interface). `CharacterTalents` (identifiants seulement : deux talents initiaux attribués ensemble une seule fois et non supprimables, talents acquis sans plafond, aucun doublon), `Character.talents`, mutations `CharacterManager` (`onInitialTalentsAssigned`, `onTalentAcquired`, `onTalentRemoved`) avec existence contrôlée dans le catalogue à l'attribution seulement, retrait possible catalogue indisponible, identifiants orphelins conservés ; `chatons.json` v3 et migration des v1/v2 (talents vides, première réécriture après une modification). Couverture : tests JVM uniquement. **Limite conservée** : la migration réelle de `chatons.json` v2 → v3 sur tablette n'est pas vérifiée ; elle le sera lors de la recette de TAL-2B, après une sauvegarde explicite de `chatons.json`. Détails : `ARCHITECTURE.md`.
- **TAL-2B — Gestion des talents individuels** : *réalisé, recette fonctionnelle nominale validée (émulateur et tablette)*. Bouton Talents sur les cartes Partie et Chatons (point doré : initiaux à renseigner) ; fenêtre de gestion (initiaux attribués ensemble après confirmation explicite, acquis ajoutés depuis le référentiel et retirés après confirmation, description par icône d'information) ; identifiants sans définition affichés avec leur raison ; consultation et retrait possibles référentiel indisponible ; choix des deux talents initiaux à la création (obligatoire référentiel disponible, création explicite sans talents sinon) ; brouillons et formulaire de création conservés à la rotation. Détails : `ARCHITECTURE.md`.
  - **Vérifié sur cible** : parcours nominal de la fenêtre des talents et de la création avec talents (attribution des initiaux après confirmation, acquisition, retrait, information). **Migration réelle de `chatons.json` v2 → v3 vérifiée** après la première modification, par comparaison UUID par UUID avec la sauvegarde v2 faite avant le déploiement : version 3 ; les 7 Chatons d'origine sont conservés à l'identique (champs et sacs à dos, objets compris) avec des talents vides ; seule différence, le Chaton de test créé pendant la recette (avec ses deux talents initiaux). La sauvegarde reste hors dépôt ; aucune restauration n'a eu lieu.
  - **Couvert uniquement par les tests JVM, non confirmé sur cible** : scénarios dégradés — référentiel indisponible pendant l'utilisation de la fenêtre (consultation et retrait seuls, actions désactivées), création en mode dégradé (« Créer sans talents »), référentiel disparu entre le choix et la validation, identifiant sans définition (raisons d'indisponibilité), refus d'attribution (talent inconnu ou déjà détenu), ouverture de la configuration du dossier depuis la fenêtre avec conservation du brouillon. La conservation des brouillons et du formulaire à la rotation n'a pas non plus été confirmée séparément. L'interface elle-même n'a pas de tests automatisés.
  - Hors périmètre, à arbitrer ensuite : import des talents des Chatons réels (données du dépôt privé).
- **TAL-3 — Vue rapide des talents du groupe** : *réalisé, recette fonctionnelle nominale validée sur tablette*. Bouton « Talents du groupe » dans l'onglet Partie, à côté de l'inventaire ; fenêtre en lecture seule des Chatons en jeu (même périmètre et même ordre que les sacs), talents initiaux puis acquis, icône d'information par talent (description résolue dans le référentiel courant), indication des talents initiaux à renseigner, identifiants sans définition affichés avec leur raison. Aucun changement de modèle ni de format. Détails : `ARCHITECTURE.md`.
  - **Vérifié sur cible** : parcours nominal (bouton, fenêtre, lignes de talents, descriptions). Les talents initiaux des cinq Chatons prédéfinis ont été renseignés depuis l'application ; la sauvegarde de `chatons.json` faite ensuite (dépôt de données privé) est valide en version 3, avec les talents initiaux présents et les sacs à dos des Chatons d'origine identiques à ceux de la version 2.
  - **Couvert uniquement par les tests JVM, non confirmé sur cible** : logique (périmètre, ordre, lignes, indicateurs, valeurs dérivées) et scénarios dégradés — référentiel indisponible, identifiant sans définition, aucun Chaton en jeu, rotation avec la fenêtre ou la description ouverte. L'interface n'a pas de tests automatisés.
  - **Constat de recette à traiter** : voir la refonte ergonomique dans « Prévu : autres pistes identifiées » (visibilité des boutons du groupe).
  - **Clôture du chantier** : TAL-0 à TAL-3 sont réalisés et validés ; le chantier Talents est clos. Restent hors chantier : la refonte ergonomique ci-dessus, l'expérience et la progression, et les scénarios dégradés non vérifiés sur cible.

## En cours

Aucun chantier en cours.

## Prévu : évolutions issues de la première partie réelle

Source : [`REX-01.md`](REX-01.md) (observations, décisions produit, règles métier). Aucun de ces éléments n'est commencé. **L'ordre détaillé des incréments sera fixé après la réflexion sur le cycle de vie des personnages** (voir plus bas) : les regroupements ci-dessous ne sont pas un ordre de réalisation.

### Priorités issues de l'utilisation réelle

Besoins constatés en partie (REX-01, O3 à O5) ou identifiés par la lecture des règles (B3, don de naissance) :

- **Référentiel des talents** et **talents acquis** : pris en charge par le chantier « Gestion des talents » (voir « Réalisé »).
- **Sac de voyage** : pris en charge par le chantier « Sacs à dos des Chatons » (voir « Réalisé »).
- **Don de naissance** : libellé et description.
- **Réorganisation des cartes personnages** selon le placement des joueurs (donnée de la session, pas du personnage).
- **Préparation scénaristique et aides à l'improvisation** : besoin majeur, de portée large, à découper avant tout développement.

### Besoins anticipés

Non constatés lors de la première partie (REX-01, B1 et B2), à confirmer à l'usage : persistance des personnages d'une aventure à l'autre et variation de la composition du groupe entre les sessions. Ils motivent le chantier préalable ci-dessous.

### Gestion des personnages

- Référentiel et gestion des talents : réalisés (voir « Réalisé »).
- Sac de voyage.
- Don de naissance.
- Expérience et progression (expérience actuelle et totale, nouveaux talents ; modalités à vérifier dans le livre de base).
- Grimoire.
- Biographie et historique (participations, expérience, talents, objets, événements narratifs).

### Animation des parties

- Gestion des sessions et de leurs participants.
- Réorganisation des cartes personnages.
- Vue synthétique et fiche détaillée.
- Clarification des aides aux règles : qualité (seuil), avantage et désavantage (dé en plus ou en moins), relance par objet important ou don pertinent, cumul possible. La pertinence reste appréciée par le MJ et n'est pas automatisée. Le calculateur de succès, peu utilisé, n'est pas à enrichir sans besoin confirmé.

### Accompagnement scénaristique

- Préparation et organisation des scénarios ; gestion des scènes.
- Cartes et illustrations (la visionneuse de carte, réalisée, en est une première brique).
- Nuages de mots, pense-bêtes et indices, aides à l'improvisation.
- Secrets et révélations : piste exploratoire, notamment pour le personnage du MJ.

### Chantier préalable : cycle de vie des personnages

Réflexion architecturale à mener **avant** l'enrichissement important du modèle actuel (nom, joueuse, trois Qualités). Elle porte sur la distinction entre modèle réutilisable, personnage permanent, joueuse, scénario, scène, session et éventuellement campagne, selon les décisions métier de REX-01. Sont exclus à ce stade : figer des classes, des relations techniques ou des formats de persistance, et introduire de l'Event Sourcing. Tout changement de format suivra la politique de migration d'`ARCHITECTURE.md`.

### Séparation logiciel et données

Les référentiels et contenus issus du matériel de jeu vivent dans un dépôt privé distinct du dépôt applicatif (voir `README.md`, « Contenus protégés »). À concevoir : format et contrat des référentiels, déploiement des données sur la tablette, persistance des données évolutives des personnages. Le moteur ne doit dépendre d'aucun contenu embarqué.

### Racine de données externe (carte SD) — configuration d'accès réalisée (TAL-1A), migration des données non commencée

Le volet « choisir et conserver le dossier » est réalisé en lecture seule par TAL-1A (voir « En cours » et `ARCHITECTURE.md`) ; le reste de cette section (déplacement des données évolutives, écriture) n'est pas commencé et exigera une permission d'écriture, donc une nouvelle sélection du dossier.

Décision : sortir les données métier du stockage interne privé de l'application et les centraliser dans un dossier accessible de la carte SD de la tablette (cible actuelle : `Documents/DCCompanion` sur la carte). Les référentiels de jeu et les données évolutives y sont distingués (mêmes deux familles que dans le dépôt de données privé). Aucune migration des données existantes n'est faite à ce stade.

Approche : s'inspirer de la configuration d'une racine externe de MusicTrainer (dossier choisi par l'utilisateur via le sélecteur de dossier Android, permission persistante), en restant proportionné aux besoins.

Exigences :

- la migration préserve toutes les données existantes (sauvegarde de référence préalable, copie vérifiée avant tout changement de source) ;
- une **source de vérité unique** à tout instant : jamais deux copies modifiables en parallèle ;
- cas explicites de carte absente, retirée, en lecture seule ou de permission perdue : état visible, aucune écriture ailleurs en silence, aucune création d'un jeu de données vide qui masquerait l'existant, reprise possible.

Points à étudier avant conception :

- garanties du SAF : l'écriture atomique actuelle (fichier temporaire puis déplacement) n'est pas supposée transposable — atomicité du renommage, écrasement par flux (`w` contre `wt`), troncature en cas d'interruption, disponibilité de `moveDocument`/`renameDocument` selon le fournisseur ;
- stratégie d'intégrité compensatoire : vérification par relecture, somme de contrôle ou révision dans le fichier, copie de secours (génération précédente) conservée, détection de fichier tronqué ;
- performance et robustesse d'accès à la carte (latence, écritures fréquentes liées aux compteurs) ;
- cohabitation avec la politique de migration et les invariants de `ARCHITECTURE.md` (propriétaire unique par collection, mutations validées, fichier corrompu préservé).

## Prévu : autres pistes identifiées

Sans ordre de priorité arrêté :

- sauvegarder et restaurer le tirage en cours (et éventuellement l'onglet sélectionné) ;
- faciliter le passage d'un personnage à un test (lien entre l'onglet de suivi et le tirage, éventuellement via le nom de la joueuse) ;
- enrichir progressivement les fiches de personnage ;
- notes et aides à la préparation des parties ;
- améliorer la gestion du cycle de vie et ajouter des tests d'interface (aucun test d'interface automatisé aujourd'hui) ;
- **refonte ergonomique de l'interface** (UI) : traiter notamment le manque de visibilité des boutons « Talents du groupe » et « Inventaire du groupe » (« Sacs à dos du groupe ») de l'onglet Partie, deux icônes seules à côté de « + Mettre un Chaton en jeu » (constat de la recette de TAL-3) ; à examiner avec l'ensemble des icônes d'action des cartes ;
- consolider l'architecture et la documentation au rythme des besoins ;
- remplacer les pictogrammes `ic_stat_*` et `ic_action_*` par les SVG d'origine de Material Icons (ou autre jeu) avec mentions de licence, comme pour les Qualités.

## À arbitrer

- Ordre des incréments : à fixer après la réflexion sur le cycle de vie des personnages.
- Priorité des pistes de « Prévu : autres pistes identifiées » : à décider après les prochaines parties.
- Format et contrat des référentiels externes (le premier : `referentiels/talents.json`, relatif à la racine configurée) ; déploiement sur la tablette. L'emplacement et le mode d'accès sont décidés (dossier choisi avec le sélecteur Android, lecture seule : TAL-1A).
- Modélisation des personnages permanents, des sessions et de l'historique (voir chantier préalable).
- Avenir de l'écran de tirage, peu utilisé en partie (conserver, simplifier, enrichir).
- Forme des aides à l'improvisation, des nuages de mots et de la gestion des secrets.
- Licence de distribution du code : non définie.
- Association joueuse ↔ Chaton : modélisée par DEV-01.2 (nom de joueuse unique porté par le Chaton). Reste à arbitrer : transfert direct, distinction entre renommer et changer de joueuse, éventuel registre des joueuses (non retenu à ce stade).

## Différé ou écarté (AUDIT-01)

- DC-03 : réussite avec complication — non confirmée par les règles du livret d'initiation ; moteur de résolution inchangé. À rouvrir seulement si les règles le confirment.
- DC-05 : accessibilité des dés.
- DC-06 : conservation des formulaires à la rotation de l'écran.
- DC-10 : ergonomie des petites fenêtres.

## Maintenance de ce document

À chaque fonctionnalité fusionnée : déplacer l'élément vers « Réalisé », mettre à jour « En cours », et reporter les décisions d'architecture dans `ARCHITECTURE.md` (pas ici).

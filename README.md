# 🐾 D&C Companion

**Les dés dans les mains des joueurs, les règles à portée du conteur.**

D&C Companion est une application Android d'assistance au maître du jeu pour le jeu de rôle **Donjons & Chatons**.

Elle est née d'un besoin très concret : faciliter l'animation d'une première partie d'initiation, sans interrompre la narration pour consulter les règles ou effectuer des calculs.

L'application ne remplace ni les dés physiques, ni les fiches de personnage, ni le livret de jeu. Elle accompagne le conteur pendant la partie.

## Fonctionnalités

### 🎲 Tirage

Un assistant de résolution de tests :

- sélection de la Qualité et de sa valeur ;
- sélection de la difficulté ;
- prise en compte des avantages et désavantages ;
- saisie manuelle des résultats des dés physiques ;
- calcul des succès et détection des triples ;
- prise en compte des Points d'amitié dépensés ;
- mise à jour immédiate du résultat lors d'une modification ;
- accès permanent à un pense-bête des règles essentielles.

### ❤️ Suivi des personnages

Un tableau de bord pour suivre l'état des Chatons :

- création, modification et suppression des personnages ;
- saisie des trois Qualités : Costaud, Malin et Mignon ;
- calcul automatique des maximums de cœur et d'amitié ;
- ajustement des Points de cœur et d'amitié au fil de la partie ;
- indication d'un personnage temporairement hors-jeu.

### 📚 Bibliothèque de fiches

Un catalogue de fiches réutilisables, indépendant du groupe en jeu :

- création, modification et suppression (avec confirmation) de fiches : nom et trois Qualités ;
- identification des fiches actuellement en jeu ;
- depuis l'onglet de suivi, le bouton d'ajout propose de créer un personnage manuellement ou de choisir une fiche : les fiches déjà en jeu sont indisponibles ;
- un personnage créé depuis une fiche en est une copie indépendante (nom et Qualités copiés, points de cœur et d'amitié au maximum) qui garde seulement la référence de sa fiche d'origine ;
- une même fiche ne peut pas être en jeu plusieurs fois simultanément ; retirer le personnage du groupe la rend de nouveau disponible ;
- modifier une fiche ne modifie pas les personnages déjà créés ; une fiche utilisée par un personnage actif ne peut pas être supprimée, ni aucune fiche tant que l'état du groupe est inconnu (chargement en cours ou lecture impossible).

Les trois onglets disposent d'un état indépendant, porté par son propre ViewModel. Les données sont conservées lors des changements d'onglet et des rotations de l'écran. Les personnages sont en outre sauvegardés automatiquement sur l'appareil et restaurés au lancement suivant.

## Philosophie

- **Game First** : le jeu et les échanges entre les joueurs restent au premier plan.
- **Physical Dice First** : les joueurs lancent leurs propres dés.
- **Local First** : aucune connexion internet nécessaire au fonctionnement actuel.
- **Tablet First** : une interface pensée pour une tablette en paysage, également utilisable en portrait.
- **KISS** : privilégier les solutions simples, lisibles et proportionnées aux besoins.
- **Testable by Design** : isoler les règles métier pour les tester indépendamment de l'interface.

## Architecture actuelle

Le prototype repose sur Kotlin, Jetpack Compose et une architecture MVVM simple : trois ViewModels indépendants (tirage, personnages actifs, bibliothèque de fiches), rattachés à l'Activity, qui n'ont aucune référence les uns vers les autres. `Root` est le seul endroit où des données d'un ViewModel (fiches, fiches en jeu) sont transmises à l'écran d'un autre. Ils exposent des états en lecture seule à l'interface et reçoivent les modifications par des méthodes d'événement (`onXxx`). L'onglet sélectionné est conservé dans `Root` avec `rememberSaveable`. `CharactersViewModel` dépend d'une interface de stockage injectée par constructeur et assemblée dans `MainActivity` par une `ViewModelProvider.Factory` simple, sans framework d'injection.

| Composant | Responsabilité |
| --- | --- |
| `MainActivity.kt` | Cycle de vie, création des ViewModels (factory simple pour ceux qui ont un store) et assemblage |
| `ui/Root.kt` | Navigation entre les trois onglets et orchestration des données échangées entre écrans |
| `ui/resolution/` | Onglet Tirage : `ResolutionScreen.kt` (écran), `DiceInput.kt` (saisie des dés), `RulesPanel.kt` (pense-bête des règles) |
| `ui/characters/` | Onglet Suivi : `CharactersScreen.kt` (écran, états de chargement et de sauvegarde), `CharacterCard.kt` (carte et compteurs), `CharacterDialog.kt` (formulaire nom et Qualités, partagé avec la bibliothèque), `AddCharacterDialogs.kt` (choix manuel ou fiche, sélecteur de fiche) |
| `ui/library/LibraryScreen.kt` | Onglet Bibliothèque : liste des fiches, création, modification, suppression, fiches en jeu |
| `ui/components/CommonComponents.kt` | Composants partagés : `Panel`, `Label`, `Choice`, `BigButton`, `LoadProblem`, `Banner` |
| `ui/theme/Palette.kt` | Couleurs de l'ambiance parchemin |
| `ResolutionViewModel.kt` | État du tirage : Qualité, difficulté, circonstances, dés, amitié dépensée, résolution, réinitialisation |
| `CharactersViewModel.kt` | État du suivi : liste des personnages, identifiants, noms automatiques, ajout (manuel ou depuis une fiche), modification, suppression, compteurs, fiches en jeu |
| `CharacterTemplatesViewModel.kt` | État de la bibliothèque : fiches, création (génération de l'UUID), modification, suppression protégée |
| `persistence/ICharacterStore.kt` | Contrat de chargement (`Missing`, `Loaded`, `Failed`) et de sauvegarde (`Result<Unit>`) |
| `persistence/JsonCharacterStore.kt` | Stockage dans `characters.json` (stockage interne privé), hors du thread UI, écriture atomique par fichier temporaire puis déplacement |
| `persistence/CharacterCollectionDto.kt` | Données sérialisables (version du format, prochain identifiant, personnages avec référence facultative à leur fiche) et leur validation, sans logique métier |
| `persistence/ICharacterTemplateStore.kt`, `JsonCharacterTemplateStore.kt`, `CharacterTemplateCollectionDto.kt` | Même principe pour la bibliothèque : `characterTemplates.json`, fiches identifiées par UUID |
| `persistence/AtomicWrite.kt` | Écriture atomique (fichier temporaire synchronisé puis déplacement) partagée par les deux stores |
| `Resolution.kt` | Calcul déterministe des résultats des tests |
| `Character.kt` | Données et règles de suivi des personnages, création depuis une fiche, génération des noms par défaut |
| `CharacterTemplate.kt` | Fiche réutilisable (identité = UUID), fiches en jeu, `TemplatesInPlay` (connu ou inconnu) |
| `ResolutionTest.kt`, `CharacterTest.kt`, `DefaultNameTest.kt` | Tests unitaires des règles métier |
| `ResolutionViewModelTest.kt`, `CharactersViewModelTest.kt` | Tests unitaires des responsabilités des ViewModels |
| `CharactersViewModelPersistenceTest.kt`, `JsonCharacterStoreTest.kt`, `FakeCharacterStore.kt` | Tests de la persistance : ViewModel avec un faux store, store JSON sur de vrais fichiers temporaires |

Les règles métier restent dans `Resolution.kt` et `Character.kt`, séparées de l'interface et des ViewModels, et sont validées par des tests JVM. Il n'y a ni repository intermédiaire, ni base de données, ni framework d'injection de dépendances à ce stade.

### Bibliothèque de fiches : identité et persistance

- Chaque fiche est identifiée par un UUID aléatoire, généré une seule fois à sa création puis conservé à chaque modification et sauvegarde. Il n'y a pas de compteur partagé : si `characterTemplates.json` est perdu et recréé, les nouvelles fiches ne peuvent pas entrer en collision avec les références que gardent les personnages actifs.
- Un personnage garde en `templateId` l'UUID de sa fiche d'origine (absent s'il a été créé manuellement). Son propre identifiant numérique reste indépendant.
- `characterTemplates.json` (version 1) contient la liste des fiches. Il a les mêmes garanties que `characters.json` : sauvegarde automatique, écriture atomique et ordonnée, erreurs explicites, fichier illisible préservé.
- **Format de `characters.json`.** La version 2 ajoute le champ facultatif `templateId` (chaîne UUID). Un fichier de version 1 se charge sans perte (identifiants, points courants, prochain identifiant) et ses personnages sont considérés comme créés manuellement ; il n'est jamais réécrit au chargement et passe en version 2 à la première sauvegarde. Un fichier où deux personnages référencent la même fiche, ou dont une référence n'est pas un UUID, est refusé et préservé.
- Le format de fiches à identifiants numériques envisagé en cours de développement n'a jamais été persisté ni publié : aucune migration n'est nécessaire.

### Persistance des personnages

- Chaque modification est sauvegardée automatiquement ; seul le dernier état est écrit, dans l'ordre, par un unique consommateur.
- Le fichier contient la version du format, le prochain identifiant et, pour chaque personnage, son identifiant, son nom, ses trois Qualités et ses points courants. Les maximums de cœur et d'amitié sont recalculés par les règles métier.
- Fichier absent : première utilisation, collection vide.
- Fichier corrompu, incomplet, d'une version incompatible ou incohérent : erreur de chargement. Le fichier est préservé, la collection est verrouillée (aucune modification ni sauvegarde) et l'utilisateur peut réessayer.
- Échec de sauvegarde : l'état reste en mémoire, un bandeau informe l'utilisateur et permet de réessayer.
- Le tirage et l'onglet sélectionné ne sont pas persistés.

## Construction du projet

### Prérequis

- Android Studio ;
- le SDK Android et le JDK attendus par la configuration Gradle du projet ;
- un émulateur ou un appareil Android pour la validation de l'interface.

Ouvrir le projet dans Android Studio, synchroniser Gradle, puis sélectionner la configuration `app` et lancer l'application.

### Ligne de commande

Depuis la racine du dépôt, sous Linux ou macOS :

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Sous Windows :

```bat
gradlew.bat assembleDebug
gradlew.bat testDebugUnitTest
```

## Validation

Les tests unitaires couvrent notamment :

- les seuils de réussite ;
- les tests avec deux, trois ou quatre dés ;
- les triples, y compris lors d'un échec ;
- les succès supplémentaires liés à l'amitié ;
- les maximums et les bornes des compteurs de personnage ;
- la génération des noms par défaut ;
- les responsabilités de chaque ViewModel (saisie des dés, recalcul du résultat, réinitialisation, ajout, modification et suppression de personnages) ;
- la persistance : première utilisation, sauvegarde puis relecture, collection vide, conservation des points et des identifiants, fichier invalide ou incompatible, échecs de lecture et d'écriture, absence d'écrasement après une erreur de chargement, sauvegardes successives.

- la bibliothèque : création, modification et suppression des fiches, UUID générés une seule fois et restaurés, catalogue recréé sans collision, instanciation d'un personnage depuis une fiche, refus d'une seconde instanciation, nouvelle instanciation après retrait du groupe, indépendance entre fiche et personnage, protection des fiches en jeu ou lorsque l'état du groupe est inconnu, persistance du catalogue et migration de `characters.json`.

La suite compte actuellement 119 tests JVM, tous réussis.

La conservation des données lors des changements d'onglet et des rotations, ainsi que la sauvegarde et la restauration des personnages après fermeture complète de l'application, ont été validées manuellement sur une tablette Lenovo, de même que la bibliothèque de fiches, la migration des données et leur persistance. La validation de l'ergonomie se poursuit en conditions réelles de jeu.

## État du projet

D&C Companion est un prototype en cours de consolidation.

Les fonctionnalités de tirage, de suivi des personnages et de bibliothèque de fiches sont implémentées. Les personnages sont sauvegardés et restaurés entre deux lancements ; cette fonctionnalité est implémentée et validée sur tablette. Le tirage en cours et l'onglet sélectionné restent en mémoire : une fermeture complète de l'application les réinitialise.

## Orientations envisagées

Les prochaines évolutions seront guidées par les retours des parties :

- [x] sauvegarder et restaurer les personnages ;
- [ ] sauvegarder et restaurer le tirage en cours ;
- [ ] améliorer la gestion du cycle de vie et les tests d'interface ;
- [ ] faciliter le passage d'un personnage à un test ;
- [x] constituer une bibliothèque de fiches réutilisables ;
- [ ] enrichir progressivement les fiches de personnage ;
- [ ] ajouter des notes et aides à la préparation des parties ;
- [ ] consolider l'architecture et la documentation au rythme des besoins.

Ces pistes ne constituent pas une feuille de route figée.

## Du Quick & Dirty au Long & Clean

Le projet a commencé comme un prototype créé en une soirée pour une partie prévue le lendemain.

Il évolue désormais vers un outil durable, fondé sur les usages réels : d'abord jouer, observer les besoins, puis améliorer le logiciel par petits incréments. La propreté du code et la maintenabilité deviennent progressivement des objectifs, sans sacrifier la simplicité du produit.

> Faire simple, faire utile, puis faire propre.

## À propos

D&C Companion est un projet indépendant et non officiel. Il n'est ni affilié ni approuvé par les créateurs ou éditeurs de Donjons & Chatons.

Le jeu original et ses contenus restent la propriété de leurs ayants droit. L'application est conçue comme un outil complémentaire et nécessite les règles et le matériel de jeu appropriés.

La licence de distribution du code reste à définir.

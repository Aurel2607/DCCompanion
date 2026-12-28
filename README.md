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

Les deux onglets disposent d'un état indépendant, porté par son propre ViewModel. Les données sont conservées lors des changements d'onglet et des rotations de l'écran. Les personnages sont en outre sauvegardés automatiquement sur l'appareil et restaurés au lancement suivant.

## Philosophie

- **Game First** : le jeu et les échanges entre les joueurs restent au premier plan.
- **Physical Dice First** : les joueurs lancent leurs propres dés.
- **Local First** : aucune connexion internet nécessaire au fonctionnement actuel.
- **Tablet First** : une interface pensée pour une tablette en paysage, également utilisable en portrait.
- **KISS** : privilégier les solutions simples, lisibles et proportionnées aux besoins.
- **Testable by Design** : isoler les règles métier pour les tester indépendamment de l'interface.

## Architecture actuelle

Le prototype repose sur Kotlin, Jetpack Compose et une architecture MVVM simple : deux ViewModels indépendants, rattachés à l'Activity, qui n'ont aucune référence l'un vers l'autre. Ils exposent des états en lecture seule à l'interface et reçoivent les modifications par des méthodes d'événement (`onXxx`). L'onglet sélectionné est conservé dans `Root` avec `rememberSaveable`. `CharactersViewModel` dépend d'une interface de stockage injectée par constructeur et assemblée dans `MainActivity` par une `ViewModelProvider.Factory` simple, sans framework d'injection.

| Composant | Responsabilité |
| --- | --- |
| `MainActivity.kt` | Cycle de vie, création des ViewModels (factory simple pour `CharactersViewModel`) et assemblage |
| `ui/Root.kt` | Navigation entre les onglets |
| `ui/resolution/` | Onglet Tirage : `ResolutionScreen.kt` (écran), `DiceInput.kt` (saisie des dés), `RulesPanel.kt` (pense-bête des règles) |
| `ui/characters/` | Onglet Suivi : `CharactersScreen.kt` (écran, états de chargement et de sauvegarde), `CharacterCard.kt` (carte et compteurs), `CharacterDialog.kt` (création et modification) |
| `ui/components/CommonComponents.kt` | Composants partagés : `Panel`, `Label`, `Choice`, `BigButton` |
| `ui/theme/Palette.kt` | Couleurs de l'ambiance parchemin |
| `ResolutionViewModel.kt` | État du tirage : Qualité, difficulté, circonstances, dés, amitié dépensée, résolution, réinitialisation |
| `CharactersViewModel.kt` | État du suivi : liste des personnages, identifiants, noms automatiques, ajout, modification, suppression, compteurs |
| `persistence/ICharacterStore.kt` | Contrat de chargement (`Missing`, `Loaded`, `Failed`) et de sauvegarde (`Result<Unit>`) |
| `persistence/JsonCharacterStore.kt` | Stockage dans `characters.json` (stockage interne privé), hors du thread UI, écriture atomique par fichier temporaire puis déplacement |
| `persistence/CharacterCollectionDto.kt` | Données sérialisables (version du format, prochain identifiant, personnages) et leur validation, sans logique métier |
| `Resolution.kt` | Calcul déterministe des résultats des tests |
| `Character.kt` | Données et règles de suivi des personnages, génération des noms par défaut |
| `ResolutionTest.kt`, `CharacterTest.kt`, `DefaultNameTest.kt` | Tests unitaires des règles métier |
| `ResolutionViewModelTest.kt`, `CharactersViewModelTest.kt` | Tests unitaires des responsabilités des ViewModels |
| `CharactersViewModelPersistenceTest.kt`, `JsonCharacterStoreTest.kt`, `FakeCharacterStore.kt` | Tests de la persistance : ViewModel avec un faux store, store JSON sur de vrais fichiers temporaires |

Les règles métier restent dans `Resolution.kt` et `Character.kt`, séparées de l'interface et des ViewModels, et sont validées par des tests JVM. Il n'y a ni repository intermédiaire, ni base de données, ni framework d'injection de dépendances à ce stade.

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

La suite compte actuellement 75 tests JVM, tous réussis.

La conservation des données lors des changements d'onglet et des rotations, ainsi que la sauvegarde et la restauration des personnages après fermeture complète de l'application, ont été validées manuellement sur une tablette Lenovo. La validation de l'ergonomie se poursuit en conditions réelles de jeu.

## État du projet

D&C Companion est un prototype en cours de consolidation.

Les fonctionnalités de tirage et de suivi des personnages sont implémentées. Les personnages sont sauvegardés et restaurés entre deux lancements ; cette fonctionnalité est implémentée et validée sur tablette. Le tirage en cours et l'onglet sélectionné restent en mémoire : une fermeture complète de l'application les réinitialise.

## Orientations envisagées

Les prochaines évolutions seront guidées par les retours des parties :

- [x] sauvegarder et restaurer les personnages ;
- [ ] sauvegarder et restaurer le tirage en cours ;
- [ ] améliorer la gestion du cycle de vie et les tests d'interface ;
- [ ] faciliter le passage d'un personnage à un test ;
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

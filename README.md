# 🐾 D&C Companion

**Les dés dans les mains des joueurs, les règles à portée du conteur.**

D&C Companion est une application Android d'assistance au maître du jeu pour le jeu de rôle **Donjons & Chatons**.

Elle est née d'un besoin très concret : faciliter l'animation d'une première partie d'initiation, sans interrompre la narration pour consulter les règles ou effectuer des calculs.

L'application ne remplace ni les dés physiques, ni les fiches de personnage, ni le livret de jeu. Elle accompagne le conteur pendant la partie.

## Documentation

| Document | Contenu |
| --- | --- |
| `README.md` (ce fichier) | Vision, philosophie, fonctionnalités vues par l'utilisateur, environnement, construction |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Composants, modèle de données, persistance, invariants, conventions, tests |
| [`ROADMAP.md`](ROADMAP.md) | Réalisé, en cours, prévu, sujets à arbitrer, éléments écartés |
| [`CLAUDE.md`](CLAUDE.md) | Règles de travail pour les agents IA (Git, tests, maintenance de la documentation) |

Une session de développement (humaine ou IA) devrait lire ces trois documents dans cet ordre avant de modifier le code.

## Fonctionnalités actuelles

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
- nom de la joueuse (« Joueuse ») affiché entre parenthèses, en couleur atténuée, à la suite du nom du Chaton (en gras) et modifiable en cours de partie ; laissé vide, il devient automatiquement `Joueuse1`, `Joueuse2`… (jamais un nom déjà utilisé) ; une même joueuse peut contrôler plusieurs Chatons ;
- calcul automatique des maximums de cœur et d'amitié ;
- ajustement des Points de cœur et d'amitié au fil de la partie ;
- indication d'un personnage temporairement hors-jeu (0 Point de cœur) par un indicateur de sommeil 💤 dans l'en-tête de la fiche ;
- sauvegarde automatique sur l'appareil et restauration au lancement suivant.

### 📚 Bibliothèque de fiches

Un catalogue de fiches réutilisables (nom et trois Qualités), indépendant du groupe en jeu :

- création, modification et suppression (avec confirmation) ;
- identification des fiches actuellement en jeu ;
- depuis l'onglet de suivi, le bouton d'ajout propose de créer un personnage manuellement ou de choisir une fiche, puis de saisir le nom de la joueuse ;
- un personnage créé depuis une fiche en est une copie indépendante ; une même fiche ne peut pas être en jeu deux fois ; une fiche en jeu ne peut pas être supprimée.

Les règles détaillées de ces garanties sont dans [`ARCHITECTURE.md`](ARCHITECTURE.md).

### 🗺️ Carte

Un visualiseur de carte, utilisable hors connexion :

- choix d'une image PNG, JPEG ou WebP via le sélecteur de fichiers Android ;
- affichage dans tout l'espace disponible, zoom (pincement) et déplacement au doigt ;
- la carte est retrouvée au redémarrage ; si l'image n'est plus accessible, un bandeau propose d'en choisir une autre.

L'image reste dans son emplacement d'origine : elle n'est ni copiée ni fournie avec l'application.

### Limites actuelles

Le tirage en cours et l'onglet sélectionné ne sont pas persistés : une fermeture complète de l'application les réinitialise. Voir [`ROADMAP.md`](ROADMAP.md) pour la suite.

## Philosophie

- **Game First** : le jeu et les échanges entre les joueurs restent au premier plan.
- **Physical Dice First** : les joueurs lancent leurs propres dés.
- **Local First** : aucune connexion internet nécessaire au fonctionnement actuel.
- **Tablet First** : une interface pensée pour une tablette en paysage, également utilisable en portrait.
- **KISS** : privilégier les solutions simples, lisibles et proportionnées aux besoins.
- **Testable by Design** : isoler les règles métier pour les tester indépendamment de l'interface.

## Environnement technique

- Kotlin, Jetpack Compose, Material 3, architecture MVVM simple ; pas de base de données, de repository ni de framework d'injection ;
- `minSdk` 26, `targetSdk` 37, Java 11 ;
- versions exactes des dépendances (AGP, Kotlin, BOM Compose…) : `gradle/libs.versions.toml` ;
- tests JVM : JUnit 4, `kotlinx-coroutines-test`, `org.json` (l'`android.jar` n'en fournit que des stubs) ;
- données stockées en JSON dans le stockage interne privé de l'application.

## Construction du projet

Prérequis : Android Studio, le SDK Android et le JDK attendus par Gradle, un émulateur ou un appareil pour la validation de l'interface.

Dans Android Studio : ouvrir le projet, synchroniser Gradle, lancer la configuration `app`.

En ligne de commande, depuis la racine (`./gradlew` sous Linux/macOS, `gradlew.bat` sous Windows) :

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Si `JAVA_HOME` n'est pas défini (cas fréquent en dehors d'Android Studio), pointer vers le JDK embarqué d'Android Studio (dossier `jbr`).

## Du Quick & Dirty au Long & Clean

Le projet a commencé comme un prototype créé en une soirée pour une partie prévue le lendemain.

Il évolue désormais vers un outil durable, fondé sur les usages réels : d'abord jouer, observer les besoins, puis améliorer le logiciel par petits incréments. La propreté du code et la maintenabilité deviennent progressivement des objectifs, sans sacrifier la simplicité du produit.

> Faire simple, faire utile, puis faire propre.

## À propos

D&C Companion est un projet indépendant et non officiel. Il n'est ni affilié ni approuvé par les créateurs ou éditeurs de Donjons & Chatons.

Le jeu original et ses contenus restent la propriété de leurs ayants droit. L'application est conçue comme un outil complémentaire et nécessite les règles et le matériel de jeu appropriés.

La licence de distribution du code reste à définir.

Les pictogrammes des Qualités proviennent de [Lucide](https://github.com/lucide-icons/lucide) (licence ISC, et MIT pour l'icône issue de Feather) : voir [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md).

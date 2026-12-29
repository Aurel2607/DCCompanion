# 🐾 D&C Companion

**Les dés dans les mains des joueurs, les règles à portée du conteur.**

D&C Companion est un **compagnon du conteur** pour le jeu de rôle **Donjons & Chatons**, destiné à un **usage privé et familial**. Il a évolué d'un outil d'assistance aux règles vers un outil de préparation et d'animation, à la suite d'une première partie réelle.

Il est né d'un besoin très concret : faciliter l'animation d'une première partie d'initiation, sans interrompre la narration pour consulter les règles ou effectuer des calculs. Une première partie réelle a ensuite orienté la vision (voir [`REX-01.md`](REX-01.md)).

Le jeu physique reste au premier plan : dés, fiches de personnage, livret de jeu et échanges autour de la table. L'application accompagne la **préparation** et l'**animation** des parties, sans se substituer aux joueurs ni au conteur.

## Documentation

| Document | Contenu |
| --- | --- |
| `README.md` (ce fichier) | Vision, philosophie, fonctionnalités vues par l'utilisateur, environnement, construction |
| [`ARCHITECTURE.md`](ARCHITECTURE.md) | Composants, modèle de données, persistance, invariants, conventions, tests |
| [`ROADMAP.md`](ROADMAP.md) | Réalisé, en cours, prévu, sujets à arbitrer, éléments écartés |
| [`REX-01.md`](REX-01.md) | Retour d'expérience de la première partie réelle (observations, enseignements) |
| [`CLAUDE.md`](CLAUDE.md) | Règles de travail pour les agents IA (Git, tests, maintenance de la documentation) |

Une session de développement (humaine ou IA) devrait lire ces quatre documents dans cet ordre (`README.md`, `ARCHITECTURE.md`, `ROADMAP.md`, `REX-01.md`) avant de faire évoluer les fonctionnalités.

## Fonctionnalités actuelles

L'application compte cinq onglets, dans cet ordre : **Partie** (affiché au démarrage), **Chatons**, **Talents**, **Carte** et **Tirage**.

Vocabulaire métier : un *Chaton disponible* n'a pas de joueuse ; un *Chaton attribué* est durablement associé à sa joueuse (une joueuse, un seul Chaton, et réciproquement) ; un *Chaton en jeu* est un Chaton attribué participant à la partie en cours. Il n'existe pas de registre indépendant des joueuses : le Chaton est l'entité centrale. Ces états sont dérivés de l'information portée par le Chaton (voir [`ARCHITECTURE.md`](ARCHITECTURE.md)).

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

### ❤️ Partie (Chatons en jeu)

Un tableau de bord pour animer la partie : seuls les **Chatons en jeu** y figurent.

- mise en jeu d'un Chaton attribué (le même Chaton, sans copie) ;
- retrait du jeu (action réversible, aucune donnée supprimée ni réinitialisée) et remise en jeu avec l'état conservé ;
- modification des Qualités (Costaud, Malin, Mignon) et du nom ;
- nom de la joueuse affiché entre parenthèses, en couleur atténuée, à la suite du nom du Chaton (en gras) ; modifiable (il doit rester unique) ;
- calcul automatique des maximums de cœur et d'amitié ;
- ajustement des Points de cœur et d'amitié au fil de la partie ;
- **talents du groupe** : l'icône en forme d'étoile, à côté de celle de l'inventaire, ouvre en lecture seule les talents de tous les Chatons en jeu (mêmes Chatons et même ordre que l'inventaire) : un titre par Chaton, une ligne par talent (initiaux puis acquis), chacune avec une icône d'information qui affiche la description ; « Talents initiaux à renseigner » signale un Chaton dont les deux talents initiaux restent à attribuer ; un talent dont la définition est indisponible apparaît avec son identifiant. Aucune gestion depuis cette fenêtre (elle se fait depuis les cartes, voir « Chatons ») ;
- **inventaire du groupe** : l'icône de sac à dos à côté de « Mettre un Chaton en jeu » ouvre, en lecture seule, les sacs de tous les Chatons en jeu (nom du Chaton et du contenant, objets, ou « Sac vide ») ;
- indication d'un personnage temporairement hors-jeu (0 Point de cœur) par un indicateur de sommeil 💤 dans l'en-tête de la fiche ;
- sauvegarde automatique sur l'appareil et restauration au lancement suivant.

### 📚 Chatons

L'ensemble des Chatons, en deux sections :

- **Disponibles** : sans joueuse ; création, modification, suppression (avec confirmation) et attribution à une joueuse (icône de maillon dans l'en-tête de la carte ; nom saisi, ou `Joueuse1`, `Joueuse2`… si laissé vide) ;
- **Attribués** : associés à leur joueuse, en jeu ou non (indicateur « EN JEU ») ; modification possible ; **désattribution** (icône de maillon brisé à la place de la poubelle, avec confirmation) dès qu'ils ne sont plus en jeu : le Chaton redevient disponible avec toutes ses données, la joueuse est libérée, et une nouvelle attribution ne réinitialise rien ; pas de suppression d'un Chaton attribué (il faut le désattribuer d'abord) ;
- chaque carte affiche les points de cœur et d'amitié sous la forme actuel/maximum (par exemple 7/10), en lecture seule : ce sont les données conservées, jamais réinitialisées ici ;
- **sac à dos** : chaque Chaton, quel que soit son statut, a son sac (nom personnalisable, capacité modifiable — 5 par défaut — et objets en texte libre) ; nom et capacité se choisissent à la création, et l'icône de sac à dos (à droite de la ligne des points, sur les onglets Partie et Chatons) ouvre une fenêtre pour ajouter, modifier ou supprimer les objets ; le sac suit le Chaton à tous les changements de statut ;
- **talents** : chaque Chaton a deux talents initiaux (attribués ensemble, puis ni modifiables ni supprimables) et autant de talents acquis que souhaité (ajout et retrait). L'icône en forme d'étoile, à côté du sac à dos (onglets Partie et Chatons), ouvre la fenêtre des talents du Chaton ; un point doré signale que les deux talents initiaux sont à renseigner. Les talents se choisissent dans le référentiel (voir « Talents ») et chacun a une icône d'information qui affiche sa description. À la création d'un Chaton, les deux talents initiaux sont à choisir ; si le référentiel est indisponible, le Chaton se crée explicitement sans talents (« Créer sans talents ») et ils restent à renseigner ensuite. Si le référentiel est indisponible ou ne connaît plus un talent, le Chaton garde ses talents : ils restent consultables (identifiant et raison affichés) et les talents acquis restent retirables ;
- un Chaton nouvellement créé est disponible ; son attribution est une action distincte, puis sa mise en jeu se fait depuis l'onglet Partie ;
- une joueuse ne peut être associée qu'à un seul Chaton.

Les données existantes (personnages en jeu et fiches des versions précédentes) sont migrées automatiquement au premier lancement, sans perte (voir [`ARCHITECTURE.md`](ARCHITECTURE.md)). Les règles détaillées de ces garanties y sont aussi décrites.

### ✨ Talents

Le référentiel des talents, en lecture seule : une liste défilante (plusieurs colonnes sur tablette) avec le nom et la description de chaque talent, dans l'ordre du fichier.

- le référentiel est lu dans `referentiels/talents.json`, à l'intérieur du dossier de données (voir « Dossier de données ») ; il n'est ni fourni avec l'application ni copié sur l'appareil par elle ;
- une icône d'actualisation, toujours disponible, revérifie le dossier et relit le fichier ;
- si le référentiel ne peut pas être affiché, l'onglet dit pourquoi : dossier non configuré ou inaccessible, fichier introuvable, fichier inutilisable (format, version, identifiant en double, nom ambigu…), avec « Réessayer » et « Configurer le dossier » (la même fenêtre que l'icône dossier) ;
- changer de dossier n'affiche jamais les talents de l'ancien ; le reste de l'application ne dépend pas du référentiel.

Les talents de chaque Chaton se gèrent depuis ses cartes (voir « Chatons ») ; la vue des talents du groupe est dans l'onglet Partie.

### 🗺️ Carte

Un visualiseur de carte, utilisable hors connexion :

- choix d'une image PNG, JPEG ou WebP via le sélecteur de fichiers Android ;
- affichage dans tout l'espace disponible, zoom (pincement) et déplacement au doigt ;
- la carte est retrouvée au redémarrage ; si l'image n'est plus accessible, un bandeau propose d'en choisir une autre.

L'image reste dans son emplacement d'origine : elle n'est ni copiée ni fournie avec l'application.

### 📁 Dossier de données

Une icône de dossier, à droite des onglets, ouvre la configuration du **dossier de données externe** de l'appareil (par exemple `Documents/DCCompanion` sur la carte SD), où seront lus les référentiels de jeu (le premier : `referentiels/talents.json`, lu par l'onglet Talents) :

- choix ou changement du dossier avec le sélecteur de dossiers Android ; l'accès est en **lecture seule**, conservé au redémarrage ;
- trois états : non configuré, accessible, inaccessible (autorisation perdue, carte retirée, dossier déplacé) ; un point rouge sur l'icône signale un dossier à vérifier ; « Réessayer » revérifie l'accès ;
- choisir de nouveau le même dossier rétablit une autorisation perdue ;
- annulation ou échec d'un changement : la configuration précédente est conservée ;
- aucun onglet n'est bloqué par l'indisponibilité du dossier : l'application fonctionne sans.

### Limites actuelles

Le tirage en cours et l'onglet sélectionné ne sont pas persistés : une fermeture complète de l'application les réinitialise. Voir [`ROADMAP.md`](ROADMAP.md) pour la suite.

## Philosophie

- **Game First** : le jeu physique et les échanges entre les joueurs restent au premier plan.
- **Conteur First** : réduire la charge mentale du maître du jeu ; une fonction nouvelle se juge à l'aide qu'elle lui apporte avant ou pendant la partie.
- **Physical Dice First** : les joueurs lancent leurs propres dés et calculent eux-mêmes leurs succès.
- **Local First** : aucune connexion internet nécessaire au fonctionnement actuel.
- **Tablet First** : une interface pensée pour une tablette en paysage, également utilisable en portrait.
- **KISS** : privilégier les solutions simples, lisibles et proportionnées aux besoins, et développer progressivement à partir des besoins réels.
- **Testable by Design** : isoler les règles métier pour les tester indépendamment de l'interface.

### Logiciel et données : deux dépôts

- **Dépôt applicatif public** ([DCCompanion](https://github.com/Aurel2607/DCCompanion), celui-ci) : code du moteur, interfaces, architecture et documentation technique, contrats et formats de données, tests et données fictives.
- **Dépôt de données privé** (`DCCompanionData`) : référentiels de talents, dons et sorts, fiches et illustrations, cartes et contenus scénaristiques issus du matériel de jeu acquis par le propriétaire du projet.

### Contenus protégés

Le matériel de jeu reste la propriété de ses ayants droit. Les contenus qui en sont issus servent uniquement à un usage privé et familial, et ne doivent apparaître nulle part dans ce dépôt : ni dans le code, ni dans les ressources, ni dans les fixtures de test (qui utilisent des données fictives). Le moteur ne dépend d'aucun contenu de jeu embarqué. L'accès au dossier de données externe est configurable (voir « Dossier de données ») ; le déploiement des données et leur lecture restent à concevoir (voir [`ROADMAP.md`](ROADMAP.md)).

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

Les pictogrammes des Qualités et celui de désattribution proviennent de [Lucide](https://github.com/lucide-icons/lucide) (licence ISC, et MIT pour l'icône issue de Feather) : voir [`THIRD_PARTY_LICENSES.md`](THIRD_PARTY_LICENSES.md).

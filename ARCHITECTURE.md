# Architecture de D&C Companion

Document de référence technique. Il décrit l'**existant** ; ce qui est prévu ou à décider est dans [`ROADMAP.md`](ROADMAP.md). Vision et fonctionnalités : [`README.md`](README.md).

Paquet racine : `com.musictrainer.dccompanion` (sources dans `app/src/main/java/...`).

## 1. Principes structurants

- Kotlin, Compose, MVVM simple. Pas de repository, de base de données ni de framework d'injection : l'assemblage est manuel dans `DCCompanionApp`.
- **Un seul propriétaire par collection persistante, à l'échelle du processus.** Un gestionnaire (`CharacterGroupManager`, `TemplateLibraryManager`) détient l'état courant, le chargement initial, les mutations validées, le suivi des sauvegardes, l'unique écriture ordonnée et la reprise après erreur. Il vit dans un scope lié à l'`Application`, jamais à une Activity : détruire une Activity ou un ViewModel n'interrompt aucune sauvegarde et ne laisse aucune copie périmée.
- Les ViewModels sont de simples consommateurs : ils exposent l'état des gestionnaires en lecture seule et leur transmettent les événements (`onXxx`). Ils ne se connaissent pas entre eux.
- `ui/Root.kt` est le seul endroit où des données d'un ViewModel sont transmises à l'écran d'un autre ; `TemplateActions.kt` est le seul endroit où les deux collections sont combinées.
- Les règles métier vivent dans `Resolution.kt` et `Character.kt`, séparées de l'interface, et sont testées en JVM.

## 2. Composants

| Fichier / dossier | Responsabilité |
| --- | --- |
| `MainActivity.kt` | Cycle de vie ; crée les ViewModels (factory simple) à partir des gestionnaires de l'`Application` |
| `DCCompanionApp.kt` | `Application` : un gestionnaire par fichier, scope valable pour tout le processus |
| `CharacterGroupManager.kt` | Propriétaire du groupe actif : état, chargement, mutations, noms par défaut, sauvegarde |
| `TemplateLibraryManager.kt` | Propriétaire de la bibliothèque de fiches (même principe) |
| `SaveTracker.kt` | Révision en mémoire vs révision confirmée sur disque : sauvegarde en attente, en cours, en échec ou réussie |
| `TemplateActions.kt` | Mise en jeu et suppression d'une fiche : combine les deux collections, **revérifie toutes les conditions au moment de l'action** |
| `ResolutionViewModel.kt`, `Resolution.kt` | État du tirage et calcul déterministe des résultats |
| `CharactersViewModel.kt`, `CharacterTemplatesViewModel.kt` | Consommateurs des gestionnaires |
| `Character.kt` | Modèle `Character`, invariants, création (manuelle ou depuis une fiche), génération de noms |
| `CharacterTemplate.kt` | Fiche réutilisable (identité = UUID), `TemplatesInPlay` (connu ou inconnu) |
| `persistence/` | Contrats `ICharacterStore` / `ICharacterTemplateStore` (`Missing`, `Loaded`, `Failed` ; sauvegarde `Result<Unit>`), stores JSON, DTO versionnés, `AtomicWrite.kt` |
| `ui/Root.kt` | Navigation entre les trois onglets (onglet conservé par `rememberSaveable`) |
| `ui/resolution/` | Onglet Tirage : écran, saisie des dés, pense-bête des règles |
| `ui/characters/` | Onglet Suivi : écran, `CharacterCard`, `CharacterDialog` (formulaire partagé avec la bibliothèque), `AddCharacterDialogs.kt` (choix manuel/fiche, sélecteur de fiche, saisie de la joueuse) |
| `ui/library/LibraryScreen.kt` | Onglet Bibliothèque |
| `ui/components/CommonComponents.kt` | Composants partagés (`Panel`, `Label`, `Choice`, `BigButton`, `LoadProblem`, `Banner`) |
| `ui/theme/` | Thème parchemin (`Palette.kt`, `Color.kt`, `Theme.kt`, `Type.kt`) |

## 3. Modèle de données

**`Character`** (personnage actif) : `id` (Int, propre au groupe), `name`, `strong`/`smart`/`cute` (Qualités 1..6), `heart`, `friendship` (points courants), `templateId` (UUID de la fiche d'origine, `null` si créé manuellement), `playerName` (joueuse, jamais vide). Le constructeur fait respecter les invariants ; `playerName` n'a pas de valeur par défaut. Maximums dérivés, non stockés : cœur max = Costaud + Malin, amitié max = Mignon.

**`CharacterTemplate`** (fiche de bibliothèque) : UUID, nom, trois Qualités. Elle n'a **pas** de nom de joueuse : cette information appartient exclusivement au personnage actif.

Un personnage créé depuis une fiche en est une **copie indépendante** (nom et Qualités copiés, points au maximum) ; seule la référence `templateId` subsiste.

### Noms automatiques

`nextAvailableName(prefix, existing)` (comparaison insensible à la casse) alimente `nextDefaultName` (`ChatonN`) et `nextDefaultPlayerName` (`JoueuseN`). Règles : un nom vide ou blanc est remplacé par le premier `N` libre ; un nom saisi à la main est conservé même s'il existe déjà (une joueuse peut contrôler plusieurs Chatons) ; à la modification, un champ vide conserve la valeur actuelle.

## 4. Persistance

Deux fichiers JSON dans `filesDir` : `characters.json` (version de format **3**) et `characterTemplates.json` (version 1).

- Chaque modification valide est sauvegardée automatiquement ; seul le dernier état est écrit, dans l'ordre, par un unique consommateur par fichier. Une modification invalide ou sans effet ne change rien et ne déclenche aucune sauvegarde.
- Écriture atomique (fichier temporaire synchronisé puis déplacement), hors du thread UI.
- Fichier absent : première utilisation. Fichier corrompu, incomplet, de version incompatible ou incohérent : erreur de chargement, **fichier préservé**, collection verrouillée (aucune modification ni sauvegarde), réessai possible.
- Échec de sauvegarde : l'état reste en mémoire, un bandeau propose de réessayer.
- Limite acceptée : un arrêt brutal du processus pendant une écriture peut perdre la dernière modification ; aucune durabilité absolue n'est promise.
- Le tirage et l'onglet sélectionné ne sont pas persistés.

### Format de `characters.json`

| Version | Apport | Lecture des anciennes versions |
| --- | --- | --- |
| 1 | Format initial | Personnages lus comme créés manuellement |
| 2 | `templateId` facultatif (UUID canonique) | — |
| 3 | `playerName` obligatoire | v1/v2 : noms `Joueuse1`, `Joueuse2`… attribués de façon déterministe dans l'ordre des identifiants |

**Politique de migration (à conserver pour toute nouvelle version) :** aucune réécriture au chargement ; le fichier est mis à niveau lors de la première sauvegarde réussie ; identifiants, `nextId`, points et références sont préservés. Une version supérieure à la version courante est refusée et préservée.

### Invariants validés avant toute sauvegarde

Les mutations sont appliquées à une copie, validées par les mêmes règles que le format de fichier (`CharacterCollectionDto.validate`, fondée sur les invariants de `Character`) puis seulement appliquées. Contrôles : Qualités 1..6 ; points dans 0..maximum ; `playerName` non vide ; identifiants ≥ 1, uniques et strictement inférieurs à `nextId` (≥ 1) ; une fiche utilisée par au plus un personnage ; UUID comparés comme UUID (casse indifférente, forme canonique seule acceptée). Les collections exposées sont en lecture seule.

### Cohérence groupe ↔ bibliothèque

Invariant : une fiche référencée par le fichier du groupe existe toujours dans le fichier de la bibliothèque.

- Mise en jeu d'une fiche : seulement si elle existe encore, si la bibliothèque est **confirmée sur disque** et si le groupe est chargé ; refusée si la fiche est déjà en jeu. Vérifié à la confirmation effective (après le dialogue de nom de joueuse), jamais depuis un état capturé à l'ouverture d'un dialogue.
- Suppression d'une fiche : seulement si le groupe est chargé, **confirmé sur disque** et ne l'utilise pas.
- Le badge « EN JEU » reflète le groupe en mémoire ; il ne sert jamais à autoriser une suppression.

## 5. Conventions de développement

- **Langue** : interface et documentation en français ; identifiants et commentaires de code en anglais.
- **Mutations** : toujours via `mutate` du gestionnaire (copie candidate validée). Ne pas contourner par une écriture directe dans la liste d'état.
- **Nouveau champ persistant** : ajouter au modèle avec ses invariants, au DTO, aux deux sens de `JsonCharacterStore`, incrémenter la version, respecter la politique de migration ci-dessus, tester la migration depuis chaque version précédente.
- **Actions croisant les deux collections** : uniquement dans `TemplateActions.kt`, en revérifiant les conditions au moment de l'action.
- **ViewModels** : aucune référence entre eux ; ils ne possèdent ni copie de l'état ni sauvegarde.
- **Pictogrammes** : vecteurs XML teintés à l'affichage (`ic_*` dans `res/drawable`), sans dépendance d'icônes. Les `ic_quality_*` (Qualités) sont les icônes Lucide `dumbbell`, `lightbulb` et `smile` (tracés et style de trait d'origine, licence ISC ; `smile` dérive de Feather, licence MIT) : mentions dans l'en-tête de chaque fichier et textes de licence dans `THIRD_PARTY_LICENSES.md`. Les composants partagés sont `StatIcons.kt` (compteurs, maximums, Qualités) et `CardActions.kt`.
- **Périmètre** : pas d'entité ni de refactoring général non demandés ; garder les changements proportionnés (KISS).
- **Vérification technique** : `testDebugUnitTest` puis `assembleDebug` (voir `README.md`). Les règles de travail avec les agents IA sont dans `CLAUDE.md`.

## 6. Tests

Tests JVM dans `app/src/test/...` (aucun test d'interface automatisé à ce jour ; `androidTest` ne contient que l'exemple par défaut).

| Domaine | Fichiers principaux |
| --- | --- |
| Règles du tirage | `ResolutionTest`, `ResolutionViewModelTest` |
| Modèle et noms | `CharacterTest`, `DefaultNameTest`, `PlayerNameTest` |
| ViewModels | `CharactersViewModelTest`, `CharacterTemplatesViewModelTest`, `CharactersFromTemplateTest` |
| Persistance et migration | `JsonCharacterStoreTest`, `JsonCharacterTemplateStoreTest`, `CharactersViewModelPersistenceTest`, `CharacterStoreMigrationTest`, `PlayerNameTest` |
| Cycle de vie des sauvegardes | `SaveLifecycleTest`, `AuditFinalizationTest` |
| Cohérence des deux fichiers, protection des fiches | `CollectionConsistencyTest`, `TemplateProtectionTest`, `DataValidationTest` |

Doublures et fixtures : `FakeCharacterStore`, `FakeCharacterTemplateStore`, `SaveControl` (suspendre/faire échouer les écritures), `TestManagers.kt` (assemblage de test, `testCharacter`/`testNewCharacter` réservés aux tests). Les ViewModels de test se créent après `Dispatchers.setMain`.

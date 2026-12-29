# Architecture de D&C Companion

Document de référence technique. Il décrit l'**existant** ; ce qui est prévu ou à décider est dans [`ROADMAP.md`](ROADMAP.md). Vision et fonctionnalités : [`README.md`](README.md).

Paquet racine : `com.musictrainer.dccompanion` (sources dans `app/src/main/java/...`).

## 1. Principes structurants

- Kotlin, Compose, MVVM simple. Pas de repository, de base de données ni de framework d'injection : l'assemblage est manuel dans `DCCompanionApp`.
- **Un seul propriétaire par collection persistante, à l'échelle du processus.** Le gestionnaire (`CharacterManager`) détient l'état courant, le chargement initial, les mutations validées, le suivi des sauvegardes, l'unique écriture ordonnée et la reprise après erreur. Il vit dans un scope lié à l'`Application`, jamais à une Activity : détruire une Activity ou un ViewModel n'interrompt aucune sauvegarde et ne laisse aucune copie périmée.
- Les ViewModels sont de simples consommateurs : ils exposent l'état des gestionnaires en lecture seule et leur transmettent les événements (`onXxx`). Ils ne se connaissent pas entre eux.
- Les écrans Partie et Chatons partagent un même ViewModel sur l'unique collection de Chatons : il n'existe plus de seconde collection à combiner.
- Les règles métier vivent dans `Resolution.kt` et `Character.kt`, séparées de l'interface, et sont testées en JVM.

## 2. Composants

| Fichier / dossier | Responsabilité |
| --- | --- |
| `MainActivity.kt` | Cycle de vie ; crée les ViewModels (factory simple) à partir des gestionnaires de l'`Application` |
| `DCCompanionApp.kt` | `Application` : le gestionnaire unique (`chatons.json`) et la source des anciennes données, scope valable pour tout le processus |
| `CharacterManager.kt` | Propriétaire de la collection de Chatons : état, chargement et migration initiale, mutations (attribution, mise en jeu, retrait…), noms par défaut, sauvegarde |
| `SaveTracker.kt` | Révision en mémoire vs révision confirmée sur disque : sauvegarde en attente, en cours, en échec ou réussie |
| `ResolutionViewModel.kt`, `Resolution.kt` | État du tirage et calcul déterministe des résultats |
| `CharactersViewModel.kt` | Consommateur du gestionnaire ; vues dérivées : disponibles, attribués, en jeu, attribués hors jeu |
| `Character.kt` | Modèle `Character` (le Chaton), invariants, états dérivés, génération de noms |
| `Backpack.kt` | Valeur `Backpack` (nom, capacité, objets) et ses invariants ; normalisation de la saisie |
| `BackpackDraft.kt` | Brouillon du sac en cours d'édition (nom, capacité, objets, objet saisi non ajouté, motif du dernier refus) ; porté par `CharactersViewModel` (`backpackDraft`) : il survit à une rotation de l'écran, sans passer par le `Bundle` d'état sauvegardé (aucune limite de taille induite) ; perdu si le processus est tué, comme les autres fenêtres |
| `ui/characters/PartyBackpacksDialog.kt` | Inventaire collectif en lecture seule (onglet Partie) : sacs des Chatons en jeu, dans l'ordre de l'écran Partie (`vm.inPlay`, mise à jour directe), un titre par Chaton (nom puis nom du contenant), une ligne par objet ou « Sac vide », sans compteur d'occupation ; liste paresseuse à plat (un élément par objet). Seul l'état d'ouverture est conservé à la rotation (`rememberSaveable`) ; aucun brouillon |
| `ui/characters/BackpackDialog.kt` | Fenêtre d'édition du sac, affichée une seule fois depuis `Root` pour les onglets Partie et Chatons ; un seul appel `onBackpackChanged` à l'enregistrement ; champ de capacité partagé avec la création |
| `persistence/` | Contrat `ICharacterStore` (`Missing`, `Loaded`, `Failed` ; sauvegarde `Result<Unit>`), `JsonCharacterStore`, DTO versionné (`CharacterCollectionDto`, `validateConsistency`), `AtomicWrite.kt` ; `LegacyData.kt` : lecture seule des anciens fichiers et règles de migration |
| `ui/Root.kt` | Navigation entre les cinq onglets, dans l'ordre Partie (défaut), Chatons, Talents, Carte, Tirage (onglet conservé par `rememberSaveable`) ; une seule fenêtre du dossier de données, ouverte par l'icône dossier et par l'onglet Talents |
| `talents/TalentCatalog.kt`, `TalentCatalogParser.kt` | Référentiel des talents : valeurs immuables (`TalentDefinition`, `TalentCatalog`), états (`TalentCatalogState`) et problèmes typés (`CatalogProblem`) ; lecture stricte du fichier (fonction pure, sans Android) |
| `talents/TalentCatalogManager.kt`, `TalentCatalogViewModel.kt` | Unique propriétaire du catalogue : suit l'état du dossier de données, lit `referentiels/talents.json` hors du thread UI, ne garde jamais un résultat obsolète ; le ViewModel est un simple relais. Le gestionnaire est aussi la `ITalentCatalogSource` des Chatons |
| `talents/CharacterTalents.kt` | Talents d'un Chaton : valeur immuable `CharacterTalents` (identifiants seulement), règles pures (`TalentEdit`), résultats métier (`TalentResult`) et interface étroite `ITalentCatalogSource` |
| `dataroot/RootFileReader.kt`, `SafRootFileReader.kt` | Lecture en lecture seule d'un fichier par son chemin relatif à la racine (SAF) ; choix d'un enfant par nom (`resolveChild`, fonction pure) |
| `ui/talents/` | Onglet Talents (`TalentsScreen`), composant de description mutualisable (`TalentDescription`), liste de choix (`TalentPickerList`) et fenêtre des talents d'un Chaton (`TalentsDialogHost`) |
| `talents/PartyTalents.kt`, `ui/talents/PartyTalentsDialog.kt`, `TalentComponents.kt` | Vue en lecture seule des talents du groupe : sections immuables dérivées à chaque affichage (`partyTalentSections`), fenêtre de l'onglet Partie, et composants partagés avec la fenêtre d'un Chaton (`TalentLabel`, `TalentInfoButton`, `TalentInfoDialog`) |
| `talents/TalentLines.kt`, `TalentsDraft.kt` | Lignes d'affichage (`TalentLine`, `resolveTalentLines`), talents sélectionnables et messages d'indisponibilité (fonctions pures) ; brouillon de la fenêtre des talents, porté par `CharactersViewModel` (identifiants et états d'affichage seulement) |
| `ui/resolution/` | Onglet Tirage : écran, saisie des dés, pense-bête des règles |
| `ui/characters/` | Onglet Partie (ex-Suivi) : Chatons en jeu uniquement, `CharacterCard`, `CharacterDialog` (formulaire partagé avec l'onglet Chatons), `AddCharacterDialogs.kt` (saisie de la joueuse, sélecteur de mise en jeu) |
| `ui/chatons/ChatonsScreen.kt` | Onglet Chatons : sections Disponibles et Attribués, création, attribution, indicateur « EN JEU » |
| `ui/map/MapScreen.kt` | Onglet Carte : sélecteur SAF, décodage de l'image, zoom et déplacement |
| `dataroot/DataRoot.kt`, `DataRootManager.kt`, `DataRootViewModel.kt` | Dossier de données externe : contrats (`IDataRootStore`, `IDataRootAccess`), état (`DataRootState`), résultats (`DataRootOutcome`) ; le gestionnaire est l'unique propriétaire de l'état et des opérations (configurer, remplacer, rétablir l'accès, revérifier), créé par l'`Application`, indépendant de `CharacterManager` ; le ViewModel est un simple relais |
| `dataroot/PrefsDataRootStore.kt`, `SafDataRootAccess.kt`, `DirectoryUriRules.kt` | Configuration dans les `SharedPreferences` `dataroot` (voir « Dossier de données externe ») ; accès SAF en lecture seule ; règle de syntaxe de l'URI d'arbre et libellé lisible de l'emplacement (fonctions pures) |
| `ui/dataroot/DataRootDialog.kt` | Icône dossier (avec indicateur) en fin de ligne des onglets et fenêtre de configuration, mutualisable : toute fonction qui a besoin du dossier peut l'ouvrir |
| `MapViewModel.kt`, `persistence/IMapStore.kt` | Référence de la carte choisie (`StateFlow`) ; `PrefsMapStore` l'enregistre dans les `SharedPreferences` |
| `ui/components/CommonComponents.kt` | Composants partagés (`Panel`, `Label`, `Choice`, `BigButton`, `LoadProblem`, `Banner`) |
| `ui/theme/` | Thème parchemin (`Palette.kt`, `Color.kt`, `Theme.kt`, `Type.kt`) |

## 3. Modèle de données

**`Character`** (le Chaton, entité unique) : `id` (UUID permanent, jamais modifié), `name`, `strong`/`smart`/`cute` (Qualités 1..6), `heart`, `friendship` (points courants), `playerName` (joueuse, `null` = pas de joueuse, jamais vide), `inPlay` (participe à la partie), `backpack` (le sac à dos, voir ci-dessous), `talents` (identifiants des talents, voir ci-dessous). Le constructeur fait respecter les invariants, dont : un Chaton en jeu est attribué. Maximums dérivés, non stockés : cœur max = Costaud + Malin, amitié max = Mignon.

Les trois concepts métier sont **dérivés**, sans classes ni collections distinctes :

| Concept | Condition |
| --- | --- |
| Chaton disponible | `playerName == null` |
| Chaton attribué | `playerName != null` (association avec la joueuse, qui ne se défait que par la désattribution) |
| Chaton en jeu | attribué et `inPlay` |

`Character.status` (`CharacterStatus` : `FREE`, `ASSOCIATED`, `IN_PLAY`) est la propriété calculée, en lecture seule et non persistée, qui interprète `playerName` et `inPlay` en un seul endroit ; `isAvailable`, `isAssigned` et `isInPlay` s'appuient sur elle (`FREE`, non `FREE`, `IN_PLAY`).

**`Backpack`** (un seul par Chaton, quel que soit son statut ; ni historique ni transfert) : `name` (non vide, sans espaces périphériques, défaut « Sac à dos »), `capacity` (entier strictement positif, sans borne maximale, défaut 5) et `items` (lignes de texte libre, non vides, sans espaces périphériques, ordre de saisie et doublons conservés, au plus `capacity`). Valeur immuable : `items` est une copie en lecture seule, modifiable uniquement par `CharacterManager.onBackpackChanged`, qui remplace nom, capacité et contenu en une seule étape (saisie nettoyée : espaces retirés, lignes vides supprimées ; nom vide = nom actuel). Une capacité hors bornes ou inférieure au contenu est refusée sans rien modifier (`BackpackResult.InvalidCapacity` / `OverCapacity`) ; une demande identique à l'état actuel est `Unchanged` : ce n'est pas un refus et aucune sauvegarde n'a lieu. Les autres mutations (statut, modification du Chaton, points) conservent le sac ; la suppression du Chaton le supprime. Nom et capacité se fixent à la création (`onCharacterCreated`). Aucun contenu de jeu n'est embarqué.

**`CharacterTalents`** (un seul par Chaton, quel que soit son statut ; **identifiants seulement**, jamais de nom ni de description) : `initial` (aucun tant que les deux talents initiaux ne sont pas attribués, puis exactement deux, distincts) et `acquired` (en nombre quelconque, sans plafond, dans l'ordre d'acquisition). Invariants du constructeur, strict (rien n'est réparé) : identifiants conformes à `[a-z][a-z0-9_]*` (règle de `TalentDefinition`), `initial` de taille 0 ou 2, **aucun doublon** sur l'ensemble initiaux + acquis. Valeur immuable : le constructeur copie les listes reçues et expose des vues en lecture seule de ses propres copies (ni les listes de l'appelant ni celles exposées ne peuvent la modifier). Deux Chatons peuvent détenir le même talent : aucun invariant de collection. Les règles sont pures (`withInitial`, `withAcquired`, `withoutAcquired` rendent `TalentEdit.Changed` ou `Refused`) et ne connaissent pas le catalogue ; `CharacterManager` ajoute le contrôle d'existence.

Mutations (`CharacterManager`, résultat `TalentResult`, aucune sauvegarde sur refus) :

| Mutation | Règles |
| --- | --- |
| `onInitialTalentsAssigned(id, premier, second)` | Les deux ensemble, une seule fois : jamais modifiés ni remplacés ensuite (`InitialAlreadyAssigned`) ; distincts (`SameInitialTalents`) ; aucun déjà acquis (`AlreadyHeld`, il faut d'abord le retirer) ; tous deux dans le catalogue, sinon rien n'est attribué |
| `onTalentAcquired(id, talent)` | Identifiant valide (`InvalidId`), non détenu (`AlreadyHeld`, initial ou acquis), présent dans le catalogue |
| `onTalentRemoved(id, talent)` | Seulement un talent acquis (`InitialNotRemovable`, `NotAcquired`) ; **ne consulte jamais le catalogue** : possible catalogue indisponible ou talent inconnu de celui-ci |

Ordre des contrôles : collection chargée (`Unavailable`), Chaton existant (`NotFound`), règles de la valeur, puis catalogue (`CatalogUnavailable` si non `Available`, `UnknownTalent`). Les règles passent donc avant le catalogue. L'existence n'est contrôlée **qu'à l'attribution** : le chargement, la validation, la sauvegarde et les autres modifications n'utilisent jamais le catalogue, donc un identifiant dont la définition a disparu est conservé tel quel (l'affichage « inconnu » relève de l'interface). La source du catalogue (`ITalentCatalogSource`) est un paramètre **obligatoire** du constructeur de `CharacterManager`, fourni par `DCCompanionApp` : une dépendance oubliée ne compile pas, elle ne passe jamais pour un catalogue indisponible.

Invariants de collection (`validateConsistency`, appliqués au fichier, aux mutations et à la migration) : UUID uniques ; une joueuse n'est associée qu'à un seul Chaton (noms comparés sans tenir compte de la casse ni des espaces périphériques). Il n'existe pas de registre indépendant des joueuses.

#### Cycle de vie du Chaton

```mermaid
flowchart TD
    A["Disponible"] -->|Attribuer| B["Attribué"]
    B -->|Désattribuer| A
    B -->|Mettre en jeu| C["En jeu"]
    C -->|Retirer du jeu| B
    A -->|Supprimer| D["Supprimé"]
```

Ce diagramme représente les **états fonctionnels** et les **transitions autorisées** ; il n'impose ni machine à états, ni `enum`, ni classes distinctes (les états restent dérivés de `playerName` et `inPlay`). « Supprimé » désigne la suppression définitive : ce n'est pas un état persisté.

Règles des transitions :

- **Attribuer** : réservé à un Chaton disponible ; une joueuse (nom comparé sans casse ni espaces périphériques) n'a qu'un seul Chaton.
- **Désattribuer** : réservé à un Chaton attribué **hors jeu** (un Chaton en jeu doit d'abord être retiré du jeu) ; ne supprime que l'association à la joueuse. L'UUID, le nom, les Qualités, les points et le reste sont conservés ; la joueuse est libérée ; une nouvelle attribution ne réinitialise rien. Confirmation demandée dans l'interface ; l'annulation ne déclenche ni mutation ni sauvegarde. Aucun mécanisme de réinitialisation n'existe.
- **Mettre en jeu** / **Retirer du jeu** : ne modifient que `inPlay` ; aucune copie, aucune donnée perdue ni réinitialisée.
- **Supprimer** : réservé à un Chaton **disponible**.

Désattribuer ne change pas le format de persistance : désattribuer retire simplement `playerName`. Hors périmètre actuel : transfert direct vers une autre joueuse, suppression d'un Chaton attribué. Renommer la joueuse d'un Chaton attribué reste possible comme correction du nom (unicité exigée) ; ce n'est pas un transfert.

### Noms automatiques

`nextAvailableName(prefix, existing)` (comparaison insensible à la casse) alimente `nextDefaultName` (`ChatonN`) et `nextDefaultPlayerName` (`JoueuseN`). Règles : un nom vide ou blanc est remplacé par le premier `N` libre ; un nom de joueuse saisi à la main déjà utilisé est refusé (une joueuse, un Chaton) ; à la modification, un champ vide conserve la valeur actuelle.

## 4. Persistance

**Carte** : seule la référence (URI SAF, texte) de l'image choisie est conservée, dans les `SharedPreferences` `map` (clé `mapUri`) ; l'image n'est jamais copiée ni embarquée. L'accès est gardé après redémarrage par `takePersistableUriPermission` (lecture seule) ; la permission de l'image remplacée est relâchée. Formats acceptés : PNG, JPEG, WebP. L'image est décodée hors du thread UI, sous-échantillonnée à 4096 px maximum par côté ; toute erreur de lecture (fichier supprimé, déplacé, permission perdue) affiche un bandeau proposant de choisir une autre carte. Zoom de 1× à 8×, déplacement borné à la zone d'affichage ; le zoom n'est pas conservé.

Un fichier JSON dans `filesDir` : **`chatons.json`** (version de format **3**), source de vérité unique de la collection de Chatons. Les anciens `characters.json` (v1–3) et `characterTemplates.json` (v1) ne sont lus qu'une fois, par la migration ci-dessous, et ne sont **jamais modifiés ni supprimés**.

- Chaque modification valide est sauvegardée automatiquement ; seul le dernier état est écrit, dans l'ordre, par un unique consommateur par fichier. Une modification invalide ou sans effet ne change rien et ne déclenche aucune sauvegarde.
- Écriture atomique (fichier temporaire synchronisé puis déplacement), hors du thread UI.
- Fichier absent : première utilisation. Fichier corrompu, incomplet, de version incompatible ou incohérent : erreur de chargement, **fichier préservé**, collection verrouillée (aucune modification ni sauvegarde), réessai possible.
- Échec de sauvegarde : l'état reste en mémoire, un bandeau propose de réessayer.
- Limite acceptée : un arrêt brutal du processus pendant une écriture peut perdre la dernière modification ; aucune durabilité absolue n'est promise.
- Le tirage et l'onglet sélectionné ne sont pas persistés.

### Dossier de données externe

Indépendant de `chatons.json` : aucun format de ce fichier ni aucune donnée de jeu n'est concerné. Le dossier est choisi avec `OpenDocumentTree` ; seule la **permission de lecture** est prise (`takePersistableUriPermission`), conservée entre les redémarrages. Les URI ne sont jamais construites à la main (`DocumentsContract`) ; l'identité d'un dossier est l'autorité du fournisseur plus l'identifiant d'arbre décodé, jamais le texte de l'URI. Aucune permission de stockage dans le manifeste.

- **Persistance** : fichier `SharedPreferences` `dataroot`, clés `directoryUri` (obligatoire quand configuré ; absente = jamais configuré), `displayName` et `displayLocation` (affichage seulement, jamais une source de vérité). Écriture synchrone (`commit`). Une configuration illisible (URI invalide, valeur d'un autre type, libellés sans URI) donne l'état `Unreadable` : elle n'est jamais réécrite par une lecture, seul un choix explicite de l'utilisateur la remplace.
- **État** : calculé par une vraie lecture, jamais mémorisé : `NotConfigured`, `Accessible`, `Inaccessible` (`PermissionLost` : permission absente ; `FolderUnavailable` : la lecture du dossier racine échoue ou ne donne pas un dossier), `Unreadable`. Il est recalculé au démarrage, à chaque retour de l'application au premier plan, à l'ouverture de la fenêtre et à « Réessayer ».
- **Changement de dossier** : la nouvelle permission est prise **avant** l'enregistrement ; l'ancienne n'est relâchée qu'**après** un enregistrement réussi. Annulation, permission refusée, dossier illisible ou échec d'enregistrement avec retour arrière confirmé : la configuration précédente et son accès sont conservés (une permission prise pour la tentative est rendue, sauf si elle était déjà détenue).
- **Échec d'enregistrement et retour arrière impossible** (`UNCERTAIN`) : le contenu stocké est inconnu, il n'est pas présenté comme restauré. Aucune permission n'est relâchée (l'un ou l'autre dossier peut être celui en vigueur après un redémarrage), `isStorageUncertain` signale un **état dégradé** (point rouge sur l'icône, bandeau dans la fenêtre), plus aucune écriture n'a lieu et tout changement est refusé tant qu'une lecture du stockage n'a pas confirmé le retour arrière (« Réessayer »). L'incertitude n'est mémorisée que pour la durée du processus : après un redémarrage, le fichier est relu tel qu'il est.
- **Resélection du même dossier** : « déjà configuré » seulement si la configuration **et** l'accès sont valides ; sinon la permission est reprise, ce qui rétablit un accès perdu (`Restored`), ou le résultat indique que le dossier reste inaccessible ou que la permission est refusée. Rien n'est enregistré ni relâché dans ce cas.
- **Observation** : `DataRootManager.observe` informe un consommateur de chaque état calculé (état courant livré tout de suite, puis après chaque vérification, même identique). C'est la seule voie de notification : elle est volontairement explicite, parce que l'observation d'un état Compose hors de l'interface dépend de l'envoi des notifications du snapshot global, qui n'est pas garanti avant la première composition. Un observateur qui échoue ne perturbe pas la configuration.
- **Concurrence et robustesse** : opérations sérialisées (un verrou), appels bloquants hors du thread principal, aucune exception ne remonte (un échec inattendu du stockage ou du fournisseur se lit comme « inutilisable »). Les journaux ne contiennent que des textes fixes (jamais d'URI ni de chemin).
- **Couverture de vérification** : tests JVM sur doublures pour tous les états et transitions ci-dessus (y compris l'état dégradé et la restauration d'une permission perdue). Recette sur tablette : seul le fonctionnement nominal a été joué (configuration, redémarrage, annulation, changement, rotation, non-régression). Le comportement **réel** du fournisseur de documents en mode dégradé (carte retirée, permission révoquée) n'a **pas** été vérifié sur cible : les doublures en sont une hypothèse (lecture du dossier racine qui échoue, permission absente de `persistedUriPermissions`).
- **Sauvegarde automatique Android** : les règles de sauvegarde du projet sont encore celles par défaut ; une configuration restaurée sur un autre appareil se lirait comme `PermissionLost` (rétablie en choisissant de nouveau le dossier).

### Gestion des talents d'un Chaton

- **Bouton Talents** (`ic_action_talents`) sur les cartes Partie et Chatons, à côté du sac ; un point doré signale « talents initiaux à renseigner » (tous les Chatons migrés depuis une v1 ou v2 le portent). La fenêtre est un hôte unique, affiché depuis `Root` (comme le sac), pilotée par `TalentsDraft` : un seul dialogue avec navigation interne (vue principale, choix d'un talent initial, ajout d'un acquis) et couches de confirmation ou d'information ; Retour ferme la couche la plus interne, puis la fenêtre ; un appui à l'extérieur ne fait rien.
- **Brouillon** : `CharactersViewModel.talentsDraft`, conservé à la rotation comme le brouillon du sac. Il ne contient que des identifiants et des états d'affichage ; les définitions sont résolues à chaque affichage dans le catalogue courant (`TalentLine.Defined` ou `Unresolved` avec sa raison : « référentiel indisponible » ou « introuvable dans le référentiel »). Ouvrir la fenêtre du dossier de données depuis les talents laisse le brouillon intact (les deux fenêtres sont superposées).
- **Actions** : aucun appel au gestionnaire avant une action confirmée. Attribution : les deux talents choisis, puis confirmation explicite précisant qu'ils ne seront plus modifiables ni supprimables, puis un seul appel `onInitialTalentsAssigned`. Acquisition : toucher un talent de la liste (déjà détenus exclus) appelle `onTalentAcquired`. Retrait : confirmation, puis `onTalentRemoved` ; seuls les acquis ont une corbeille. Un refus garde la fenêtre et les choix, et affiche la raison (`TalentResult.message`).
- **Référentiel indisponible** : consultation et retrait des acquis restent possibles ; choix, attribution et ajout sont désactivés, avec la raison et « Configurer le dossier ».
- **Création** (`CharacterManager.onCharacterCreatedWithTalents`, résultat `CreateResult` : `Created`, `Invalid`, `TalentsRefused`) : la création avec talents et la création sans talents passent par la même fonction privée `create`, et le contrôle d'existence est celui de l'attribution (`catalogRefusal`) ; si les talents sont refusés, **aucun Chaton n'est créé**. Formulaire : référentiel disponible, les deux talents sont obligatoires (« OK » inactif tant que non choisis) ; référentiel indisponible, le bouton devient « Créer sans talents » (création explicite, jamais automatique) ; si le référentiel disparaît entre le choix et la validation, la création est refusée et « Créer sans talents » est proposé. Les champs du formulaire et le choix des talents sont en `rememberSaveable`, comme l'état d'ouverture de la création : une rotation conserve le formulaire.
- Un Chaton créé sans talents, ou migré, est complété ensuite depuis son bouton Talents.

### Talents du groupe (lecture seule)

- Bouton `GroupTalentsButton` (même icône que les talents individuels, libellé « Talents du groupe », zone tactile 52 dp) à côté du bouton de l'inventaire du groupe, dans la rangée de « + Mettre un Chaton en jeu ». La fenêtre reprend `PartyBackpacksDialog` : les Chatons sont `vm.inPlay`, donc **le même périmètre et le même ordre** que la vue des sacs (suivis en direct).
- **Aucune copie** : `partyTalentSections(characters, catalog)` est une fonction pure rappelée à chaque composition ; elle ne garde rien. Les lignes sont celles de `resolveTalentLines` (initiaux puis acquis, sans distinction d'origine), les clés de la liste associent le Chaton et le talent (`talent-<chaton>-<talent>`).
- **Description** : la seule donnée conservée est l'identifiant du talent dont la description est ouverte (`rememberSaveable`) ; la définition est résolue dans l'état courant du référentiel à chaque affichage de `TalentInfoDialog` (partagée avec la fenêtre d'un Chaton).
- Chaton sans talents initiaux : ligne « Talents initiaux à renseigner » avec le point doré du bouton individuel. Référentiel indisponible : la raison est dite **une fois** en tête (`unavailableMessage`) et les lignes n'affichent que les identifiants ; identifiant absent d'un référentiel disponible : la raison est affichée sur la ligne. Icône d'information : zone tactile de 48 dp (`InfoTouchSize`), comme dans la fenêtre d'un Chaton.
- Aucune modification du modèle ni du format ; aucune gestion individuelle depuis cette fenêtre.

### Référentiel des talents (lecture seule)

Les talents sont des **données externes** : le fichier `referentiels/talents.json`, relatif à la racine configurée (voir ci-dessus), qui appartient au dépôt de données privé. Le dépôt applicatif n'en contient aucun (les tests utilisent des talents inventés) ; l'onglet Talents ne modifie ni `Character` ni `chatons.json`. Les Chatons ne conservent que des identifiants de talents (voir `CharacterTalents`) et ne dépendent jamais du catalogue pour être chargés ou sauvegardés.

| Élément | Règle |
| --- | --- |
| Racine | un objet JSON ; contenu supplémentaire après l'objet refusé |
| `version` | entier ; `1` est la seule version lue (inférieure : non prise en charge ; supérieure : « mettez l'application à jour »), vérifiée avant le reste |
| `talents` | tableau, éventuellement vide ; l'ordre du fichier est conservé |
| chaque talent | objet avec `id`, `name`, `description`, de vrais textes JSON (aucune conversion de type) ; `name` et `description` non vides |
| `id` | `[a-z][a-z0-9_]*`, unique (comparaison exacte) ; stable, jamais régénéré depuis le nom |
| tolérances | champs inconnus ignorés ; BOM UTF-8 toléré ; encodage UTF-8 strict |
| taille | 1 Mio au plus (lecture bornée) |

- **États** (`TalentCatalogState`) : `Loading`, `RootNotConfigured`, `RootUnavailable` (autorisation perdue, dossier introuvable, configuration illisible), `FileMissing`, `Invalid` (illisible, trop gros, encodage, JSON, structure, identifiant invalide ou en double, version, **ambiguïté**), `Available`. Les messages citent un rang, un champ ou un identifiant, jamais un nom ni une description.
- **Accès au fichier** : un niveau de dossier est listé par segment du chemin (`referentiels`, puis `talents.json`) ; aucun parcours récursif. Plusieurs documents de même nom dans un dossier (quel que soit leur type) donnent une **ambiguïté**, jamais le premier au hasard ; un seul document du mauvais type vaut « introuvable ». Nom comparé exactement (casse comprise).
- **Cycle de chargement** : le fichier est relu quand l'état du dossier change réellement (une vérification qui retrouve le même état ne relit pas) et sur demande explicite (icône d'actualisation de l'onglet, « Réessayer »), qui revérifie d'abord le dossier. Lecture et analyse hors du thread UI.
- **Jamais de donnée obsolète** : l'état exposé est **dérivé** à chaque lecture de l'état courant du dossier (un catalogue n'est montré que pour le dossier accessible dont il provient ; changer de dossier montre `Loading` immédiatement) ; il est abandonné dès que le dossier n'est plus accessible ; chaque lecture porte un numéro de requête et son résultat n'est enregistré que si c'est encore la dernière requête, décision prise sous verrou au moment d'enregistrer. Une lecture lente d'un ancien dossier ne peut donc pas remplacer le résultat courant, même si le fournisseur SAF (appel bloquant) ignore l'annulation. Une actualisation sur le même dossier garde le catalogue affiché jusqu'à l'arrivée du nouveau résultat.
- **Limite connue** : si l'état du dossier passe d'accessible à inaccessible puis revient au même dossier entre deux observations, le catalogue n'est pas relu automatiquement (même dossier) ; l'actualisation explicite le relit.
- **Couverture de vérification** : tests JVM sur doublures (analyse, résolution d'un chemin, états, cycle de relecture, lectures lentes sur de vrais threads). La lecture SAF réelle (`SafRootFileReader`) n'est couverte par aucun test JVM : elle a été vérifiée sur cible (émulateur et tablette) uniquement pour le parcours nominal. Les scénarios SAF dégradés (carte SD retirée, permission perdue, accès rétabli) et l'ambiguïté de noms réelle ne sont pas vérifiés sur cible ; le détail de l'état de la recette est dans `ROADMAP.md`.

### Format de `chatons.json`

| Version | Contenu |
| --- | --- |
| 1 | `characters` : liste de Chatons `id` (UUID canonique), `name`, `strong`, `smart`, `cute`, `heart`, `friendship`, `playerName` (absent = disponible), `inPlay` (booléen) |
| 2 | Version 1 + `backpack` obligatoire pour chaque Chaton : `name` (chaîne), `capacity` (entier), `items` (tableau de chaînes) |
| 3 | Version 2 + `talents` obligatoire pour chaque Chaton : `initial` et `acquired`, tableaux de chaînes (identifiants uniquement) |

**Migration v1 → v2.** Un fichier v1 se lit comme « tous les Chatons ont le sac par défaut, vide », sans autre changement. La lecture n'écrit rien : le fichier reste en v1 jusqu'à la première sauvegarde suivant une modification effective, qui l'écrit en v2 (les sauvegardes écrivent toujours la version courante). L'absence de `backpack` est normale en v1 uniquement : en v2 elle est une corruption (de même qu'un champ manquant, d'un autre type, ou un invariant non respecté), refusée sans valeur par défaut, fichier préservé ; un `backpack` dans un fichier v1 est refusé aussi. Une fois en v2, une ancienne version de l'application ne relit plus le fichier (version incompatible).
**Migration v2 → v3.** Même mécanisme : un fichier v1 ou v2 se lit comme « aucun Chaton n'a de talent » (`initial` et `acquired` vides, les deux talents initiaux restent à attribuer), toutes les autres données étant conservées à l'identique ; la lecture n'écrit rien et le fichier n'est réécrit, en v3, qu'à la première sauvegarde suivant une modification effective. `talents` est obligatoire et strictement typé en v3 (champ manquant, type différent, `initial` de taille autre que 0 ou 2, doublon, identifiant non conforme : fichier refusé et préservé, rien n'est coercé ni corrigé) et refusé dans un fichier v1 ou v2. Aucun catalogue n'intervient à la lecture ni à l'écriture. Aucune copie de sauvegarde supplémentaire n'est créée : la politique ci-dessous suffit. Une fois en v3, une ancienne version de l'application ne relit plus le fichier.
**Politique de migration (à conserver pour toute nouvelle version) :** une version supérieure à la version courante est refusée et préservée ; les données existantes ne sont jamais écrasées avant validation complète du résultat.

### Migration depuis `characters.json` + `characterTemplates.json` (DEV-01.2)

Elle n'a lieu que si `chatons.json` **n'existe pas** (`LoadResult.Missing`). Dès que ce fichier existe, il est l'unique source de vérité : les anciens fichiers ne sont plus lus, même si `chatons.json` devient illisible (erreur affichée, fichier préservé, aucun retour silencieux en arrière).

- Un personnage devient un Chaton attribué **en jeu**, avec son propre état (nom, Qualités, points, joueuse) ; s'il référence une fiche (par identifiant, jamais par nom), il prend l'UUID de la fiche, sinon un UUID est généré.
- Une fiche non référencée devient un Chaton **disponible**, points au maximum.
- Anciennes versions : v1 (personnages manuels) et v1/v2 (noms `Joueuse1`, `Joueuse2`… attribués dans l'ordre des identifiants) restent lisibles.
- **Données ambiguës ou invalides** (joueuse sur plusieurs Chatons, comparaison sans casse ni espaces périphériques ; fiche utilisée par plusieurs personnages ; identifiants en double ; valeurs hors bornes) : la migration est **bloquée**, une erreur explicite est affichée, `chatons.json` n'est pas créé et rien n'est supprimé, fusionné ni renommé. La résolution de ces cas reste à définir si elle se présente.
- Le résultat est entièrement construit et validé en mémoire, puis écrit de façon atomique ; la collection n'est utilisable qu'après confirmation de cette écriture initiale. En cas d'échec, la collection reste indisponible et un réessai est proposé.
- Absence des deux anciens fichiers : première utilisation, collection vide ; `chatons.json` est créé à la première modification.

### Invariants validés avant toute sauvegarde

Les mutations sont appliquées à une copie, validées par les mêmes règles que le format de fichier (`CharacterCollectionDto.validate`, fondée sur les invariants de `Character` et `validateConsistency`) puis seulement appliquées. Contrôles : Qualités 1..6 ; points dans 0..maximum ; `playerName` absent ou non vide ; en jeu ⇒ attribué ; UUID uniques, comparés comme UUID (casse indifférente, forme canonique seule acceptée) ; une joueuse, un seul Chaton. Les collections exposées sont en lecture seule.

Une seule collection, un seul fichier : il n'y a plus de cohérence à maintenir entre deux fichiers (les garde-fous introduits par l'audit DC-01 pour cet usage n'ont plus d'objet). L'attribution, la mise en jeu et le retrait sont des mutations simples, ordonnées et sauvegardées comme les autres ; un Chaton ne peut jamais être perdu ou dupliqué par un arrêt entre deux écritures.

## 5. Conventions de développement

- **Langue** : interface et documentation en français ; identifiants et commentaires de code en anglais.
- **Mutations** : toujours via `mutate` du gestionnaire (copie candidate validée). Ne pas contourner par une écriture directe dans la liste d'état.
- **Nouveau champ persistant** : ajouter au modèle avec ses invariants, au DTO, aux deux sens de `JsonCharacterStore`, incrémenter la version, respecter la politique de migration ci-dessus, tester la migration depuis chaque version précédente.
- **Données de test** : uniquement fictives ; les sauvegardes réelles (dépôt privé `DCCompanionData`) ne sont jamais utilisées comme fixtures.
- **ViewModels** : aucune référence entre eux ; ils ne possèdent ni copie de l'état ni sauvegarde.
- **Interface graphique** : pictogrammes, couleurs, tailles et espacements validés dans la référence ci-dessous ; pas de dépendance d'icônes.
- **Périmètre** : pas d'entité ni de refactoring général non demandés ; garder les changements proportionnés (KISS).
- **Vérification technique** : `testDebugUnitTest` puis `assembleDebug` (voir `README.md`). Les règles de travail avec les agents IA sont dans `CLAUDE.md`.

### Référence graphique (UI)

Choix validés visuellement sur tablette. À respecter, ou à faire évoluer ici en même temps que le code.

**Pictogrammes** : vecteurs XML dans `res/drawable`, teintés à l'affichage, décoratifs (le libellé accessible est porté par le parent). Composants partagés : `StatIcons.kt` (compteurs, maximums, Qualités) et `CardActions.kt` (actions).

| Élément | Pictogramme | Couleur | Taille |
|---|---|---|---|
| Points de cœur | cœur (`ic_stat_heart`) | `Bad` | icône 28 dp, valeur 24 sp gras |
| Points d'amitié | deux personnes (`ic_stat_group`) | `Gold` | icône 28 dp, valeur 24 sp gras |
| Costaud | haltère (`ic_quality_strong`) | `Terracotta` `#C4673F` | icône 28 dp, valeur 24 sp gras (`Ink`) |
| Malin | ampoule (`ic_quality_smart`) | `MutedBlue` `#5B7FA6` | icône 28 dp, valeur 24 sp gras (`Ink`) |
| Mignon | visage souriant (`ic_quality_cute`) | `Mauve` `#9468A8` | icône 28 dp, valeur 24 sp gras (`Ink`) |
| Maximums (dialogues d'édition) | cœur et deux personnes | `Bad`, `Gold` | icône 18 dp, valeur 14 sp gras (`Brown`) |
| Indicateurs d'une carte de l'onglet Chatons (lecture seule) | une seule ligne : cœur actuel/max, amitié actuelle/max, délimiteur vertical fin (`Brown` à 35 %), puis Costaud, Malin, Mignon | couleurs des pictogrammes ci-dessus | icône 28 dp, valeur 24 sp gras (`Ink`) pour les cinq, dimensions de référence de l'onglet Partie (constantes partagées `IndicatorIconSize` et `IndicatorFontSize`) ; « 7/10 » ; 20 dp entre indicateurs ; si la ligne est trop étroite, les points passent au-dessus des Qualités (sans délimiteur, police inchangée) |
| Modifier | crayon (`ic_action_edit`) | `Brown` | icône 28 dp, zone tactile 56 dp |
| Supprimer (Chaton disponible) | poubelle (`ic_action_delete`) | `Bad` | icône 28 dp, zone tactile 56 dp |
| Attribuer (Chaton disponible) | maillon (`ic_action_link`, Lucide `link`) | `Brown` | icône 28 dp, zone tactile 56 dp |
| Désattribuer (Chaton attribué ; désactivé et grisé s'il est en jeu) | maillon brisé (`ic_action_unlink`, Lucide `unlink`) | `Brown` | icône 28 dp, zone tactile 56 dp |
| Inventaire du groupe (onglet Partie, à droite de « + Mettre un Chaton en jeu ») | sac à dos (`ic_action_backpack`) | `Brown` | icône 28 dp, zone tactile 52 dp ; libellé « Inventaire du groupe » |
| Talents (tous les Chatons, tous les statuts) | étoile (`ic_action_talents`, Lucide `star`) ; information : `ic_action_info` (Lucide `info`) | `Brown` ; point `Gold` | icône 28 dp, zone tactile 52 dp (information et corbeille de la fenêtre : 48 dp) ; juste avant le sac sur la ligne des compteurs. Point doré : talents initiaux à renseigner. |
| Sac à dos (tous les Chatons, tous les statuts ; **jamais dans l'en-tête**) | sac à dos (`ic_action_backpack`, Lucide `backpack`) | `Brown` | icône 28 dp, zone tactile 52 dp ; à l'extrémité droite de la ligne des compteurs de cœur et d'amitié : fiche Partie (après les deux compteurs) et fiche Chatons (après les Qualités, ou à droite des points si les Qualités passent dessous). Aucun indicateur d'occupation sur la carte. |
| Retirer du jeu (onglet Partie) | cercle barré (`ic_action_remove_from_play`) | `Brown` | icône 28 dp, zone tactile 56 dp |
| Hors-jeu | 💤 dans l'en-tête | — | 22 sp |

- **Actions** : dans l'en-tête de carte, de gauche à droite : Modifier, puis Attribuer et Supprimer (Chaton disponible) ou Désattribuer (Chaton attribué) ; 8 dp entre les boutons ; icône désactivée = `Brown` à 40 % ; sur un Chaton en jeu de l'onglet Chatons, l'icône de désattribution (maillon brisé) reste affichée mais désactivée, sans message (hauteur de carte identique) ; la poubelle n'apparaît jamais dans la section Attribués et aucun bouton textuel de désattribution n'existe.
- **Sections de l'onglet Chatons** : deux panneaux arrondis (18 dp, liseré 1,5 dp, 10 dp de marge interne) séparés de 20 dp, teintés en pastel dans la palette du thème (`SectionAvailable*` vert sauge pour Disponibles, `SectionAssigned*` bleu doux pour Attribués : fond, liseré, titre). En-tête de section : icône 28 dp (anneau vide `ic_section_available`, deux personnes `ic_stat_group`), titre 24 sp gras et pastille du nombre de Chatons ; lu « Disponibles : 3 ». Les cartes à l'intérieur sont inchangées, en 1 ou 2 colonnes selon l'orientation.
- **Compteurs** : icône et valeur entre les boutons − et + (52 dp minimum), 12 dp entre les deux compteurs.
- **En-tête de carte** (suivi et bibliothèque) : nom du Chaton en gras (`Brown`, 20 sp), joueuse entre parenthèses en `Ink` à 60 % (suivi), badge « EN JEU » (bibliothèque), puis actions à droite ; noms tronqués après 2 lignes, badge, indicateur et actions toujours visibles.
- **Rythme vertical d'une fiche de suivi** : pas de marge haute (la zone tactile de 56 dp apporte 14 dp autour de chaque icône), 0 dp entre l'en-tête et les Qualités, 12 dp avant les compteurs, 14 dp en bas ; marges latérales 12 dp. Écart visible ≈ 14 dp entre les trois lignes.
- **Accessibilité** : chaque valeur est lue en un seul élément (« Points de cœur : 3 sur 5 », « Costaud 3 », « Cœur max 5 »), actions lues « Modifier Moustache » / « Supprimer Moustache », hors-jeu lu « Temporairement hors-jeu ».
- **Libellés textuels conservés** : formulaires de saisie, sélecteur de fiche et écran de tirage (hors périmètre des pictogrammes).
- **Origine et licences** : les `ic_quality_*` sont les icônes Lucide `dumbbell`, `lightbulb` et `smile` (aujourd'hui `face-slightly-smiling`) et `ic_action_link` / `ic_action_unlink` les icônes Lucide `link` / `unlink` (même famille), tracés et trait d'origine (2, extrémités arrondies), licence ISC ; `smile` dérive de Feather (MIT). Mentions dans l'en-tête de chaque fichier et textes dans `THIRD_PARTY_LICENSES.md`. Les autres pictogrammes (`ic_stat_*`, `ic_action_*`) sont des tracés de type Material Icons (Apache 2.0) dont la provenance exacte reste à régulariser (voir `ROADMAP.md`).

## 6. Tests

Tests JVM dans `app/src/test/...` (aucun test d'interface automatisé à ce jour ; `androidTest` ne contient que l'exemple par défaut).

| Domaine | Fichiers principaux |
| --- | --- |
| Règles du tirage | `ResolutionTest`, `ResolutionViewModelTest` |
| Modèle et noms | `CharacterTest`, `DefaultNameTest` |
| Cycle de vie du Chaton (attribution, unicité joueuse/Chaton, mise en jeu, retrait et remise en jeu) | `CharacterManagerTest` |
| Désattribution (données conservées, refus en jeu, joueuse libérée, persistance) | `UnassignTest` |
| Persistance (aller-retour, fichiers invalides préservés, échecs d'écriture, formats v1, v2 et v3) | `JsonCharacterStoreTest` |
| Sac à dos (valeur, invariants, immuabilité ; mutation, résultats, conservation, migration v1 → v2 via le gestionnaire) | `BackpackTest`, `BackpackManagerTest` |
| Talents des Chatons : valeur (invariants, doublons, absence de plafond, immuabilité vis-à-vis des listes reçues et exposées), règles, mutations du gestionnaire (chaque résultat, refus sans sauvegarde, règles avant catalogue, retrait sans catalogue, identifiants orphelins conservés), format v3 et lecture des v1/v2 | `CharacterTalentsTest`, `CharacterManagerTalentsTest`, `JsonCharacterStoreTest` |
| Gestion des talents : création atomique (talents refusés = aucun Chaton, catalogue indisponible, capacité invalide, mêmes règles que la création sans talents), lignes d'affichage et sélectionnables, brouillon (choix, confirmations, retour, résultats), relais du ViewModel (aucun appel avant confirmation, brouillon conservé, retrait sans catalogue, initiaux jamais retirés). **L'interface elle-même n'est couverte que par la recette sur tablette** (pas de tests Compose) | `CharacterCreationWithTalentsTest`, `TalentLinesTest`, `TalentsDraftTest`, `CharactersViewModelTalentsTest` |
| Talents du groupe : mêmes Chatons et même ordre que `vm.inPlay`, ordre initiaux puis acquis, indicateur « à renseigner », identifiants sans définition (référentiel disponible ou non), clés uniques par Chaton et talent, valeurs toujours dérivées de l'état courant. **L'interface (bouton, fenêtre, zones tactiles, rotation) n'est couverte que par la recette sur tablette** | `PartyTalentsTest` |
| Brouillon du sac (objet saisi non ajouté, un seul appel, refus sans perte, brouillon conservé par le ViewModel, grand inventaire) | `BackpackDraftTest` |
| Migration (règles, anciennes versions, conflits, fichiers réels temporaires) | `LegacyMigrationTest`, `MigrationLifecycleTest` (écriture initiale, échec, absence de retour aux anciens fichiers) |
| Cycle de vie des sauvegardes | `SaveLifecycleTest` |
| Dossier de données externe : états, première configuration, remplacement (ordre des permissions), annulation, refus, échec d'enregistrement avec retour arrière confirmé ou impossible (état dégradé, permissions conservées, changement refusé puis repris), resélection du même dossier (déjà configuré, permission rétablie, refusée, dossier absent), fournisseur défaillant | `DataRootManagerTest` |
| Référentiel des talents : analyse stricte (version, structure, types, identifiants, doublons, BOM, encodage, messages sans contenu), états, relecture, changement de dossier, lectures lentes obsolètes jamais retenues (garde vérifiée en la retirant), observateurs du dossier | `TalentCatalogParserTest`, `TalentCatalogManagerTest`, `DataRootManagerTest` |
| Choix d'un enfant par nom (correspondance exacte, ambiguïté, mauvais type) | `RootFileResolutionTest` |
| Stockage du dossier (absence, aller-retour, redémarrage, configurations illisibles non réécrites, retour arrière, incertitude) et règles pures d'URI et de libellé | `PrefsDataRootStoreTest`, `DirectoryUriRulesTest` |

Doublures et fixtures : `FakeSharedPreferences` (fidèle à `commit` d'Android : modification appliquée en mémoire avant l'écriture, pas d'annulation en cas d'échec), doublures locales du gestionnaire de dossier (journal ordonné des appels), `FakeCharacterStore`, `FakeLegacyDataSource`, `SaveControl` (suspendre/faire échouer les écritures), `TestManagers.kt` (assemblage de test, fixtures `availableChaton`/`assignedChaton`/`legacyChar`). **Toutes les données de test sont fictives** : les sauvegardes réelles ne sont jamais utilisées comme fixtures. Les gestionnaires de test se créent après `Dispatchers.setMain`.

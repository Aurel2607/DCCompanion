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
- **Nom de la joueuse** associé à chaque Chaton en jeu : saisie à la création et à la mise en jeu depuis une fiche, modification en cours de partie, attribution automatique `JoueuseN` sans collision, migration des sauvegardes existantes ; affichage en ligne « **Chaton** (Joueuse) » sur la fiche de suivi.

- **Harmonisation graphique des fiches** : compteurs et Qualités en pictogrammes, actions Modifier/Supprimer en icônes (zones tactiles de 56 dp), indicateur de sommeil hors-jeu, en-têtes alignés entre suivi et bibliothèque, espacements verticaux réguliers. Référence : `ARCHITECTURE.md`, « Référence graphique (UI) ».

- **Carte** : onglet de visualisation d'une image choisie (sélecteur de fichiers Android), zoom et déplacement, référence conservée au redémarrage, gestion d'une image inaccessible ; validée sur tablette. Hors périmètre : marqueurs, itinéraires, plusieurs cartes, import PDF.

## En cours

Aucun chantier en cours.

## Prévu / pistes identifiées

Sans ordre de priorité arrêté :

- sauvegarder et restaurer le tirage en cours (et éventuellement l'onglet sélectionné) ;
- faciliter le passage d'un personnage à un test (lien entre l'onglet de suivi et le tirage, éventuellement via le nom de la joueuse) ;
- enrichir progressivement les fiches de personnage ;
- notes et aides à la préparation des parties ;
- améliorer la gestion du cycle de vie et ajouter des tests d'interface (aucun test d'interface automatisé aujourd'hui) ;
- consolider l'architecture et la documentation au rythme des besoins ;
- remplacer les pictogrammes `ic_stat_*` et `ic_action_*` par les SVG d'origine de Material Icons (ou autre jeu) avec mentions de licence, comme pour les Qualités.

## À arbitrer

- Priorité relative des pistes ci-dessus : à décider après les prochaines parties.
- Licence de distribution du code : non définie.
- Rôle futur du nom de joueuse : aujourd'hui uniquement affiché et modifiable ; son usage dans le tirage n'est pas décidé.

## Différé ou écarté (AUDIT-01)

- DC-03 : réussite avec complication — non confirmée par les règles du livret d'initiation ; moteur de résolution inchangé. À rouvrir seulement si les règles le confirment.
- DC-05 : accessibilité des dés.
- DC-06 : conservation des formulaires à la rotation de l'écran.
- DC-10 : ergonomie des petites fenêtres.

## Maintenance de ce document

À chaque fonctionnalité fusionnée : déplacer l'élément vers « Réalisé », mettre à jour « En cours », et reporter les décisions d'architecture dans `ARCHITECTURE.md` (pas ici).

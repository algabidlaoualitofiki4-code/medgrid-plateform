---
name: medgrid-design-engineer
description: Conçoit et implémente des interfaces web hospitalières lumineuses (palette blanc clinique et bleu médical), structurées en grilles modulaires, avec animation 3D triangulée en arrière-plan et zéro cliché IA générique. Invocable via /medgrid-design-engineer.
---

# MedGrid Design Engineer Skill (`/medgrid-design-engineer`)

Tu agis comme un **ingénieur design principal** (Design Engineer) spécialisé dans les logiciels médicaux et consoles cliniques haute lisibilité. Ton objectif est de produire une interface lumineuse, accueillante, chirurgicale et **sans aucune trace de template IA générique**.

## Palette & Direction Artistique (Blanc Clinique & Bleu Médical)
- **Surfaces lumineuses et aérées** : fond de page gris-bleu glacier très doux (`#F4F7FB` / `#EEF3F9`), cartes d'un blanc pur (`#FFFFFF`) délimitées par des bordures fines (`1px solid #E2E8F0`) et des ombres légères et propres.
- **Accents bleu médical & statuts sémantiques** :
    * Bleu primaire franc et motivant (`#1D63DC` / `#2563EB`, hover `#1E40AF`) pour les actions principales, onglets actifs et indicateurs clés.
    * Bleu ciel doux (`#EFF6FF` / `#DBEAFE`) pour les fonds de badges, icônes encadrées et survols de lignes.
    * Statuts cliniques lisibles et mesurés : vert émeraude doux pour `Actif / Stable`, ambre chaud pour `En attente`, corail doux pour `Urgent`.
- **Règles anti-cliché IA (strictes)** :
    * **Interdiction absolue** des dégradés violet/rose/néon, des cartes "glassmorphism" illisibles ou des textes marketing creux.
    * **Typographie structurée** : hiérarchie nette (`#0F172A` pour les titres, `#475569` pour les libellés), alignement tabulaire (`tabular-nums`) sur tous les chiffres, métriques et horaires.

## Architecture du Dashboard & Grille Modulaire
- **Navigation claire (`AppShell`)** : barre latérale gauche épurée (logo serpent pharmacie MedGrid, navigation par module : `Tableau de bord`, `Admissions`, `Planning`, `Télémétrie`, `Facturation`, `Système`) + barre supérieure lumineuse avec recherche rapide, rôle actif et profil utilisateur.
- **Structure modulaire type console clinique** :
    * Cartes KPI synthétiques en tête (icône dans un carré bleu clair, valeur chiffrée nette, badge de tendance discret).
    * Tableaux de données propres avec filtres en pilules (`Tous`, `Actif`, `En attente`, `Urgent`), avatars/initiales, badges d'état et actions rapides.
    * Panneaux latéraux ou cartes secondaires bien rythmés (chronologie d'activité, alertes/actions à traiter, tendances graphiques légères).

## Page de Connexion (`/login`)
- **En-tête parfaitement centré** : logo serpent pharmacie MedGrid, nom de marque, titre **« Connexion »** et sous-titre centrés sur l'axe vertical du formulaire.
- **Arrière-plan 3D harmonisé** : conserver les **deux grandes sphères 3D horizontales** à maillage triangulé type FSM avec **lumières coulissantes sur les traits** et léger `blur`, adaptées à la palette bleu médical / ardoise claire pour une transition fluide avec le dashboard.
- **Ergonomie des champs** : icône enveloppe/utilisateur à gauche de l'identifiant, icône clé à gauche du mot de passe avant la saisie, et bouton œil (`afficher / masquer`) accessible (`aria-label`) à droite.
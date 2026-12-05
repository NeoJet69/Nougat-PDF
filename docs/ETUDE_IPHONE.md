# Étude : Nougat PDF sur iPhone

Rien n'est codé : c'est un plan, à valider par Dylan avant de commencer. Les durées sont des
estimations grossières.

## Ce qui se garde

- `shared/src/commonMain` : environ 39 600 lignes (102 fichiers), **sans aucun import Java**.
  Écrans Compose, état de l'écran (`ViewerState`…), les 24 langues, et la logique : Markdown,
  censure (détection), QR-facture, métré, « Ce que je dois faire », mise en page des traductions,
  calcul des modifications de texte (`TextEditPlanner`). Compose Multiplatform tourne sur iPhone :
  ce code se recompile pour iOS.
- L'interface est déjà pensée pour le doigt (version Android) : peu d'écrans à adapter.

## Ce qui est à réécrire

- **Le moteur PDF** (`desktopMain`, environ 3 200 lignes) : PDFBox est du Java, impossible sur
  iPhone.
  - Affichage, pages, annotations, formulaires, impression : **PDFKit** d'Apple, inclus dans iOS.
  - Modifier le texte au même endroit, effacer vraiment, censurer vraiment, compresser : PDFKit ne
    donne pas accès au contenu des pages. Il faut une bibliothèque de bas niveau, par exemple
    **PDFium** (Google, licence BSD, compatible avec la licence MIT), compilée pour iOS.
    C'est la partie la plus longue et la plus risquée.
- **`jvmShared`** (environ 2 000 lignes, Java) : client des IA (HTTP Java) vers Ktor (commun) ;
  OCR Tesseract vers **Vision** d'Apple (texte reconnu sur l'appareil) ; codes QR (ZXing) vers
  Vision ; ordre du texte arabe (`java.text.Bidi`) à réécrire.
- **Le reste de la plateforme** : fichiers (sélecteur de documents, « Ouvrir avec »), partage,
  scanner (VisionKit), voix (AVSpeechSynthesizer), dictée (Speech), calendrier (EventKit).
- **Construction** : cibles `iosArm64` et `iosSimulatorArm64` dans `shared`, un projet Xcode
  `iosApp`, un job macOS dans la CI.

## Étapes proposées

1. **Socle** (1 à 2 semaines) : cible iOS dans `shared`, une app qui ouvre et affiche un PDF avec
   PDFKit, les écrans communs et les langues. But : prouver que `commonMain` compile pour iOS.
2. **Lecteur complet** (2 à 3 semaines) : annoter, signer, formulaires, organiser les pages,
   recherche, OCR (Vision), scanner, voix, IA.
3. **Édition avancée** (3 à 6 semaines, risqué) : PDFium pour modifier le texte, effacer et
   censurer vraiment, compresser.
4. **App Store** : compte Apple Developer (99 $ par an, le même que pour signer l'app Mac), fiche,
   captures, revue d'Apple.

## À savoir

- Sans compte Apple Developer, l'app ne s'installe sur un vrai iPhone que pour 7 jours (depuis
  Xcode) ; le simulateur du Mac suffit pour les étapes 1 et 2.
- Piste pour limiter le travail : la modification du texte existe déjà deux fois (PDFBox,
  PdfBox-Android). Avant d'en écrire une troisième, on pourrait remonter dans `commonMain` ce qui
  ne dépend pas de la bibliothèque PDF.

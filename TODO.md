# À faire

## Google Play

- [x] Compte développeur Google Play (25 $, vérification d'identité). Compte personnel récent :
      test fermé obligatoire avec 12 testeurs pendant 14 jours.
- [x] Play App Signing : importer la clé `nougat.jks` (outil PEPK donné par la Play Console),
      pour que l'app du Store et l'APK de GitHub aient la même signature et se mettent à jour
      l'une par-dessus l'autre.
- [x] Créer la clé d'envoi `upload.jks`, enregistrer son certificat dans la Play Console, et
      l'ajouter aux secrets GitHub (jamais dans le dépôt) :
      `NOUGAT_UPLOAD_KEYSTORE` (fichier en base64), `NOUGAT_UPLOAD_KEYSTORE_PASSWORD`,
      `NOUGAT_UPLOAD_KEY_ALIAS`, `NOUGAT_UPLOAD_KEY_PASSWORD`. La compilation produit alors
      l'AAB (`Nougat-PDF-….aab`), joint aux releases.
- [x] Bouton « Signaler une réponse » sous les réponses de Claude (règle de Google Play sur
      l'IA générative).
- [ ] Formulaire « Sécurité des données » : rien n'est collecté ; le texte part chez Anthropic
      seulement avec Claude et la clé de l'utilisateur ; OCR, scanner et traduction ML Kit sur
      le téléphone.
- [x] Fiche du Store : icône 512 × 512, image 1024 × 500, captures (dossier `captures/`),
      description, lien vers la page de confidentialité.

## Mac

- [x] L'app ordinateur se lance sur Mac (Apple Silicon) ; Java 21 est imposé pour la lancer et
      pour l'installateur, même si Gradle tourne sur un autre Java.
- [x] Raccourcis avec Cmd, PDF ouvert depuis le Finder (double-clic, « Ouvrir avec »), Cmd + Q
      qui demande d'enregistrer, zoom avec Cmd + molette.
- [x] OCR : Tesseract natif du Mac (Apple Silicon et Intel), choisi selon la machine qui construit.
- [x] Lecture à voix haute avec les voix du Mac (commande `say`).
- [x] Image disque `.dmg` non signée dans la CI (Apple Silicon et Intel).
- [ ] Signature et notarisation Apple (compte Apple Developer, 99 $ par an) : décision de Dylan.
- [ ] Scanner (Transfert d'images) et dictée : désactivés sur Mac pour l'instant.
- [ ] Les deux textes qui disent « Ctrl » (et « Suppr ») : afficher « Cmd » (et « Effacer ») sur Mac.
- [ ] Barre de menus du Mac (Fichier, Édition…), facultatif.
- [ ] Joindre le `.dmg` aux releases (sur le « go » de Dylan).

## Prochaines fonctions (choisies)

- [x] QR-facture suisse : la lire (montant, IBAN, référence, copier pour l'e-banking) et en
      ajouter une à un devis ou une facture.
- [x] Métré sur plan : étalonner l'échelle, mesurer longueurs et surfaces au doigt.
- [x] « Ce que je dois faire » : résumé simple d'une lettre et échéances vers le calendrier
      (Gemini Nano, sur le téléphone).
- [x] Remplir un formulaire papier scanné (champs détectés, profil enregistré sur l'appareil).
- [x] Lecture à voix haute, aussi dans la langue traduite.

## Outils demandés (prochaine série)

- [x] Censurer : par mot ou expression (recherche dans le texte), ou censure intelligente qui
      propose les noms de personnes et d'entreprises, numéros AVS et pièces d'identité, dates de
      naissance, adresses, téléphones, e-mails, numéros de compte, de police d'assurance et de
      dossier médical, et demande s'il y a autre chose à cacher. Tout sélectionner / tout
      désélectionner, Annuler / Confirmer ; barres noires et texte vraiment retiré ; OCR proposé
      d'abord pour les scans.
- [x] Outil « Masquer » (rectangle blanc ou noir du mode Annoter) : il pose seulement un rectangle,
      le texte dessous reste copiable (Ctrl + A, copier-coller). Le faire retirer aussi le texte
      et les pixels sous le rectangle, comme « Effacer » du mode Éditer.
- [x] Bouton « Finaliser pour envoyer » : transformer les pages en images (PDF aplati), pour être
      sûr que plus rien ne peut être repris (texte, calques, annotations, métadonnées). En option,
      garder une copie cherchable en refaisant l'OCR sur les images.
- [x] Compresser un PDF (images réduites et recompressées, plusieurs niveaux).
- [x] Rogner une page, et redresser un scan un peu penché.
- [x] Numéros de page et date (position, format, première page ou non).
- [x] PDF vers Markdown (titres, listes, tableaux, avec l'OCR pour les scans) et Markdown vers PDF.

## Retours de Dylan après la 1.0.79 (à faire plus tard)

- [x] Échange par Wi-Fi, cause trouvée : le Pixel 9 Pro de Dylan bloque le réseau local (sécurités
      du téléphone) ; avec un OnePlus, la page marche. Aide ajoutée dans la fenêtre.
- [x] Échange par Wi-Fi (suite) : port fixe 54193 (repli au hasard s'il est pris), bouton
      « Autoriser dans le pare-feu » dans la fenêtre (Windows demande l'accord administrateur,
      règle pour les réseaux privés et de domaine), aide Public/Privé. Reste à tester chez Dylan.
      La règle à l'installation (MSI) demanderait un WiX personnalisé : laissé de côté, le bouton suffit.
- [ ] Échange par câble USB, pour les téléphones qui bloquent le Wi-Fi local. Pistes : le téléphone
      branché apparaît comme un appareil MTP ; Nougat sur Windows le détecte (API Windows Portable
      Devices) et liste ses PDF et photos à importer, ou y copie le document ouvert. À éviter : le
      « débogage USB » (adb), trop technique pour les utilisateurs.
- [x] Android : carte « Recevoir du PC » (lecteur de QR de Google Play services, sans permission
      caméra) qui ouvre dans l'app le document ouvert sur le PC, et « Envoyer au PC » (menu ⋮). Seuls
      les liens Nougat vers une adresse du réseau local sont acceptés. À tester sur le OnePlus.
- [x] Censurer sur les scans : les barres débordent maintenant d'un tiers de la hauteur des lettres
      (le texte reconnu ne tombe pas pile sur l'image), et on peut les corriger à la main. À vérifier
      sur un vrai scan.
- [x] Sélectionner du texte en mode Lire : glisser à la souris, ou appui long puis glisser au doigt ;
      les lignes choisies sont surlignées et copiées au lâcher (ligne par ligne, pas lettre par lettre).
- [x] Déplacer (et redimensionner) les rectangles Masquer et les annotations après les avoir posés :
      appui long ou clic droit pour la choisir, glisser pour déplacer, coin bas droit pour la taille.
- [x] Même chose pour les barres de censure pendant la vérification (avant « Confirmer ») : glisser
      pour déplacer, coin bas droit pour la taille, glisser sur une partie vide pour ajouter une barre.
- [x] Barre du bas plus claire : bouton « Outils » (en haut, à côté de ⋮) qui ouvre une feuille
      rangée par familles (Pages, Texte et IA, Convertir et comparer, Remplir et mesurer,
      Confidentialité) ; le menu ⋮ ne garde que le fichier (ouvrir, enregistrer, partager,
      imprimer, échanger, mot de passe) et les réglages. Dans Éditer, les outils de pages sont visibles.
- [x] Rogner à la main (cadre à tirer à la souris ou au doigt), en plus du rognage automatique.
- [x] Redresser à la main : curseur d'angle (±15°, par demi-degré) avec aperçu et grille, pour
      cette page ou toutes.

## Demandé le 14 novembre

- [x] Bouton « Scanner » sur Windows, avec le scanner ou l'imprimante branchés (WIA).
- [x] Déplacer les lignes choisies (x, y) et changer leur taille, après l'OCR ou sur un texte normal,
      sur PC et Android (glisser, flèches, A− / A+, « Placer ici »).
- [ ] À essayer sur un vrai scanner Windows et sur Android (déplacement au doigt).

## Demandé le 19 novembre

- [x] Scanner multipage (Windows) : scanner tout le chargeur de l'imprimante (bac ADF) en une fois,
      pour une facture fournisseur de plusieurs pages (QR-facture souvent sur la dernière), sans
      relancer page par page. Fait : WIA avec le chargeur (« Document Handling Select » = FEEDER),
      boucle tant qu'il reste des feuilles, 300 dpi en gris ; repli page par page sur la vitre si
      pas de chargeur ou bac vide. À essayer sur la vraie imprimante de Dylan.
- [x] Assistant vocal de prise de notes : « Notes vocales » (accueil et menu ⋮). Transcription en
      direct (Android : reconnaissance vocale du téléphone, hors ligne si la langue est téléchargée ;
      Windows : System.Speech, sans Internet), qui parle (personnes à toucher quand ça change, à
      renommer, phrase à réattribuer d'un toucher), résumé + décisions + tâches facultatif (Gemini
      Nano ou Claude), puis PDF. Le son n'est jamais enregistré, seulement le texte.
- [ ] Notes vocales (suite) : séparation automatique des voix (diarisation sur l'appareil, modèle à
      choisir) ; Whisper hors ligne pour une meilleure transcription. À essayer sur téléphone et PC.
- [ ] Page de confidentialité (site) et formulaire « Sécurité des données » de Google Play : ajouter
      le micro (RECORD_AUDIO), seulement pendant un enregistrement lancé par l'utilisateur, son non
      gardé ; la reconnaissance vocale de Google peut passer par Internet si la langue n'est pas
      téléchargée.
- [x] Protéger le document par mot de passe : cadenas dans la barre du mode Éditer, mot de passe
      d'ouverture facultatif et droits (imprimer, copier, modifier ; mot de passe propriétaire
      aléatoire). Un document déjà limité garde ses droits quand on le modifie. Filigrane : texte,
      image (JPEG, PNG) ou page d'un PDF, 9 positions dont diagonale et mosaïque, opacité, taille,
      pages (« 1-3, 5 »), aperçu.
- [x] Mode Annoter : clic droit de la souris (et appui long au doigt) avec un menu Copier, Couper,
      Coller ici, Dupliquer, Effacer sur une annotation (coller aussi sur une autre page).
- [x] OCR d'une zone choisie : tirer un cadre sur la page ; le vrai texte s'il y en a, sinon OCR
      de l'image coupée ; corriger, copier ou poser en note sur la page.

## Installation Windows

- [ ] Norton bloque l'installateur non signé (erreur « Error writing to file », puis code 2932) :
      signaler le faux positif à Norton à chaque version, et à terme signer l'installateur
      (certificat de signature de code, à brancher dans la CI).
- [x] Lien direct vers chaque fichier dans les notes de version (la CI remplace __VERSION__ dans
      .github/release-notes.md au moment de la release).

- [x] Rognage à la main : « Rogner » propose les marges blanches automatiques ou un cadre tiré à la
      souris (ou au doigt), pour cette page ou toutes les pages.

- [x] Comparer deux versions d'un document (menu ⋮) : le texte est aligné ligne par ligne, puis
      mot par mot ; un rapport PDF liste les passages modifiés, ajoutés et retirés, mots changés en
      gras. Idée suivante : surligner les différences directement sur les pages.

- [x] Plusieurs IA avec sa propre clé : Claude (SDK Anthropic), ChatGPT, Gemini, Mistral et Grok (API
      « compatible OpenAI », même moteur). Une clé et un modèle gardés par IA ; liste des modèles du
      compte ; nom du modèle modifiable. À tester avec de vraies clés (outils, images de page ;
      Mistral : pas d'image dans la conversation).
- [ ] Page de confidentialité du site : le texte part chez l'IA choisie (Anthropic, OpenAI, Google,
      Mistral ou xAI), plus seulement Anthropic ; et le micro pour les notes vocales.

## Idées reprises de PDF Craft (oomol-lab/pdf-craft, MIT)

- [x] Export Markdown plus propre : en-têtes et pieds de page répétés retirés (titre courant,
      « Page 3 sur 12 », chiffres romains), paragraphe coupé par un changement de page recollé
      (et mot coupé « exem- ple » ressoudé).
- [x] Export en livre numérique EPUB 3 (un chapitre par grand titre, table des matières).
- [x] Formules mathématiques : police mathématique ou symboles -> LaTeX dans le Markdown ($...$ et
      $$...$$, exposants et indices, numéro d'équation), MathML dans l'EPUB. Pas encore : fractions
      sur deux étages et matrices.
- [x] Images et figures gardées à leur place (Markdown en ZIP avec un dossier images/, images dans
      l'EPUB), avec leur légende ; fonds sous le texte et logos répétés laissés de côté.
- [x] Notes de bas de page reliées à leur appel ([^1] dans le Markdown, notes en bulle dans l'EPUB) ;
      exposants et indices gardés (m², CO₂).
- [x] Titres et table des matières repris des signets du PDF ; couverture (première page), titre et
      auteur dans l'EPUB.
- [x] Ordre de lecture des colonnes et des encadrés (découpe de la page le long des grands blancs,
      règle de mise en page et non modèle d'IA).
- [x] Markdown par l'IA (Outils > Convertir) : chaque page part en image à l'IA choisie (clé de l'utilisateur),
      qui la recopie en Markdown, formules en LaTeX comprises ; pour les scans et les pages de formules.
      40 pages au plus. À essayer sur un vrai scan avec la clé de Dylan.
- [ ] Encore chez PDF Craft : OCR des livres scannés par DeepSeek OCR (carte graphique) plutôt que Tesseract.

## Autres idées

- [x] Comparer deux versions d'un document.
- [x] Envoyer un PDF du téléphone au PC par le Wi-Fi local (QR code, sans cloud).
- [x] Notes de frais (menu ⋮) : une page = un ticket ; OCR si besoin, puis commerce, date, total et
      TVA lus sur chaque ticket ; tableau CSV (pour Excel) et PDF récapitulatif suivi des tickets.
      Idée suivante : affiner avec l'IA choisie quand une valeur manque.
- [ ] Traduire sur Windows sans Internet.
- [ ] IA sur l'appareil à télécharger (pas prioritaire) : l'utilisateur choisit un modèle GGUF
      d'environ 3 Go (licence à vérifier), le télécharge et peut le désinstaller ; moteur llama.cpp
      (MIT) sur Windows puis Android. Sert à traduire hors ligne, « Ce que je dois faire », censure,
      assistant sans clé Claude.

## Release

- [ ] Fusionner le traducteur dans main et publier une release (plus tard).

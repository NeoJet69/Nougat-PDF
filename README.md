# Nougat PDF 🐱

**English** · [Français](README.fr.md)

A **free**, **ad-free** PDF reader and editor for **Windows** and **Android**.

## Edit a PDF

The **dock** at the bottom of the screen picks the mode: **Read**, **Edit**, **Annotate**, **Sign**,
**Pages** and **Claude**.

- **Edit**: change the text that is already in the PDF. Editable lines are framed; tapping a line
  opens a field placed over it on the computer (Enter to confirm, Esc to cancel), or a window on
  the phone (the keyboard's OK button also confirms). The text is rewritten in the same place,
  size and color, in **the original font** when it contains the typed letters. Otherwise: the same
  font if it is installed on the computer (Windows), or the closest standard font (Helvetica,
  Times, Courier, bold / italic like the original). The rest of the page does not move.
- **Forms**: in Read mode, the fillable fields of a PDF form are tinted. Tap a field to write in
  it (Tab or "Next" goes to the next field), tick a box, choose a radio button or a value in a
  list. Values are saved in the form itself: it stays editable in other readers.
- **Annotate**: **pen** and **highlighter** (several colors), **text** (tap the page to write, tap
  an added text to edit it), **hide** (white rectangle to cover an area), **eraser** (tap an
  annotation to remove it)
- **Sign**: draw your signature once, then tap the page to place it
- **Undo** (Ctrl+Z): undoes the last annotation or the last operation
- Zoom: pinch with two fingers (phone), Ctrl + wheel or Ctrl +/- (computer)

## Recognize the text of a scan (OCR), on Windows and Android

A scanned or photographed PDF is only an image: you cannot search a word in it, copy it or edit
it. Nougat detects this when you open it and offers **Recognize text** (also in the ⋮ menu).
Everything happens **on the device** (Tesseract 5 engine, most accurate models, 16 languages:
choose the languages of the document, several at once if needed).

- **Invisible**: the recognized text is placed word by word exactly on the image, as invisible
  text (like Acrobat). The page looks the same, but you can **search**, **select**, **copy** and
  ask **Claude** to read or summarize the scan.
- **Straightened pages**: a sideways or upside-down page is turned upright automatically; slightly
  tilted pages are followed line by line.
- **Photos**: lighting is corrected before reading (shadow of a hand, dark corner, yellowed paper).
- **Fast**: several pages are recognized in parallel, with a progress bar and a **Stop** button
  (pages already done are kept).
- **No duplicates**: pages that already contain text are left as they are; "Redo" replaces the
  previous recognition (other language...) instead of adding one.
- **Edit a scan**: after recognition, **Edit** mode works on the scanned lines. Nougat erases the
  line from the image by rebuilding the paper (its tint, its grain), then writes the new text in
  **the most similar font** (compared letter by letter with the image: Arial, Times, Calibri,
  Georgia, Courier... bold or italic), at the same size, the same ink color and the same slant.

**On Android**: French and English come with the app; other languages (marked ↓) are downloaded
once (2 to 6 MB), then everything works without Internet. On phones that support **Gemini Nano**,
Google's AI built into the phone (Pixel 9 and later, Galaxy S26...), the **Review by Gemini Nano**
option has the lines where Tesseract is unsure read again: Gemini Nano sees the image of the line
and corrects the reading (stains, creases, blurry photo), and can even read **handwriting**.
Tesseract keeps the exact position of each word; a correction is kept only if it is plausible.
Everything stays on the phone.

## Translate a document

**Translate** button (bottom bar, and ⋮ menu): Nougat translates the document **keeping its
layout**, like DeepL or Google Translate for documents. The original file is never modified.

- **Read translated**: the translation is displayed over each page, in place of the text, in the
  same frame, the same ink color and a similar style (a little smaller if it is longer). The
  **Original / Translation** switch lets you compare, and tapping a paragraph shows its original.
  The page on screen is translated first.
- **By paragraph**: lines are first grouped into paragraphs (a word cut at the end of a line is
  joined back), to translate whole sentences. Addresses and "Date:" lines stay line by line;
  amounts, dates and numbers do not move.
- **Save the translation**: a translated copy (`Invoice_DE.pdf`), where the original text is
  removed and the translation written in its place; it stays searchable and copyable. Scans can
  be translated too, after text recognition.
- **31 languages**, including Arabic (right to left, joined letters), Chinese, Japanese and Korean.

**On Android**: translation happens **on the phone** (Google ML Kit), for free and without sending
the text anywhere; each language is downloaded once (about 30 MB). On compatible phones,
**Gemini Nano** reviews the translation to make it more natural (a review that changes a number
is rejected). You can also choose **Claude** for the best quality. **On Windows**: translation goes
through **Claude**, with your Anthropic API key (the text is then sent to Anthropic).

## Really hide information

In many PDF readers, a black rectangle only covers: Ctrl + A then copy-paste brings the text back.
In Nougat, what is hidden is really removed from the file.

- **Erase** (Edit mode): Ctrl + click to pick several lines, Shift + click for a whole area (a
  column of prices), long press on the phone, then Delete or "Erase".
- **Hide** (Annotate mode): the rectangle also removes the text and the pixels it covers.
- **Redact** (⋮ menu): by chosen words, or smart redaction that finds names of people and
  companies, Swiss AVS numbers and ID documents, birth dates, addresses, phone numbers, e-mails,
  account numbers and IBANs, insurance policy and medical file numbers (AI, Claude or Gemini Nano,
  can help with names). You check the findings on the pages (All, None, tap to keep or remove),
  then black bars replace them.
- **Finalize to send** (⋮ menu): a copy where every page is an image, with no text, layer,
  annotation, form or hidden metadata; optionally, text recognition makes it searchable again.

**Page tools**: **Compress** the document (three levels, size before and after), **Page numbers
and date** (format, position, first number, skipping the first page), and in the Pages screen,
**Crop** white margins and **Straighten** a slightly tilted scan.

**Pages**: rotate, move, delete, extract into a new file, add a blank page, another PDF or images
at the end.

**Create a PDF** (home): **Photos → PDF** (one page per photo or image, straightened and centered
on an A4 page), **Blank document** (an A4 page to fill with Text, Signature...) or
**Markdown → PDF** (a `.md` file laid out: headings, lists, quotes, code, tables).

**QR-bill** (⋮ menu): Nougat looks for the QR code of a Swiss invoice and shows the amount, the
account, the payee and the reference, with a **Copy** button for each (to paste into e-banking);
a warning is shown if the IBAN or the reference fails the check. **Create a QR-bill** adds the
payment section (receipt and QR code, 210 × 105 mm, in French, German, Italian or English) on a
new page or at the bottom of the last page of a quote or an invoice. Your details stay on the
device for next time, and the total amount found in the document is suggested.

**Move lines** (Edit mode): after choosing lines (Ctrl + click, Shift + click, long press), drag
them with the mouse or a finger, or adjust them with the arrows; A- and A+ change their size; you
can drag in every direction, diagonals included. Text never overlaps: if the new place touches
other text, the preview turns red and Nougat refuses. **Place here** writes them in their new
place: the old place is erased (scan pixels repainted), the ink is pasted back and the text stays
searchable. On Windows, the keyboard arrows (Shift to go further), + and - and Enter do the same.
Handy after recognizing the text of a scan.

**Scan on Windows** (home or ⋮ menu): with the scanner or multifunction printer plugged into the
computer, through the Windows scanning service (WIA). One page at a time; Nougat asks whether to
scan another page, then all the pages form one PDF.

**From the phone** (home, or ⋮ menu "Exchange with the phone", on Windows): Nougat shows a QR
code. Scan it with the phone's camera, a page opens in the browser, choose PDFs or photos and they
arrive on the computer (Downloads folder). The phone can also download the document open on the
computer. Everything goes through the home Wi-Fi, nothing through the Internet, and it works with
any phone (Android or iPhone, without installing an app). The page exists only while the window is
open, at a secret address. The first time, Windows asks to allow the network: choose "private
networks".

**Fill in a paper form** (⋮ menu): on a scanned form (text recognized) or a PDF without fields,
Nougat finds the fields of the page (a label followed by "____", "......" or a colon) and fills
them with your profile: last name, first name, address, postal code and town, birth date, phone,
e-mail, AVS number, IBAN, "Place and date". You correct, then the text is written on the page. The
profile stays on the device for the next form.

**Read aloud** (⋮ menu): the device's voice reads the document paragraph by paragraph from the
page on screen, highlighting what it reads (pause, previous or next paragraph, three speeds). When
the translation is displayed, the translation is read, in its language. On Android, the phone's
speech synthesis; on Windows, the installed voices (Settings, Time and language, Speech).

**What I have to do** (⋮ menu): a summary of a letter in two or three simple sentences and the list
of what must be done (pay, reply, send a paper, go to an appointment), with the dates. Each date is
added to the calendar with one tap (reminder the day before). On Android, Gemini Nano does it on
the phone; on Windows, with a Claude key. Without AI, Nougat lists the dates and deadlines found in
the text.

**Measure on a plan** (⋮ menu): choose the scale of the plan (1:50, 1:100..., or the one written on
the plan, picked up automatically), or calibrate it by drawing a known dimension (for a scan or a
reduced printed plan). Then tap the plan point by point: **Length** (polyline) or **Area** (tap the
first point to close, with the perimeter). The totals are shown, **Copy** gives the list of
measurements, **Add to plan** draws them on the document.

**Export to Markdown** (⋮ menu): the text of the document becomes a `.md` file, with headings
recognized by text size, lists and tables. For a scan, run text recognition first.

**⋮** menu: save, save as, print, share (Android), protect with a password or remove the password,
light / dark / automatic theme.

Everything is written into the PDF when you save: it then opens in any reader.

**Saving**: the first time, Nougat asks **Replace the original** or **Save a copy...** (suggested
as `Name_miaou.pdf`, wherever you like). After that, saves go to the chosen file without asking
again.

## 24 languages

🌐 button on the home screen, or ⋮ menu → Language. By default, the language of the device.

- **16 languages**: français, English, Deutsch, italiano, español, português, Nederlands, polski,
  Türkçe, русский, українська, العربية (right to left), 中文, svenska, ελληνικά, română
- **8 dialects**: Schwiizerdütsch, rumantsch, Québec French, Elsässisch (Alsatian), Occitan,
  brezhoneg (Breton), corsu (Corsican) and **Miaou 🐱**, Nougat's own language

The dialects were written with care but not reviewed by native speakers: corrections are welcome
(files in `shared/src/commonMain/kotlin/app/nougat/pdf/i18n/`).

## Claude assistant (artificial intelligence)

✨ **Claude** button in the dock: Claude reads the open document and acts on it. Examples:
"summarize this document", "fix the mistakes on page 2", "translate this page into English",
"replace Dupont with Martin everywhere", "highlight the amounts", "delete page 3", "fill in this
form with my details". It edits text with the same engine as the Edit tool (same font, same place),
reads scanned documents by looking at the image of the page, and everything can be undone with the
Undo button.

**Everyone uses their own Anthropic API key**: the author of the app pays nothing and sees
nothing.
1. Create an account at [console.anthropic.com](https://console.anthropic.com)
2. Add a payment method (Billing): usage is billed as you go (this is separate from a Claude.ai
   subscription, which cannot be used by another app)
3. API Keys → Create Key, then paste the key in the assistant settings (⚙)

The key stays on the device. Models offered: Claude Opus 5.5 (default), Sonnet 5.5, Haiku 5.5.
The assistant is the only part of Nougat that uses the Internet.

## Read

- Open a PDF: "Open" button, drag and drop (Windows), "Open with" (Windows and Android)
- Scroll through pages, zoom (buttons, Ctrl + wheel, pinch with fingers)
- Search text, ignoring case and accents, with highlighting
- Go straight to a page (tap the "Page x / n" indicator)
- Password-protected PDFs
- Light / dark theme following the system

### Keyboard shortcuts (Windows)

| Key | Action |
|---|---|
| Ctrl + O | Open a PDF |
| Ctrl + S / Ctrl + Shift + S | Save / Save as |
| Ctrl + E | Edit mode |
| Ctrl + Z | Undo |
| Ctrl + P | Print |
| Ctrl + F | Search (Enter = next, Shift + Enter = previous, Esc = close) |
| F3 | Next result |
| Ctrl + + / Ctrl + - / Ctrl + 0 | Zoom in / zoom out / 100% |
| Page Down / Page Up | Change page |
| Ctrl + Home / Ctrl + End | First / last page |
| Ctrl + W | Close the document |

## Next ideas

- Translate on Windows without Internet
- Move / resize an annotation after placing it

## Install

Every push to GitHub builds the app automatically (**Actions** tab → latest run → **Artifacts**):

- `nougat-pdf-windows`: the `.msi` (or `.exe`) installer for Windows
- `nougat-pdf-android`: the `.apk` file to install on the phone
  (allow "Install unknown apps" when Android asks)

## Android signing key (once)

Without a fixed key, every APK is signed with a different test key: you have to uninstall the old
version before installing the new one. With the key, updates install over the old version. On the
Mac, in the Terminal:

1. Create the key (replace `PASSWORD` with a real password, without spaces):
   ```bash
   keytool -genkeypair -keystore nougat.jks -alias nougat -keyalg RSA -keysize 4096 -validity 36500 -storepass PASSWORD -keypass PASSWORD -dname "CN=Nougat PDF"
   ```
   (if `keytool` is not found: `"/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool"` instead of `keytool`)
2. Copy the encoded key to the clipboard:
   ```bash
   base64 -i nougat.jks | pbcopy
   ```
3. On GitHub: repository **Nougat-PDF** → **Settings** → **Secrets and variables** → **Actions** →
   **New repository secret**, four times:

   | Name | Value |
   |---|---|
   | `NOUGAT_KEYSTORE` | paste (Cmd+V) the content copied in step 2 |
   | `NOUGAT_KEYSTORE_PASSWORD` | the password |
   | `NOUGAT_KEY_ALIAS` | `nougat` |
   | `NOUGAT_KEY_PASSWORD` | the same password |

4. Keep `nougat.jks` and the password in a safe place (password manager, USB key): without them,
   you cannot publish an update that installs over the old version.

The next build signs the APK with this key. Uninstall the old version (signed with the test key)
one last time, then updates will install normally.

## For developers

Project context is in [`PROJECT_CONTEXT.md`](PROJECT_CONTEXT.md), instructions for coding agents
(Codex, Claude Code) in [`AGENTS.md`](AGENTS.md), the to-do list in [`TODO.md`](TODO.md). These
files are written in French.

Kotlin + Compose Multiplatform. The PDF engine is [Apache PDFBox](https://pdfbox.apache.org/) on
the computer, Android's `PdfRenderer` + [PdfBox-Android](https://github.com/TomRoush/PdfBox-Android)
on the phone. OCR uses [Tesseract](https://github.com/tesseract-ocr/tesseract) 5 (through
[JavaCPP Presets](https://github.com/bytedeco/javacpp-presets) on the computer,
[Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) on Android) with the
`tessdata_best` models, downloaded at build time (`downloadTessdata` task). The OCR logic is shared
by both (`shared/src/jvmShared/.../engine/OcrCore.kt`). Review on Android goes through the
[ML Kit Prompt API](https://developer.android.com/ai/gemini-nano) (Gemini Nano). Translation groups
lines into paragraphs and computes the layout in the common code
(`shared/src/commonMain/.../engine/Translation.kt`); it translates with ML Kit Translation on
Android, or with Claude; the translated copy is written by PDFBox on Windows and drawn by Android
itself on the phone (all writes).

```
shared/       the common core: interface, search, PDF engines
  commonMain    code shared by Windows + Android
  desktopMain   PDFBox engine (Windows)
  androidMain   PdfRenderer + PdfBox-Android engine
desktopApp/   the Windows app (window, shortcuts, installer)
androidApp/   the Android app
```

Useful commands:

```bash
./gradlew :desktopApp:run                 # run the desktop version
./gradlew :shared:desktopTest             # tests (first downloads the OCR models, ~55 MB)
./gradlew :androidApp:assembleRelease     # Android APK
./gradlew :desktopApp:packageMsi          # Windows installer (run on Windows)
```

Without the Android SDK, add `-Pnougat.desktopOnly=true` to build only the desktop version.

## Support Nougat PDF

Nougat PDF is free, ad-free, and it will stay that way: I want it to be free for everyone.

One thing stays expensive for a small project: signing the Windows program. Without it, Windows and
some antivirus programs (Norton for example) show a warning during installation. The free signing
programs (like the one from the SignPath Foundation, which turned down my application) are open
only to projects that are already well known.

If Nougat PDF is useful to you, you can help it become known:

- put a **star** ⭐ on this GitHub page;
- **download** the app and **tell people about it**;
- report bugs and suggest ideas in the "Issues".

Thank you: every star helps Nougat PDF stay free.

## License

Nougat PDF is free software under the **MIT license** (see the [LICENSE](LICENSE) file): anyone can
use, copy, modify and redistribute it, including in another project, as long as the copyright
notice and the license text are kept.

The third-party libraries shipped with the app (PDFBox, Tesseract, Compose...) keep **their own
licenses** (Apache 2.0, BSD, MIT...). The full list, with their mandatory notices (NOTICE files),
is in the app: ⋮ menu → **About** → **Licenses**.

## Authors

- **NeoJet**: idea, direction and testing
- **Nougat** 🐱: mascot and head tester
- **Caramel** ✨: code and design (Claude, an AI by Anthropic)

Partner: [ArtisanGo](https://artisango.ch).
[Terms of use](https://artisango.ch/nougatpdf/terms-conditions) ·
[Privacy](https://artisango.ch/nougatpdf/privacy-policy) ·
[Legal notice](https://artisango.ch/nougatpdf/impressum)

package app.nougat.pdf.viewer

/** Ce que chaque plateforme fait avec les fichiers : boites de dialogue, copies, impression... */
interface PlatformFiles {
    /** Dossier des copies de travail (effacees a la fermeture du document). */
    val tempDir: String

    fun copy(src: String, dst: String)
    fun delete(path: String)

    /**
     * Remplace le fichier d'origine [sourceRef] par [path].
     * @return false si ce n'est pas possible (fichier en lecture seule...) : on proposera « Enregistrer sous ».
     */
    suspend fun overwrite(path: String, sourceRef: String): Boolean

    /** Demande ou enregistrer une copie de [path]. Null si l'utilisateur annule. */
    suspend fun saveAs(path: String, suggestedName: String): SavedFile?

    /** Choisit un autre PDF (pour l'ajouter a la fin). Null si annule. */
    suspend fun pickPdf(): SavedFile?

    /**
     * Choisit des photos ou des images (plusieurs a la fois), liste vide si l'utilisateur annule.
     * Les chemins sont lisibles par le moteur PDF (copies privees sur Android). Ce sont parfois les
     * fichiers de l'utilisateur lui-meme : ne jamais les effacer.
     */
    suspend fun pickImages(): List<String> = emptyList()

    /** Le telephone sait scanner un document avec l'appareil photo (pages detectees et redressees). */
    val canScan: Boolean get() = false

    /**
     * Scanne un document avec l'appareil photo ; renvoie le PDF obtenu (copie privee), ou null si
     * l'utilisateur a annule. Leve une exception si le scanner n'est pas disponible.
     */
    suspend fun scanDocument(): String? = null

    /** Imprimer, si la plateforme sait le faire. */
    val canPrint: Boolean
    suspend fun print(path: String, password: String?, name: String)

    /** Partager (Android), si la plateforme sait le faire. */
    val canShare: Boolean
    suspend fun share(path: String, name: String)

    /** Enregistre un texte (Markdown) a l'endroit choisi par l'utilisateur ; null si annule. */
    suspend fun saveText(text: String, suggestedName: String): SavedFile? = null

    /** Fait choisir un fichier texte (Markdown) et renvoie son nom et son contenu ; null si annule. */
    suspend fun pickText(): Pair<String, String>? = null

    /** Demande la permission du micro (Android) ; vrai si elle est accordee. */
    suspend fun requestMicrophone(): Boolean = true

    /** Lire un code QR avec la camera (Android) ; null si annule ou indisponible. */
    val canScanQr: Boolean get() = false
    suspend fun scanQrCode(): String? = null

    /** Telecharge le document ouvert sur le PC (adresse [base] du code QR) ; null si rien. */
    suspend fun downloadFromPc(base: String): SavedFile? = null

    /** Envoie le fichier [path] au PC (adresse [base] du code QR). */
    suspend fun uploadToPc(base: String, path: String, name: String): Boolean = false

    /** Enregistre des octets ([mime] : type du fichier, ex. « application/epub+zip ») ou l'utilisateur choisit. */
    suspend fun saveBytes(bytes: ByteArray, suggestedName: String, mime: String): SavedFile? = null

    /** Echanger des fichiers avec le telephone par le Wi-Fi local (ordinateur), ou null. */
    val localTransfer: LocalTransfer? get() = null

    /** Copie [text] dans le presse-papiers. */
    fun copyText(text: String) {}

    /** La date du jour, AAAA-MM-JJ ; vide si inconnue. */
    fun todayIso(): String = ""

    /**
     * Ouvre le calendrier de l'appareil sur un evenement d'une journee le [dateIso] (AAAA-MM-JJ),
     * avec un rappel la veille. Faux si ce n'est pas possible.
     */
    fun addToCalendar(title: String, notes: String, dateIso: String): Boolean = false

    /** Taille du fichier local [path] en octets, ou -1 si inconnue. */
    fun fileSize(path: String): Long = -1

    /** La date du jour, ecrite comme dans le pays de l'utilisateur (pour la mettre sur les pages). */
    fun today(): String = ""

    /** Petits reglages conserves sur l'appareil (cle API de l'assistant...). */
    fun loadSetting(key: String): String?
    fun saveSetting(key: String, value: String)
}

/** Un fichier choisi par l'utilisateur : [ref] pour y reecrire, [path] lisible tout de suite. */
data class SavedFile(val ref: String, val name: String, val path: String = ref)

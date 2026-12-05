package app.nougat.pdf.viewer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/*
 * Echanger avec le telephone par le Wi-Fi local, sans cloud : l'ordinateur ouvre une petite page web
 * sur le reseau de la maison ; le telephone la trouve en scannant un code QR avec l'appareil photo,
 * puis envoie des PDF ou des photos (ou telecharge le document ouvert). Rien ne passe par Internet.
 */

/** Les textes de la page web montree au telephone ({0} : nom du fichier). */
data class TransferPageTexts(
    val language: String,
    val title: String,
    val intro: String,
    val choose: String,
    val sending: String,
    val sent: String,
    val failed: String,
    val getDocument: String,
)

/** L'adresse de la page et son code QR (vrai = module noir). */
class TransferAddress(val url: String, val qr: List<BooleanArray>, val folder: String)

/** Le petit serveur du Wi-Fi local (ordinateur seulement). */
interface LocalTransfer {
    /**
     * Demarre la page ; null s'il n'y a pas de reseau local. [document] : le document que le
     * telephone peut telecharger (chemin, nom), ou null. [onFile] : un fichier recu (chemin, nom),
     * appele hors du fil de l'ecran.
     */
    fun start(texts: TransferPageTexts, document: () -> Pair<String, String>?, onFile: (String, String) -> Unit): TransferAddress?

    fun stop()

    /**
     * Ajoute la regle du pare-feu (Windows : demande l'accord de l'administrateur) qui laisse le
     * telephone joindre la page. Vrai si la regle est en place. Null si la plateforme n'en a pas.
     */
    suspend fun allowInFirewall(): Boolean? = null

    /** Vrai si [allowInFirewall] sait faire quelque chose ici (Windows). */
    val canAllowInFirewall: Boolean get() = false
}

/** Un fichier recu du telephone. */
class ReceivedFile(val path: String, val name: String) {
    val isPdf: Boolean get() = name.lowercase().endsWith(".pdf")
}

/** La fenetre « Echanger avec le telephone ». */
class TransferState {
    var dialogOpen by mutableStateOf(false)
    var address by mutableStateOf<TransferAddress?>(null)

    /** Pas de reseau local : rien a montrer. */
    var noNetwork by mutableStateOf(false)
    val received = mutableStateListOf<ReceivedFile>()

    /** Regle du pare-feu : null = pas encore demandee, vrai = ajoutee, faux = refusee ou echec. */
    var firewallDone by mutableStateOf<Boolean?>(null)
    var firewallBusy by mutableStateOf(false)

    fun reset() {
        dialogOpen = false
        address = null
        noNetwork = false
        received.clear()
        firewallBusy = false
    }
}

/** Le lien du code QR affiche par Nougat sur le PC (« http://192.168.1.20:54193/jeton/ »). */
object PcLink {
    private val LINK = Regex("""^http://(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3}):(\d{2,5})/([A-Za-z0-9_-]{8,})/?$""")

    /**
     * L'adresse de base (avec « / » a la fin), ou null si ce n'est pas un lien de Nougat vers un
     * ordinateur du reseau local (192.168.x.x, 10.x.x.x, 172.16-31.x.x) : rien d'autre n'est appele.
     */
    fun parse(raw: String?): String? {
        val m = LINK.matchEntire(raw?.trim() ?: return null) ?: return null
        val ip = (1..4).map { m.groupValues[it].toInt() }
        if (ip.any { it > 255 }) return null
        val private = ip[0] == 10 || (ip[0] == 192 && ip[1] == 168) || (ip[0] == 172 && ip[1] in 16..31)
        if (!private) return null
        val port = m.groupValues[5].toInt()
        if (port !in 1024..65535) return null
        return "http://${ip.joinToString(".")}:$port/${m.groupValues[6]}/"
    }
}

package app.nougat.pdf.desktop

import kotlinx.coroutines.channels.Channel
import java.awt.Desktop
import java.io.File

/** Vrai sur un Mac : touche Cmd au lieu de Ctrl, fichiers ouverts par le Finder, menu « Quitter ». */
internal val isMac: Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac")

/**
 * Evenements propres au Mac. Le Finder n'envoie pas le PDF double-clique en argument (comme
 * Windows) mais par un evenement ; Cmd + Q passe par le menu de l'app et fermerait tout sans
 * demander d'enregistrer. Les deux arrivent ici, et la fenetre les traite comme les siens.
 */
internal object MacEvents {
    val openedFiles = Channel<File>(Channel.UNLIMITED)
    val quitRequests = Channel<Unit>(Channel.CONFLATED)

    /** A appeler tout au debut du programme : le Mac garde les fichiers recus avant et les donne ensuite. */
    fun install() {
        if (!isMac) return
        // Nom de l'app dans la barre des menus quand elle est lancee sans installateur (gradlew run).
        System.setProperty("apple.awt.application.name", "Nougat PDF")
        if (!Desktop.isDesktopSupported()) return
        val desktop = Desktop.getDesktop()
        if (desktop.isSupported(Desktop.Action.APP_OPEN_FILE)) {
            desktop.setOpenFileHandler { event -> event.files.filter { it.isFile }.forEach { openedFiles.trySend(it) } }
        }
        if (desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
            desktop.setQuitHandler { _, response ->
                // Pas de fermeture immediate : la fenetre demande d'abord d'enregistrer, puis ferme.
                response.cancelQuit()
                quitRequests.trySend(Unit)
            }
        }
    }
}

package app.nougat.pdf.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import app.nougat.pdf.engine.DeviceAiStatus
import app.nougat.pdf.i18n.Str
import app.nougat.pdf.i18n.tr
import app.nougat.pdf.viewer.ViewerState

/**
 * Garde-fou : dit clairement si ce telephone peut utiliser Gemini Nano (l'IA du telephone), au lieu
 * de cacher en silence les options qui en dependent. Rien sur ordinateur.
 */
@Composable
fun DeviceAiNote(state: ViewerState, modifier: Modifier = Modifier) {
    if (!state.ocrOnPhone) return
    LaunchedEffect(Unit) { state.refreshDeviceAi() }
    val (text, color) = when (state.deviceAi) {
        DeviceAiStatus.Available -> tr(Str.NanoAvailable) to LocalNougatPalette.current.muted
        DeviceAiStatus.Unavailable -> tr(Str.NanoUnavailable) to MaterialTheme.colorScheme.error
        else -> tr(Str.NanoDownloadable) to LocalNougatPalette.current.muted
    }
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodySmall, color = color)
}

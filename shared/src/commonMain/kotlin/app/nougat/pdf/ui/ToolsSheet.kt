package app.nougat.pdf.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nougat.pdf.i18n.Str
import app.nougat.pdf.i18n.tr
import app.nougat.pdf.viewer.DocumentSession
import app.nougat.pdf.viewer.ViewerState

/** Un outil de la feuille : icone, nom, action. */
private class ToolItem(val icon: ImageVector, val label: String, val action: () -> Unit)

/**
 * Tous les outils du document dans une feuille qui monte du bas, ranges par familles (au lieu
 * d'une longue liste dans le menu ⋮, qui ne garde que les gestes sur le fichier).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ToolsSheet(state: ViewerState, session: DocumentSession) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    fun close() { state.toolsOpen = false }
    val groups = buildList {
        add(
            tr(Str.ToolsPages) to listOfNotNull(
                ToolItem(NougatIcons.Pages, tr(Str.OrganizePages)) { state.pagesOpen = true },
                ToolItem(NougatIcons.NewDocument, tr(Str.AppendPdf), state::appendPdf),
                ToolItem(NougatIcons.Image, tr(Str.AppendImages), state::appendImages),
                if (state.canScan) ToolItem(NougatIcons.Camera, tr(Str.ScanAppend), state::appendScan) else null,
                ToolItem(NougatIcons.Numbers, tr(Str.Stamp)) { state.stampOpen = true },
                ToolItem(NougatIcons.Compress, tr(Str.Compress)) { state.compressOpen = true },
            ),
        )
        add(
            tr(Str.ToolsText) to listOfNotNull(
                if (state.canOcr) ToolItem(NougatIcons.Scan, tr(Str.RecognizeText)) { state.ocrDialog = true } else null,
                if (state.canOcr) ToolItem(NougatIcons.Scan, tr(Str.ZoneOcr), state::startZoneOcr) else null,
                ToolItem(NougatIcons.Translate, tr(Str.TranslateTitle)) { state.translation.dialogOpen = true },
                ToolItem(NougatIcons.Todo, tr(Str.Todo), state::startTodo),
                if (state.canReadAloud) ToolItem(NougatIcons.Speaker, tr(Str.ReadAloud), state::startReadAloud) else null,
                if (state.canVoiceNotes) ToolItem(NougatIcons.Mic, tr(Str.VoiceNotes), state::openVoiceNotes) else null,
            ),
        )
        add(
            tr(Str.ToolsConvert) to listOfNotNull(
                ToolItem(NougatIcons.Markdown, tr(Str.ExportMarkdown), state::exportMarkdown),
                if (state.assistantAvailable) ToolItem(NougatIcons.Markdown, tr(Str.ExportMarkdownAi), state::exportMarkdownAi) else null,
                ToolItem(NougatIcons.Book, tr(Str.ExportEpub), state::exportEpub),
                ToolItem(NougatIcons.Compare, tr(Str.CompareDocuments), state::compareWithAnother),
                ToolItem(NougatIcons.Todo, tr(Str.ExpenseReport), state::makeExpenseReport),
            ),
        )
        add(
            tr(Str.ToolsFill) to listOf(
                ToolItem(NougatIcons.QrCode, tr(Str.QrBill), state::openQrBill),
                ToolItem(NougatIcons.EditText, tr(Str.PaperForm), state::startPaperForm),
                ToolItem(NougatIcons.Measure, tr(Str.Measure), state::startMeasure),
            ),
        )
        add(
            tr(Str.ToolsSecurity) to listOf(
                ToolItem(NougatIcons.Censor, tr(Str.Censor)) { state.censor.dialogOpen = true },
                ToolItem(NougatIcons.Watermark, tr(Str.Watermark)) { state.watermarkOpen = true },
                ToolItem(NougatIcons.Shield, tr(Str.Finalize)) { state.finalizeOpen = true },
                ToolItem(NougatIcons.Shield, tr(Str.ProtectWithPassword)) { state.protectOpen = true },
            ),
        )
    }
    ModalBottomSheet(onDismissRequest = ::close, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(tr(Str.ToolsTitle), style = MaterialTheme.typography.titleLarge)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // Autant de colonnes que la largeur le permet (3 au moins), tuiles de meme taille.
                val gap = 8.dp
                val columns = ((maxWidth + gap) / (112.dp + gap)).toInt().coerceIn(3, 8)
                val tile = (maxWidth - gap * (columns - 1)) / columns - 1.dp
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    for ((title, items) in groups) {
                        if (items.isEmpty()) continue
                        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
                            for (item in items) ToolTile(item, tile) { close(); item.action() }
                        }
                    }
                }
            }
            Text(session.name, style = MaterialTheme.typography.labelSmall, color = LocalNougatPalette.current.muted)
        }
    }
}

@Composable
private fun ToolTile(item: ToolItem, width: Dp, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.width(width).heightIn(min = 100.dp).clickable(onClickLabel = item.label, onClick = onClick),
    ) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(item.icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(item.label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 3)
        }
    }
}

package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.FormatAlignRight
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatAlignJustify
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.IncidentTemplate
import com.example.data.RichBulletStyle
import com.example.data.RichFontFamily
import com.example.data.RichTextAlign
import com.example.ui.theme.MedicalTeal
import com.example.util.MediaHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WordDocumentState(
    val text: String = "",
    val fontFamily: RichFontFamily = RichFontFamily.DEFAULT,
    val fontSizeSp: Long = 15L,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underlined: Boolean = false,
    val alignment: RichTextAlign = RichTextAlign.LEFT,
    val bulletStyle: RichBulletStyle = RichBulletStyle.NONE,
    val textColorHex: String = "#0F172A",
    val highlightHex: String = ""
) {
    val isDefaultStyle: Boolean
        get() = fontFamily == RichFontFamily.DEFAULT &&
            fontSizeSp == 15L &&
            !bold &&
            !italic &&
            !underlined &&
            alignment == RichTextAlign.LEFT &&
            bulletStyle == RichBulletStyle.NONE &&
            textColorHex.equals("#0F172A", ignoreCase = true) &&
            highlightHex.isBlank()
}

/**
 * Codec lightweight yang menyimpan gaya Word secara backward-compatible di dalam string
 * `SecurityArchive.description` tanpa mengubah skema Firestore rules (max 6000 char).
 */
object ArchiveWordDescriptionCodec {
    private const val PREFIX = "[[RSMPP_WORD:"
    private const val SUFFIX = "]]"

    fun stripMetadata(raw: String): String {
        val trimmed = raw.trimStart()
        if (!trimmed.startsWith(PREFIX)) return raw
        val endIdx = trimmed.indexOf(SUFFIX)
        if (endIdx < 0) return raw
        return trimmed.substring(endIdx + SUFFIX.length).trimStart('\n', '\r')
    }

    fun parse(raw: String): WordDocumentState {
        val trimmed = raw.trimStart()
        if (!trimmed.startsWith(PREFIX)) {
            return WordDocumentState(text = raw)
        }
        val endIdx = trimmed.indexOf(SUFFIX)
        if (endIdx < 0) {
            return WordDocumentState(text = raw)
        }
        val metaRaw = trimmed.substring(PREFIX.length, endIdx)
        val body = trimmed.substring(endIdx + SUFFIX.length).trimStart('\n', '\r')
        val pairs = metaRaw.split(';').mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq > 0) part.substring(0, eq) to part.substring(eq + 1) else null
        }.toMap()

        val sizeParsed = pairs["size"]?.toLongOrNull()?.coerceIn(12L, 32L) ?: 15L
        return WordDocumentState(
            text = body,
            fontFamily = RichFontFamily.fromRaw(pairs["font"]),
            fontSizeSp = sizeParsed,
            bold = pairs["b"] == "1",
            italic = pairs["i"] == "1",
            underlined = pairs["u"] == "1",
            alignment = RichTextAlign.fromRaw(pairs["align"]),
            bulletStyle = RichBulletStyle.fromRaw(pairs["bullet"]),
            textColorHex = pairs["color"]?.takeIf { it.startsWith("#") } ?: "#0F172A",
            highlightHex = pairs["hl"].orEmpty()
        )
    }

    fun encode(state: WordDocumentState, maxTotalChars: Int = 6000): String {
        val cleanText = state.text.trim()
        if (cleanText.isBlank()) return ""
        if (state.isDefaultStyle) {
            return cleanText.take(maxTotalChars)
        }
        val header = buildString {
            append(PREFIX)
            append("font=").append(state.fontFamily.name).append(';')
            append("size=").append(state.fontSizeSp.coerceIn(12L, 32L)).append(';')
            append("b=").append(if (state.bold) '1' else '0').append(';')
            append("i=").append(if (state.italic) '1' else '0').append(';')
            append("u=").append(if (state.underlined) '1' else '0').append(';')
            append("align=").append(state.alignment.name).append(';')
            append("bullet=").append(state.bulletStyle.name).append(';')
            append("color=").append(state.textColorHex.ifBlank { "#0F172A" }).append(';')
            append("hl=").append(state.highlightHex)
            append(SUFFIX)
            append('\n')
        }
        val maxBodyChars = (maxTotalChars - header.length).coerceAtLeast(100)
        return header + cleanText.take(maxBodyChars)
    }
}

private val WordTextPalette = listOf(
    "#0F172A" to "Hitam",
    "#0B2545" to "Navy",
    "#0D7C7B" to "Teal",
    "#D62828" to "Merah",
    "#B45309" to "Oranye",
    "#1D4ED8" to "Biru",
    "#15803D" to "Hijau"
)

private val WordHighlightPalette = listOf(
    "" to "Putih",
    "#FEF3C7" to "Kuning",
    "#CCFBF1" to "Mint",
    "#FEE2E2" to "Mawar",
    "#DBEAFE" to "Biru Muda",
    "#DCFCE7" to "Hijau Muda"
)

private enum class WordRibbonTray {
    NONE,
    FONT,
    PARAGRAPH,
    COLOR,
    TOOLS
}

private data class WordSnapshot(
    val textFieldValue: TextFieldValue,
    val style: WordDocumentState
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FullScreenWordTextEditor(
    editorTitle: String,
    placeholderText: String = "Mulai ketik teks dokumen atau SOP lengkap di sini...",
    initialState: WordDocumentState,
    allowEmptySave: Boolean = false,
    showIncidentTemplateButton: Boolean = false,
    customIncidentTemplates: List<IncidentTemplate> = emptyList(),
    showParagraphStyleControls: Boolean = true,
    saveButtonLabel: String = "Simpan",
    onDismiss: () -> Unit,
    onSave: (WordDocumentState) -> Unit
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }

    var textFieldValue by remember {
        val t = initialState.text
        mutableStateOf(TextFieldValue(text = t, selection = TextRange(t.length)))
    }
    var fontFamily by remember { mutableStateOf(initialState.fontFamily) }
    var fontSizeSp by remember { mutableLongStateOf(initialState.fontSizeSp.coerceIn(12L, 32L)) }
    var bold by remember { mutableStateOf(initialState.bold) }
    var italic by remember { mutableStateOf(initialState.italic) }
    var underlined by remember { mutableStateOf(initialState.underlined) }
    var alignment by remember { mutableStateOf(initialState.alignment) }
    var bulletStyle by remember { mutableStateOf(initialState.bulletStyle) }
    var textColorHex by remember { mutableStateOf(initialState.textColorHex.ifBlank { "#0F172A" }) }
    var highlightHex by remember { mutableStateOf(initialState.highlightHex) }

    var isPreviewMode by remember { mutableStateOf(false) }
    var activeTray by remember { mutableStateOf(WordRibbonTray.NONE) }

    fun currentDocState(rawText: String = textFieldValue.text): WordDocumentState = WordDocumentState(
        text = rawText,
        fontFamily = fontFamily,
        fontSizeSp = fontSizeSp,
        bold = bold,
        italic = italic,
        underlined = underlined,
        alignment = alignment,
        bulletStyle = bulletStyle,
        textColorHex = textColorHex,
        highlightHex = highlightHex
    )

    // Undo / Redo stacks
    val undoStack = remember { mutableStateListOf<WordSnapshot>() }
    val redoStack = remember { mutableStateListOf<WordSnapshot>() }

    fun recordUndoCheckpoint() {
        val snap = WordSnapshot(textFieldValue, currentDocState())
        val last = undoStack.lastOrNull()
        if (last?.textFieldValue?.text != snap.textFieldValue.text || last.style != snap.style) {
            undoStack.add(snap)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
    }

    fun applySnapshot(snap: WordSnapshot) {
        textFieldValue = snap.textFieldValue
        fontFamily = snap.style.fontFamily
        fontSizeSp = snap.style.fontSizeSp
        bold = snap.style.bold
        italic = snap.style.italic
        underlined = snap.style.underlined
        alignment = snap.style.alignment
        bulletStyle = snap.style.bulletStyle
        textColorHex = snap.style.textColorHex
        highlightHex = snap.style.highlightHex
    }

    fun insertAtCursor(snippet: String) {
        recordUndoCheckpoint()
        val current = textFieldValue.text
        val start = textFieldValue.selection.min.coerceIn(0, current.length)
        val end = textFieldValue.selection.max.coerceIn(0, current.length)
        val updated = current.substring(0, start) + snippet + current.substring(end)
        val newCursor = (start + snippet.length).coerceIn(0, updated.length)
        textFieldValue = TextFieldValue(text = updated, selection = TextRange(newCursor))
    }

    fun insertLinePrefix(prefixBuilder: (lineNumber: Int) -> String) {
        recordUndoCheckpoint()
        val current = textFieldValue.text
        val cursor = textFieldValue.selection.min.coerceIn(0, current.length)
        val beforeCursor = current.substring(0, cursor)
        val lineCountBefore = beforeCursor.count { it == '\n' } + 1
        val needsNewline = beforeCursor.isNotEmpty() && !beforeCursor.endsWith("\n")
        val prefix = (if (needsNewline) "\n" else "") + prefixBuilder(lineCountBefore)
        val updated = current.substring(0, cursor) + prefix + current.substring(cursor)
        val newCursor = (cursor + prefix.length).coerceIn(0, updated.length)
        textFieldValue = TextFieldValue(text = updated, selection = TextRange(newCursor))
    }

    BackHandler {
        if (activeTray != WordRibbonTray.NONE) {
            activeTray = WordRibbonTray.NONE
        } else if (isPreviewMode) {
            isPreviewMode = false
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        if (!isPreviewMode) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val wordCount = remember(textFieldValue.text) {
        textFieldValue.text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val charCount = textFieldValue.text.length

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier
                .fillMaxSize()
                .testTag("fullscreen_word_editor_root")
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // 1. Word Top Action Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("word_editor_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Tutup Editor")
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = editorTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$wordCount kata • $charCount karakter • ${fontSizeSp}pt",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = {
                                val prev = undoStack.removeLastOrNull() ?: return@IconButton
                                redoStack.add(WordSnapshot(textFieldValue, currentDocState()))
                                applySnapshot(prev)
                            },
                            enabled = undoStack.isNotEmpty(),
                            modifier = Modifier.testTag("word_editor_undo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                        }

                        IconButton(
                            onClick = {
                                val next = redoStack.removeLastOrNull() ?: return@IconButton
                                undoStack.add(WordSnapshot(textFieldValue, currentDocState()))
                                applySnapshot(next)
                            },
                            enabled = redoStack.isNotEmpty(),
                            modifier = Modifier.testTag("word_editor_redo_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                        }

                        IconButton(
                            onClick = { isPreviewMode = !isPreviewMode },
                            modifier = Modifier.testTag("word_editor_preview_toggle")
                        ) {
                            Icon(
                                imageVector = if (isPreviewMode) Icons.Filled.Edit else Icons.Filled.Visibility,
                                contentDescription = if (isPreviewMode) "Kembali Edit" else "Pratinjau Baca",
                                tint = if (isPreviewMode) MedicalTeal else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        Button(
                            onClick = { onSave(currentDocState(textFieldValue.text.trim())) },
                            enabled = allowEmptySave || textFieldValue.text.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("word_editor_save_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(saveButtonLabel, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // 2. Top Office Ribbon Toolbar (Always visible at TOP above paper & keyboard!)
                if (!isPreviewMode) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("word_editor_top_ribbon")
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 840.dp)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                // Font Selector Pill (clearly displays active font)
                                WordRibbonLabelPill(
                                    label = fontFamily.label,
                                    icon = Icons.Filled.TextFields,
                                    active = activeTray == WordRibbonTray.FONT,
                                    trailingDropdown = true,
                                    onClick = {
                                        activeTray = if (activeTray == WordRibbonTray.FONT) {
                                            WordRibbonTray.NONE
                                        } else {
                                            WordRibbonTray.FONT
                                        }
                                    },
                                    modifier = Modifier.testTag("word_editor_font_button")
                                )

                                // Font Size Stepper (- 15pt +)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (fontSizeSp > 12L) {
                                                    recordUndoCheckpoint()
                                                    fontSizeSp -= 2L
                                                }
                                            },
                                            modifier = Modifier.testTag("word_editor_font_minus")
                                        ) {
                                            Icon(
                                                Icons.Filled.Remove,
                                                contentDescription = "Perkecil font",
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                        Text(
                                            text = "${fontSizeSp}pt",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = {
                                                if (fontSizeSp < 32L) {
                                                    recordUndoCheckpoint()
                                                    fontSizeSp += 2L
                                                }
                                            },
                                            modifier = Modifier.testTag("word_editor_font_plus")
                                        ) {
                                            Icon(
                                                Icons.Filled.Add,
                                                contentDescription = "Perbesar font",
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }

                                // Bold / Italic / Underline Group
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    WordRibbonIconToggle(
                                        active = bold,
                                        onClick = {
                                            recordUndoCheckpoint()
                                            bold = !bold
                                        },
                                        icon = Icons.Filled.FormatBold,
                                        contentDescription = "Tebal",
                                        modifier = Modifier.testTag("word_editor_bold")
                                    )
                                    WordRibbonIconToggle(
                                        active = italic,
                                        onClick = {
                                            recordUndoCheckpoint()
                                            italic = !italic
                                        },
                                        icon = Icons.Filled.FormatItalic,
                                        contentDescription = "Miring",
                                        modifier = Modifier.testTag("word_editor_italic")
                                    )
                                    WordRibbonIconToggle(
                                        active = underlined,
                                        onClick = {
                                            recordUndoCheckpoint()
                                            underlined = !underlined
                                        },
                                        icon = Icons.Filled.FormatUnderlined,
                                        contentDescription = "Garis bawah",
                                        modifier = Modifier.testTag("word_editor_underline")
                                    )
                                }

                                // Alignment Group (Left, Center, Right, Justify) - never split mid-group
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    WordRibbonIconToggle(
                                        active = alignment == RichTextAlign.LEFT,
                                        onClick = {
                                            recordUndoCheckpoint()
                                            alignment = RichTextAlign.LEFT
                                        },
                                        icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
                                        contentDescription = "Rata kiri",
                                        modifier = Modifier.testTag("word_editor_align_left")
                                    )
                                    WordRibbonIconToggle(
                                        active = alignment == RichTextAlign.CENTER,
                                        onClick = {
                                            recordUndoCheckpoint()
                                            alignment = RichTextAlign.CENTER
                                        },
                                        icon = Icons.Filled.FormatAlignCenter,
                                        contentDescription = "Rata tengah",
                                        modifier = Modifier.testTag("word_editor_align_center")
                                    )
                                    WordRibbonIconToggle(
                                        active = alignment == RichTextAlign.RIGHT,
                                        onClick = {
                                            recordUndoCheckpoint()
                                            alignment = RichTextAlign.RIGHT
                                        },
                                        icon = Icons.AutoMirrored.Filled.FormatAlignRight,
                                        contentDescription = "Rata kanan",
                                        modifier = Modifier.testTag("word_editor_align_right")
                                    )
                                    WordRibbonIconToggle(
                                        active = alignment == RichTextAlign.JUSTIFY,
                                        onClick = {
                                            recordUndoCheckpoint()
                                            alignment = RichTextAlign.JUSTIFY
                                        },
                                        icon = Icons.Filled.FormatAlignJustify,
                                        contentDescription = "Rata kanan-kiri",
                                        modifier = Modifier.testTag("word_editor_align_justify")
                                    )
                                }

                                // Extra Office Trays (Paragraph / Colors / Tools)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (showParagraphStyleControls) {
                                        WordRibbonLabelPill(
                                            label = if (bulletStyle == RichBulletStyle.NONE) "Paragraf" else bulletStyle.label,
                                            icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                            active = activeTray == WordRibbonTray.PARAGRAPH || bulletStyle != RichBulletStyle.NONE,
                                            trailingDropdown = true,
                                            onClick = {
                                                activeTray = if (activeTray == WordRibbonTray.PARAGRAPH) {
                                                    WordRibbonTray.NONE
                                                } else {
                                                    WordRibbonTray.PARAGRAPH
                                                }
                                            },
                                            modifier = Modifier.testTag("word_editor_paragraph_button")
                                        )
                                    }

                                    WordRibbonLabelPill(
                                        label = "Warna",
                                        icon = Icons.Filled.FormatColorText,
                                        active = activeTray == WordRibbonTray.COLOR,
                                        indicatorColor = MediaHelper.parseHexColorOrDefault(textColorHex, Color(0xFF0F172A)),
                                        onClick = {
                                            activeTray = if (activeTray == WordRibbonTray.COLOR) {
                                                WordRibbonTray.NONE
                                            } else {
                                                WordRibbonTray.COLOR
                                            }
                                        },
                                        modifier = Modifier.testTag("word_editor_color_button")
                                    )

                                    WordRibbonLabelPill(
                                        label = "Alat",
                                        icon = Icons.Filled.Title,
                                        active = activeTray == WordRibbonTray.TOOLS,
                                        trailingDropdown = true,
                                        onClick = {
                                            activeTray = if (activeTray == WordRibbonTray.TOOLS) {
                                                WordRibbonTray.NONE
                                            } else {
                                                WordRibbonTray.TOOLS
                                            }
                                        },
                                        modifier = Modifier.testTag("word_editor_tools_button")
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // 3. Expandable Top Drawer Directly Below Ribbon (Font / Paragraph / Colors / Tools)
                AnimatedVisibility(
                    visible = activeTray != WordRibbonTray.NONE && !isPreviewMode,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (activeTray) {
                                WordRibbonTray.FONT -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Pilih Jenis Font",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        TextButton(onClick = { activeTray = WordRibbonTray.NONE }) {
                                            Text("Tutup")
                                        }
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        RichFontFamily.entries.forEach { ff ->
                                            FilterChip(
                                                selected = fontFamily == ff,
                                                onClick = {
                                                    recordUndoCheckpoint()
                                                    fontFamily = ff
                                                },
                                                label = {
                                                    Text(
                                                        text = ff.label,
                                                        fontFamily = ff.composeFamily
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }

                                WordRibbonTray.PARAGRAPH -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Gaya Paragraf",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        TextButton(onClick = { activeTray = WordRibbonTray.NONE }) {
                                            Text("Tutup")
                                        }
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        RichBulletStyle.entries.forEach { st ->
                                            FilterChip(
                                                selected = bulletStyle == st,
                                                onClick = {
                                                    recordUndoCheckpoint()
                                                    bulletStyle = st
                                                },
                                                label = { Text(st.label) }
                                            )
                                        }
                                    }
                                }

                                WordRibbonTray.COLOR -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Warna Teks & Kertas",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        TextButton(onClick = { activeTray = WordRibbonTray.NONE }) {
                                            Text("Tutup")
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Warna Teks", style = MaterialTheme.typography.labelMedium)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            WordTextPalette.forEach { (hex, _) ->
                                                val swatchColor = MediaHelper.parseHexColorOrDefault(hex, Color.Black)
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable {
                                                            recordUndoCheckpoint()
                                                            textColorHex = hex
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(CircleShape)
                                                            .background(swatchColor)
                                                            .border(
                                                                width = if (textColorHex.equals(hex, true)) 3.dp else 1.dp,
                                                                color = if (textColorHex.equals(hex, true)) {
                                                                    MaterialTheme.colorScheme.primary
                                                                } else {
                                                                    Color.LightGray
                                                                },
                                                                shape = CircleShape
                                                            )
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Kertas / Sorotan", style = MaterialTheme.typography.labelMedium)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            WordHighlightPalette.forEach { (hex, _) ->
                                                val swatchColor = if (hex.isEmpty()) {
                                                    Color.White
                                                } else {
                                                    MediaHelper.parseHexColorOrDefault(hex, Color.Yellow)
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clickable {
                                                            recordUndoCheckpoint()
                                                            highlightHex = hex
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(28.dp)
                                                            .clip(CircleShape)
                                                            .background(swatchColor)
                                                            .border(
                                                                width = if (highlightHex.equals(hex, true)) 3.dp else 1.dp,
                                                                color = if (highlightHex.equals(hex, true)) {
                                                                    MaterialTheme.colorScheme.primary
                                                                } else {
                                                                    Color.Gray
                                                                },
                                                                shape = CircleShape
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (hex.isEmpty()) {
                                                            Text("×", fontSize = 12.sp, color = Color.DarkGray)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                WordRibbonTray.TOOLS -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Sisipan Cepat & Alat Dokumen Word",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        TextButton(onClick = { activeTray = WordRibbonTray.NONE }) {
                                            Text("Tutup")
                                        }
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { insertLinePrefix { "• " } }
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("+ Poin")
                                        }
                                        OutlinedButton(
                                            onClick = { insertLinePrefix { lineNo -> "$lineNo. " } }
                                        ) {
                                            Icon(Icons.Filled.FormatListNumbered, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("+ Nomor")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val stamp = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
                                                insertAtCursor("$stamp WIB — ")
                                            }
                                        ) {
                                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("+ Tgl & Jam")
                                        }
                                        if (showIncidentTemplateButton) {
                                            customIncidentTemplates.forEach { tpl ->
                                                OutlinedButton(
                                                    onClick = {
                                                        recordUndoCheckpoint()
                                                        val parsedTpl = ArchiveWordDescriptionCodec.parse(tpl.bodyTemplate)
                                                        val newText = if (textFieldValue.text.isBlank()) {
                                                            parsedTpl.text
                                                        } else {
                                                            textFieldValue.text.trimEnd() + "\n\n" + parsedTpl.text
                                                        }
                                                        fontFamily = parsedTpl.fontFamily
                                                        fontSizeSp = parsedTpl.fontSizeSp
                                                        bold = parsedTpl.bold
                                                        italic = parsedTpl.italic
                                                        underlined = parsedTpl.underlined
                                                        alignment = parsedTpl.alignment
                                                        bulletStyle = parsedTpl.bulletStyle
                                                        textColorHex = parsedTpl.textColorHex
                                                        highlightHex = parsedTpl.highlightHex
                                                        textFieldValue = TextFieldValue(
                                                            text = newText,
                                                            selection = TextRange(newText.length)
                                                        )
                                                        activeTray = WordRibbonTray.NONE
                                                    }
                                                ) {
                                                    Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Templet: ${tpl.templateName}")
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    insertAtCursor(
                                                        buildString {
                                                            appendLine("1. Situasi Awal:")
                                                            appendLine("2. Kronologi Kejadian:")
                                                            appendLine("3. Tindakan Petugas SATPAM:")
                                                            append("4. Status & Tindak Lanjut:")
                                                        }
                                                    )
                                                }
                                            ) {
                                                Icon(Icons.Filled.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Template Kronologi")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(
                                                    ClipData.newPlainText(editorTitle, textFieldValue.text)
                                                )
                                            }
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Salin Semua")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                recordUndoCheckpoint()
                                                fontFamily = RichFontFamily.DEFAULT
                                                fontSizeSp = 15L
                                                bold = false
                                                italic = false
                                                underlined = false
                                                alignment = RichTextAlign.LEFT
                                                bulletStyle = RichBulletStyle.NONE
                                                textColorHex = "#0F172A"
                                                highlightHex = ""
                                            }
                                        ) {
                                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Reset Gaya")
                                        }
                                    }
                                }

                                WordRibbonTray.NONE -> Unit
                            }
                        }
                    }
                    HorizontalDivider()
                }

                // 4. Full-Height Word Document Paper Canvas
                val calloutPaperBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                val paperColor = remember(highlightHex, bulletStyle, calloutPaperBg) {
                    when {
                        highlightHex.isNotBlank() -> MediaHelper.parseHexColorOrDefault(highlightHex, Color.White)
                        bulletStyle == RichBulletStyle.CALLOUT -> calloutPaperBg
                        else -> Color.White
                    }
                }
                val inkColor = remember(textColorHex) {
                    MediaHelper.parseHexColorOrDefault(textColorHex, Color(0xFF0F172A))
                }
                val liveTextStyle = remember(
                    fontFamily,
                    fontSizeSp,
                    bold,
                    italic,
                    underlined,
                    alignment,
                    inkColor
                ) {
                    TextStyle(
                        fontFamily = fontFamily.composeFamily,
                        fontSize = fontSizeSp.toInt().sp,
                        lineHeight = (fontSizeSp.toInt() + 8).sp,
                        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = if (underlined) TextDecoration.Underline else TextDecoration.None,
                        textAlign = alignment.composeAlign,
                        color = inkColor
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = paperColor,
                        tonalElevation = 1.dp,
                        shadowElevation = 3.dp,
                        border = BorderStroke(
                            width = if (bulletStyle == RichBulletStyle.CALLOUT) 2.dp else 1.dp,
                            color = if (bulletStyle == RichBulletStyle.CALLOUT) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 820.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .clickable(enabled = !isPreviewMode) {
                                    runCatching { focusRequester.requestFocus() }
                                }
                                .padding(horizontal = 18.dp, vertical = 16.dp)
                        ) {
                            // Paragraph badge indicator if bullet/numbered/callout active
                            if (bulletStyle != RichBulletStyle.NONE) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                ) {
                                    Text(
                                        text = when (bulletStyle) {
                                            RichBulletStyle.BULLET -> "• Paragraf Poin"
                                            RichBulletStyle.NUMBERED -> "1. Paragraf Bernomor"
                                            RichBulletStyle.CALLOUT -> "Kotak Penting / Highlight SOP"
                                            RichBulletStyle.NONE -> ""
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            val visualPrefix = when (bulletStyle) {
                                RichBulletStyle.BULLET -> "• "
                                RichBulletStyle.NUMBERED -> "1. "
                                else -> ""
                            }

                            if (isPreviewMode) {
                                SelectionContainer {
                                    Text(
                                        text = visualPrefix + textFieldValue.text.ifBlank { placeholderText },
                                        style = liveTextStyle.copy(
                                            color = if (textFieldValue.text.isBlank()) {
                                                inkColor.copy(alpha = 0.45f)
                                            } else {
                                                inkColor
                                            }
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    if (visualPrefix.isNotEmpty()) {
                                        Text(
                                            text = visualPrefix,
                                            style = liveTextStyle,
                                            modifier = Modifier.padding(end = 4.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 240.dp)
                                    ) {
                                        if (textFieldValue.text.isEmpty()) {
                                            Text(
                                                text = placeholderText,
                                                style = liveTextStyle.copy(
                                                    color = inkColor.copy(alpha = 0.42f)
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        BasicTextField(
                                            value = textFieldValue,
                                            onValueChange = { next ->
                                                if (next.text != textFieldValue.text) {
                                                    val lastText = undoStack.lastOrNull()?.textFieldValue?.text
                                                    if (lastText == null ||
                                                        kotlin.math.abs(next.text.length - lastText.length) >= 4 ||
                                                        next.text.endsWith("\n") ||
                                                        next.text.endsWith(" ")
                                                    ) {
                                                        recordUndoCheckpoint()
                                                    }
                                                }
                                                textFieldValue = next
                                            },
                                            textStyle = liveTextStyle,
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 240.dp)
                                                .focusRequester(focusRequester)
                                                .testTag("word_editor_canvas_input")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WordRibbonIconToggle(
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) MaterialTheme.colorScheme.primary else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun WordRibbonLabelPill(
    label: String,
    icon: ImageVector,
    active: Boolean,
    trailingDropdown: Boolean = false,
    indicatorColor: Color? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (active) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (active) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                }
            ),
            modifier = Modifier.height(36.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                if (indicatorColor != null) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(indicatorColor)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (trailingDropdown) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

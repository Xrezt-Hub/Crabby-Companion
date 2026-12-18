package com.crabby.companion.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crabby.companion.data.DiagnosticSeverity
import com.crabby.companion.data.ScriptDocument
import com.crabby.companion.luau.LuauFormatter
import com.crabby.companion.luau.LuauVisualTransformation
import com.crabby.companion.ui.CrabbyUiState
import com.crabby.companion.ui.components.CrabbyCard
import com.crabby.companion.ui.components.CrabbyPillBadge
import com.crabby.companion.ui.theme.LocalCrabbyPalette

@Composable
fun EditorScreen(
    state: CrabbyUiState,
    onSelectTab: (Int) -> Unit,
    onCreateTab: () -> Unit,
    onCloseTab: (Int) -> Unit,
    onRenameTab: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFormat: () -> Unit,
    onSave: () -> Unit,
    onOpenSavedScript: (ScriptDocument) -> Unit,
    onDeleteSavedScript: (String) -> Unit,
    onImportLua: () -> Unit,
    onExportLua: (String, String) -> Unit,
    onRunInSandbox: () -> Unit,
    onClearJumpLine: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val palette = LocalCrabbyPalette.current
    val clipboard = LocalClipboardManager.current
    val activeTab = state.activeTab

    var textFieldValue by remember(activeTab.id) {
        mutableStateOf(TextFieldValue(activeTab.content))
    }

    LaunchedEffect(activeTab.id, activeTab.content) {
        if (textFieldValue.text != activeTab.content) {
            val safeCursor = textFieldValue.selection.start.coerceIn(0, activeTab.content.length)
            textFieldValue = TextFieldValue(activeTab.content, TextRange(safeCursor))
        }
    }

    LaunchedEffect(state.jumpToLineRequest) {
        val targetLine = state.jumpToLineRequest ?: return@LaunchedEffect
        val lines = textFieldValue.text.split("\n")
        var offset = 0
        for (i in 0 until (targetLine - 1).coerceIn(0, lines.size)) {
            offset += lines[i].length + 1
        }
        val clamped = offset.coerceIn(0, textFieldValue.text.length)
        textFieldValue = textFieldValue.copy(selection = TextRange(clamped))
        onClearJumpLine()
    }

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var showLibraryDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val errorCount = state.diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
    val warnCount = state.diagnostics.count { it.severity == DiagnosticSeverity.WARNING }

    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(state.tabs, key = { _, t -> t.id }) { index, tab ->
                    val selected = index == state.activeTabIndex
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) palette.surfaceElevated else palette.background,
                        border = BorderStroke(1.dp, if (selected) palette.primary else palette.border),
                        modifier = Modifier.clickable { onSelectTab(index) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = (if (tab.isDirty) "• " else "") + tab.title,
                                color = if (selected) palette.textPrimary else palette.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { onCloseTab(index) },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close tab", tint = palette.textSecondary, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
            IconButton(onClick = onCreateTab, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "New Tab", tint = palette.primary)
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surfaceElevated)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                FilledTonalButton(
                    onClick = onRunInSandbox,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = palette.primary,
                        contentColor = palette.background
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Run", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            item { EditorToolbarButton(Icons.Rounded.Save, "Save", onSave) }
            item { EditorToolbarButton(Icons.Rounded.FolderOpen, "Library") { showLibraryDialog = true } }
            item { EditorToolbarButton(Icons.Rounded.AutoFixHigh, "Format", onFormat) }
            item { EditorToolbarButton(Icons.Rounded.Search, "Find") { showSearchBar = !showSearchBar } }
            item { EditorToolbarButton(Icons.Rounded.Undo, "Undo", onUndo) }
            item { EditorToolbarButton(Icons.Rounded.Redo, "Redo", onRedo) }
            item {
                EditorToolbarButton(Icons.Rounded.ContentCopy, "Copy") {
                    clipboard.setText(AnnotatedString(textFieldValue.text))
                    onShowToast("Copied script to clipboard")
                }
            }
            item {
                EditorToolbarButton(Icons.Rounded.ContentPaste, "Paste") {
                    val clip = clipboard.getText()?.text
                    if (!clip.isNullOrEmpty()) {
                        val sel = textFieldValue.selection
                        val start = minOf(sel.start, sel.end).coerceIn(0, textFieldValue.text.length)
                        val end = maxOf(sel.start, sel.end).coerceIn(0, textFieldValue.text.length)
                        val updated = textFieldValue.text.substring(0, start) + clip + textFieldValue.text.substring(end)
                        textFieldValue = TextFieldValue(updated, TextRange(start + clip.length))
                        onContentChange(updated)
                        onShowToast("Pasted from clipboard")
                    } else {
                        onShowToast("Clipboard is empty")
                    }
                }
            }
            item { EditorToolbarButton(Icons.Rounded.DriveFileRenameOutline, "Rename") { showRenameDialog = true } }
            item { EditorToolbarButton(Icons.Rounded.FileOpen, "Import", onImportLua) }
            item { EditorToolbarButton(Icons.Rounded.FileDownload, "Export") { onExportLua(activeTab.title, activeTab.content) } }
        }

        if (showSearchBar) {
            val matchCount = remember(textFieldValue.text, searchQuery) {
                if (searchQuery.isEmpty()) 0
                else Regex(Regex.escape(searchQuery), RegexOption.IGNORE_CASE).findAll(textFieldValue.text).count()
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Find in script...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(fontSize = 13.sp, color = palette.textPrimary)
                    )
                    CrabbyPillBadge("$matchCount found")
                    IconButton(onClick = { showSearchBar = false }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Search", tint = palette.textSecondary)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = replaceQuery,
                        onValueChange = { replaceQuery = it },
                        placeholder = { Text("Replace with...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = TextStyle(fontSize = 13.sp, color = palette.textPrimary)
                    )
                    FilledTonalButton(
                        onClick = {
                            if (searchQuery.isNotEmpty()) {
                                val replaced = textFieldValue.text.replace(searchQuery, replaceQuery, ignoreCase = true)
                                textFieldValue = TextFieldValue(replaced, TextRange(replaced.length))
                                onContentChange(replaced)
                                onShowToast("Replaced all matches")
                            }
                        },
                        enabled = searchQuery.isNotEmpty(),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Replace All", fontSize = 12.sp) }
                }
            }
        }

        val lineCount = remember(textFieldValue.text) { textFieldValue.text.count { it == '\n' } + 1 }
        val fontSizeSp = state.settings.fontSizeSp.sp
        val lineHeightSp = (state.settings.fontSizeSp + 6).sp

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScroll)
                .background(palette.background)
                .padding(vertical = 10.dp)
        ) {
            if (state.settings.showLineNumbers) {
                val gutterText = remember(lineCount) { (1..lineCount).joinToString("\n") }
                Text(
                    text = gutterText,
                    color = palette.textSecondary.copy(alpha = 0.6f),
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSizeSp,
                    lineHeight = lineHeightSp,
                    modifier = Modifier
                        .widthIn(min = 38.dp)
                        .padding(start = 8.dp, end = 8.dp)
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(palette.border)
                )
            }

            val visualTransformation = remember(state.settings.syntaxHighlighting, palette.syntax) {
                LuauVisualTransformation(
                    enabled = state.settings.syntaxHighlighting,
                    colors = palette.syntax
                )
            }

            BasicTextField(
                value = textFieldValue,
                onValueChange = { incoming ->
                    val processed = if (
                        state.settings.autoIndent &&
                        incoming.text.length == textFieldValue.text.length + 1 &&
                        incoming.selection.collapsed &&
                        incoming.selection.start > 0 &&
                        incoming.text[incoming.selection.start - 1] == '\n'
                    ) {
                        val cursor = incoming.selection.start
                        val before = incoming.text.substring(0, cursor - 1)
                        val after = incoming.text.substring(cursor)
                        val indent = LuauFormatter.computeNewlineIndent(before, state.settings.tabWidth)
                        val nextText = "$before\n$indent$after"
                        TextFieldValue(nextText, TextRange(cursor + indent.length))
                    } else {
                        incoming
                    }
                    textFieldValue = processed
                    onContentChange(processed.text)
                },
                textStyle = TextStyle(
                    color = palette.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = fontSizeSp,
                    lineHeight = lineHeightSp
                ),
                cursorBrush = SolidColor(palette.primary),
                visualTransformation = visualTransformation,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 420.dp)
                    .then(if (!state.settings.wordWrap) Modifier.horizontalScroll(horizontalScroll) else Modifier)
                    .padding(horizontal = 10.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Luau • $lineCount lines • ${textFieldValue.text.length} chars",
                color = palette.textSecondary,
                fontSize = 11.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "$errorCount err",
                    color = if (errorCount > 0) palette.error else palette.success,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$warnCount warn",
                    color = if (warnCount > 0) palette.warning else palette.textSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }

    if (showLibraryDialog) {
        AlertDialog(
            onDismissRequest = { showLibraryDialog = false },
            containerColor = palette.surface,
            title = { Text("Saved Script Library", color = palette.textPrimary) },
            text = {
                if (state.savedScripts.isEmpty()) {
                    Text("No saved scripts yet. Tap Save to store your active script.", color = palette.textSecondary, fontSize = 13.sp)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.savedScripts, key = { it.id }) { doc ->
                            CrabbyCard(
                                onClick = {
                                    onOpenSavedScript(doc)
                                    showLibraryDialog = false
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text("${doc.content.lines().size} lines • ${doc.category}", color = palette.textSecondary, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { onDeleteSavedScript(doc.id) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLibraryDialog = false }) { Text("Close") } }
        )
    }

    if (showRenameDialog) {
        var nameInput by remember(activeTab.title) { mutableStateOf(activeTab.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = palette.surface,
            title = { Text("Rename Script Tab", color = palette.textPrimary) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Filename (.luau)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameTab(nameInput)
                    showRenameDialog = false
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EditorToolbarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val palette = LocalCrabbyPalette.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = palette.textPrimary, modifier = Modifier.size(15.dp))
            Text(label, color = palette.textPrimary, fontSize = 11.sp)
        }
    }
}

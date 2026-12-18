package com.crabby.companion.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crabby.companion.data.ConsoleLevel
import com.crabby.companion.data.DiagnosticSeverity
import com.crabby.companion.luau.LuauFormatter
import com.crabby.companion.luau.LuauSyntaxHighlighter
import com.crabby.companion.ui.CrabbyUiState
import com.crabby.companion.ui.components.CrabbyCard
import com.crabby.companion.ui.components.CrabbyPillBadge
import com.crabby.companion.ui.theme.LocalCrabbyPalette

private enum class DevToolTab(val title: String) {
    SANDBOX("Output"),
    SYNTAX("Syntax"),
    FORMAT("Format"),
    DEBUG("Debug")
}

@Composable
fun DevToolsScreen(
    state: CrabbyUiState,
    onRunSandbox: (Boolean) -> Unit,
    onRunSyntaxCheck: () -> Unit,
    onApplyFormat: () -> Unit,
    onClearConsole: () -> Unit,
    onToggleBreakpoint: (Int) -> Unit,
    onJumpToLine: (Int) -> Unit,
    onShowToast: (String) -> Unit
) {
    val palette = LocalCrabbyPalette.current
    val clipboard = LocalClipboardManager.current
    var selectedTool by remember { mutableStateOf(DevToolTab.SANDBOX) }
    var errorsOnly by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("DevTools", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Target: ${state.activeTab.title}", color = palette.textSecondary, fontSize = 12.sp)
            }
            Button(
                onClick = { onRunSandbox(false) },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.background, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Run Sandbox", color = palette.background, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DevToolTab.entries.forEach { tab ->
                val active = tab == selectedTool
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) palette.primary else palette.surface)
                        .clickable { selectedTool = tab }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.title,
                        color = if (active) palette.background else palette.textSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        when (selectedTool) {
            DevToolTab.SANDBOX -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !errorsOnly,
                            onClick = { errorsOnly = false },
                            label = { Text("All (${state.consoleEntries.size})", fontSize = 11.sp) }
                        )
                        val errCount = state.consoleEntries.count { it.level == ConsoleLevel.ERROR || it.level == ConsoleLevel.WARN }
                        FilterChip(
                            selected = errorsOnly,
                            onClick = { errorsOnly = true },
                            label = { Text("Errors/Warn ($errCount)", fontSize = 11.sp) }
                        )
                    }
                    Row {
                        IconButton(onClick = {
                            val text = state.consoleEntries.joinToString("\n") { "[${it.timestamp}] ${it.level}: ${it.message}" }
                            clipboard.setText(AnnotatedString(text))
                            onShowToast("Copied console log")
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Output", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onClearConsole) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                val entries = if (errorsOnly) {
                    state.consoleEntries.filter { it.level == ConsoleLevel.ERROR || it.level == ConsoleLevel.WARN }
                } else state.consoleEntries

                CrabbyCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    if (entries.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                "Console is empty. Tap 'Run Sandbox' to test '${state.activeTab.title}' locally.",
                                color = palette.textSecondary,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(entries, key = { it.id }) { entry ->
                                val color = when (entry.level) {
                                    ConsoleLevel.ERROR -> palette.error
                                    ConsoleLevel.WARN -> palette.warning
                                    ConsoleLevel.SYSTEM -> palette.success
                                    ConsoleLevel.INFO -> palette.primary
                                    ConsoleLevel.PRINT -> palette.textPrimary
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (entry.line != null) Modifier.clickable { onJumpToLine(entry.line) } else Modifier),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(entry.timestamp, color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                    Text(entry.message, color = color, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            DevToolTab.SYNTAX -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${state.diagnostics.size} diagnostic(s) in active script", color = palette.textSecondary, fontSize = 12.sp)
                    OutlinedButton(onClick = onRunSyntaxCheck, shape = RoundedCornerShape(10.dp)) {
                        Text("Re-check", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (state.diagnostics.isEmpty()) {
                    CrabbyCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = palette.success)
                            Column {
                                Text("Clean Luau Syntax", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text("No block mismatches, delimiter errors, or unused locals detected.", color = palette.textSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                        items(state.diagnostics) { diag ->
                            val isErr = diag.severity == DiagnosticSeverity.ERROR
                            CrabbyCard(onClick = { onJumpToLine(diag.line) }) {
                                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(
                                        imageVector = if (isErr) Icons.Rounded.Error else Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = if (isErr) palette.error else palette.warning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CrabbyPillBadge("Line ${diag.line}:${diag.column}", color = if (isErr) palette.error else palette.warning)
                                            Text(diag.code, color = palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(diag.message, color = palette.textPrimary, fontSize = 13.sp)
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Jump", tint = palette.textSecondary)
                                }
                            }
                        }
                    }
                }
            }

            DevToolTab.FORMAT -> {
                val formattedPreview = remember(state.activeTab.content, state.settings.tabWidth) {
                    LuauFormatter.format(state.activeTab.content, state.settings.tabWidth)
                }
                val isAlreadyClean = formattedPreview == state.activeTab.content
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAlreadyClean) "Already formatted (${state.settings.tabWidth} spaces)" else "Formatting improvements ready",
                        color = if (isAlreadyClean) palette.success else palette.warning,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Button(onClick = onApplyFormat, enabled = !isAlreadyClean, shape = RoundedCornerShape(10.dp)) {
                        Text("Apply to Editor", color = palette.background, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                CrabbyCard(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 14.dp),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    val highlighted = remember(formattedPreview, palette.syntax) {
                        LuauSyntaxHighlighter.highlight(formattedPreview, palette.syntax)
                    }
                    Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(text = highlighted, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }

            DevToolTab.DEBUG -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onRunSandbox(true) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Rounded.BugReport, contentDescription = null, tint = palette.background, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Run to Breakpoint", color = palette.background, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = { onRunSandbox(false) }, shape = RoundedCornerShape(10.dp)) {
                        Text("Run Full", fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))

                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    item {
                        CrabbyCard {
                            Text("Breakpoints (tap a line to toggle)", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Spacer(Modifier.height(8.dp))
                            val lines = state.activeTab.content.lines()
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                lines.take(25).forEachIndexed { idx, text ->
                                    val lineNo = idx + 1
                                    val hasBp = lineNo in state.breakpoints
                                    val isStoppedHere = state.debugSnapshot?.isPausedAtBreakpoint == true && state.debugSnapshot.currentLine == lineNo
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isStoppedHere) palette.primaryMuted else palette.background)
                                            .clickable { onToggleBreakpoint(lineNo) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(if (hasBp) palette.error else palette.border)
                                        )
                                        Text(lineNo.toString().padStart(2, ' '), color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                        Text(text.ifBlank { " " }, color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        CrabbyCard {
                            val snap = state.debugSnapshot
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Variable Inspector", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                if (snap != null) {
                                    CrabbyPillBadge(
                                        text = if (snap.isPausedAtBreakpoint) "Paused L${snap.currentLine}" else "Completed L${snap.currentLine}",
                                        color = if (snap.isPausedAtBreakpoint) palette.warning else palette.success
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            if (snap == null || snap.variables.isEmpty()) {
                                Text("Run the debugger to inspect live Luau variables and types.", color = palette.textSecondary, fontSize = 12.sp)
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    snap.variables.forEach { v ->
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(v.name, color = palette.primary, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            Text("${v.value} (${v.typeName})", color = palette.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        CrabbyCard {
                            Text("Execution Trace", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Spacer(Modifier.height(6.dp))
                            val trace = state.debugSnapshot?.trace.orEmpty()
                            if (trace.isEmpty()) {
                                Text("No trace recorded yet.", color = palette.textSecondary, fontSize = 12.sp)
                            } else {
                                trace.takeLast(12).forEach { step ->
                                    Text(step, color = palette.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

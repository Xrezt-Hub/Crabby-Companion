package com.crabby.companion.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crabby.companion.data.HubScript
import com.crabby.companion.data.ScriptHubCatalog
import com.crabby.companion.luau.LuauSyntaxHighlighter
import com.crabby.companion.ui.CrabbyUiState
import com.crabby.companion.ui.components.CrabbyCard
import com.crabby.companion.ui.components.CrabbyPillBadge
import com.crabby.companion.ui.theme.LocalCrabbyPalette

@Composable
fun ScriptHubScreen(
    state: CrabbyUiState,
    onToggleFavorite: (String) -> Unit,
    onOpenInEditor: (HubScript) -> Unit,
    onImportLua: () -> Unit,
    onExportLua: (String, String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val palette = LocalCrabbyPalette.current
    val clipboard = LocalClipboardManager.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var previewScript by remember { mutableStateOf<HubScript?>(null) }

    val filtered = remember(state.hubScripts, state.favoriteHubIds, searchQuery, selectedCategory) {
        state.hubScripts.filter { script ->
            val catMatch = when (selectedCategory) {
                "All" -> true
                "Favorites" -> script.id in state.favoriteHubIds
                else -> script.category.equals(selectedCategory, ignoreCase = true)
            }
            val q = searchQuery.trim()
            val queryMatch = q.isEmpty() ||
                script.title.contains(q, ignoreCase = true) ||
                script.description.contains(q, ignoreCase = true) ||
                script.tags.any { it.contains(q, ignoreCase = true) }
            catMatch && queryMatch
        }
    }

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
            Column {
                Text("Script Hub", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Authorized Luau modules & templates", color = palette.textSecondary, fontSize = 12.sp)
            }
            FilledTonalButton(
                onClick = onImportLua,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import .lua", fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search scripts, tags, or modules...", fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ScriptHubCatalog.categories) { cat ->
                FilterChip(
                    selected = cat == selectedCategory,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, fontSize = 12.sp) },
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (selectedCategory == "Favorites") "No favorite scripts yet. Tap the star icon on any script."
                    else "No scripts match your search.",
                    color = palette.textSecondary,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(filtered, key = { it.id }) { script ->
                    val isFav = script.id in state.favoriteHubIds
                    CrabbyCard(onClick = { previewScript = script }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CrabbyPillBadge(script.category)
                                Text("v${script.version}", color = palette.textSecondary, fontSize = 11.sp)
                            }
                            IconButton(
                                onClick = { onToggleFavorite(script.id) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = "Favorite",
                                    tint = if (isFav) palette.warning else palette.textSecondary
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(script.title, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(script.description, color = palette.textSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("By ${script.author} • ${script.code.lines().size} lines", color = palette.textSecondary, fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { previewScript = script },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) { Text("Preview", fontSize = 11.sp) }
                                Button(
                                    onClick = { onOpenInEditor(script) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                ) { Text("Load", fontSize = 11.sp, color = palette.background, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }

    previewScript?.let { script ->
        val highlighted = remember(script.code, palette.syntax) {
            LuauSyntaxHighlighter.highlight(script.code, palette.syntax)
        }
        AlertDialog(
            onDismissRequest = { previewScript = null },
            containerColor = palette.surface,
            title = {
                Column {
                    Text(script.title, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("${script.category} • v${script.version} • By ${script.author}", color = palette.textSecondary, fontSize = 11.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(script.description, color = palette.textSecondary, fontSize = 12.sp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 280.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.background)
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Text(text = highlighted, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(script.code))
                                onShowToast("Copied '${script.title}'")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Copy", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = {
                                val fileName = script.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') + ".luau"
                                onExportLua(fileName, script.code)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Export .lua", fontSize = 12.sp) }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onOpenInEditor(script)
                    previewScript = null
                }) { Text("Open in Editor", color = palette.background, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { previewScript = null }) { Text("Close") } }
        )
    }
}

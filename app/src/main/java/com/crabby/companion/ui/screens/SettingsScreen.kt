package com.crabby.companion.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crabby.companion.data.AnimationLevel
import com.crabby.companion.data.AppSettings
import com.crabby.companion.data.CrabbyThemeId
import com.crabby.companion.ui.CrabbyUiState
import com.crabby.companion.ui.components.CrabbyCard
import com.crabby.companion.ui.components.CrabbyMascot
import com.crabby.companion.ui.components.CrabbyPillBadge
import com.crabby.companion.ui.components.CrabbySectionHeader
import com.crabby.companion.ui.theme.LocalCrabbyPalette
import com.crabby.companion.ui.theme.paletteFor
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    state: CrabbyUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onCheckUpdates: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val palette = LocalCrabbyPalette.current
    val settings = state.settings

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Settings", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Customize appearance, editor behavior, and performance", color = palette.textSecondary, fontSize = 12.sp)
        }

        item {
            CrabbySectionHeader(title = "Dark Theme")
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CrabbyThemeId.entries.forEach { themeId ->
                    val preview = paletteFor(themeId)
                    val selected = settings.themeId == themeId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.surface,
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) palette.primary else palette.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateSettings { it.copy(themeId = themeId) } }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier.size(30.dp).clip(CircleShape).background(preview.background),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(preview.primary))
                                }
                                Column {
                                    Text(themeId.displayName, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(themeId.subtitle, color = palette.textSecondary, fontSize = 11.sp)
                                }
                            }
                            if (selected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = palette.primary)
                            }
                        }
                    }
                }
            }
        }

        item {
            CrabbySectionHeader(title = "Editor Customization")
            Spacer(Modifier.height(8.dp))
            CrabbyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Font Size", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    CrabbyPillBadge("${settings.fontSizeSp} sp")
                }
                Slider(
                    value = settings.fontSizeSp.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(fontSizeSp = v.roundToInt().coerceIn(11, 20)) } },
                    valueRange = 11f..20f,
                    steps = 8
                )
                Text(
                    text = "local crabby = Vector3.new(1, 2, 3)",
                    color = palette.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = settings.fontSizeSp.sp
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = palette.border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tab Indentation Width", color = palette.textPrimary, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 4).forEach { spaces ->
                            FilterChip(
                                selected = settings.tabWidth == spaces,
                                onClick = { onUpdateSettings { it.copy(tabWidth = spaces) } },
                                label = { Text("$spaces spaces", fontSize = 12.sp) }
                            )
                        }
                    }
                }

                SettingSwitchRow("Syntax Highlighting", "Colorize Luau keywords, strings & APIs", settings.syntaxHighlighting) { checked ->
                    onUpdateSettings { it.copy(syntaxHighlighting = checked) }
                }
                SettingSwitchRow("Line Numbers", "Show line number gutter in editor", settings.showLineNumbers) { checked ->
                    onUpdateSettings { it.copy(showLineNumbers = checked) }
                }
                SettingSwitchRow("Auto-Indentation", "Indent automatically after then/do/function", settings.autoIndent) { checked ->
                    onUpdateSettings { it.copy(autoIndent = checked) }
                }
                SettingSwitchRow("Word Wrap", "Wrap long lines instead of horizontal scroll", settings.wordWrap) { checked ->
                    onUpdateSettings { it.copy(wordWrap = checked) }
                }
            }
        }

        item {
            CrabbySectionHeader(title = "Animations & Performance")
            Spacer(Modifier.height(8.dp))
            CrabbyCard {
                Text(
                    "Reduce or disable animations for faster responsiveness on low-end Android devices.",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnimationLevel.entries.forEach { level ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdateSettings { it.copy(animationLevel = level) } }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(level.displayName, color = palette.textPrimary, fontSize = 14.sp)
                            RadioButton(selected = settings.animationLevel == level, onClick = { onUpdateSettings { it.copy(animationLevel = level) } })
                        }
                    }
                }
            }
        }

        item {
            CrabbySectionHeader(title = "App Updates")
            Spacer(Modifier.height(8.dp))
            CrabbyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CRABBY v${state.updateStatus.currentVersion}", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("${state.updateStatus.statusText} • ${state.updateStatus.lastChecked}", color = palette.textSecondary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onCheckUpdates,
                        enabled = !state.updateStatus.isChecking,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            if (state.updateStatus.isChecking) "Checking..." else "Check Now",
                            color = palette.background,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        item {
            CrabbySectionHeader(title = "About CRABBY")
            Spacer(Modifier.height(8.dp))
            CrabbyCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CrabbyMascot(size = 54.dp, animate = settings.animationLevel != AnimationLevel.OFF)
                    Column {
                        Text("CRABBY Companion", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("Version 1.0.0 • Native Kotlin & Compose", color = palette.textSecondary, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Built for authorized Roblox Luau scripting, formatting, syntax validation, and local sandbox testing. CRABBY does not perform process injection, memory modification, or security bypasses.",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onReplayOnboarding,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Replay Onboarding Tour", fontSize = 12.sp) }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalCrabbyPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = palette.textSecondary, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

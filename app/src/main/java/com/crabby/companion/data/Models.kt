package com.crabby.companion.data

import java.util.UUID

enum class AppDestination(val label: String) {
    HOME("Home"),
    EDITOR("Editor"),
    HUB("Hub"),
    DEVTOOLS("DevTools"),
    SETTINGS("Settings")
}

enum class CrabbyThemeId(
    val displayName: String,
    val subtitle: String
) {
    OBSIDIAN_VIOLET("Obsidian Violet", "Deep charcoal with muted violet accents"),
    MIDNIGHT_SLATE("Midnight Slate", "Cool dark blue-grey workspace"),
    CARBON_EMERALD("Carbon Emerald", "Minimal matte black with crisp sage accents"),
    GRAPHITE_AMBER("Graphite Amber", "Warm dark graphite with soft amber highlights")
}

enum class AnimationLevel(val displayName: String, val durationScale: Float) {
    SMOOTH("Smooth", 1.0f),
    REDUCED("Reduced", 0.4f),
    OFF("Off (Low-End Boost)", 0.0f)
}

data class AppSettings(
    val themeId: CrabbyThemeId = CrabbyThemeId.OBSIDIAN_VIOLET,
    val fontSizeSp: Int = 14,
    val tabWidth: Int = 4,
    val autoIndent: Boolean = true,
    val showLineNumbers: Boolean = true,
    val syntaxHighlighting: Boolean = true,
    val wordWrap: Boolean = false,
    val animationLevel: AnimationLevel = AnimationLevel.SMOOTH,
    val onboardingCompleted: Boolean = false
)

data class RobloxProfile(
    val username: String = "CrabbyDev",
    val displayName: String = "Crabby Developer",
    val userId: Long = 0L,
    val description: String = "Local Luau development workspace",
    val createdDate: String = "Local Profile",
    val isVerifiedApi: Boolean = false
)

data class GameShortcut(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val placeId: String,
    val category: String = "Dev Place"
)

data class ScriptDocument(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val content: String,
    val category: String = "Custom",
    val updatedAt: Long = System.currentTimeMillis()
)

data class EditorTab(
    val id: String = UUID.randomUUID().toString(),
    val scriptId: String? = null,
    val title: String,
    val content: String,
    val isDirty: Boolean = false
)

data class HubScript(
    val id: String,
    val title: String,
    val category: String,
    val author: String,
    val version: String,
    val description: String,
    val tags: List<String>,
    val code: String,
    val isCustomImported: Boolean = false
)

enum class ConsoleLevel { INFO, PRINT, WARN, ERROR, SYSTEM }

data class ConsoleEntry(
    val id: String = UUID.randomUUID().toString(),
    val level: ConsoleLevel,
    val message: String,
    val timestamp: String,
    val line: Int? = null
)

enum class DiagnosticSeverity { ERROR, WARNING }

data class DiagnosticItem(
    val line: Int,
    val column: Int,
    val severity: DiagnosticSeverity,
    val message: String,
    val code: String
)

data class DebugVariable(
    val name: String,
    val value: String,
    val typeName: String,
    val scope: String
)

data class DebugSnapshot(
    val currentLine: Int,
    val variables: List<DebugVariable>,
    val trace: List<String>,
    val isPausedAtBreakpoint: Boolean = false,
    val isFinished: Boolean = false
)

data class UpdateStatus(
    val currentVersion: String = "1.0.0",
    val latestVersion: String = "1.0.0",
    val isUpdateAvailable: Boolean = false,
    val statusText: String = "Up to date",
    val lastChecked: String = "Not checked yet",
    val isChecking: Boolean = false
)

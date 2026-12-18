package com.crabby.companion.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.crabby.companion.data.*
import com.crabby.companion.luau.LuauFormatter
import com.crabby.companion.luau.LuauSandboxEngine
import com.crabby.companion.luau.LuauSyntaxChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CrabbyUiState(
    val showSplash: Boolean = true,
    val destination: AppDestination = AppDestination.HOME,
    val settings: AppSettings = AppSettings(),
    val profile: RobloxProfile = RobloxProfile(),
    val isLookingUpProfile: Boolean = false,
    val profileError: String? = null,
    val gameShortcuts: List<GameShortcut> = emptyList(),
    val savedScripts: List<ScriptDocument> = emptyList(),
    val tabs: List<EditorTab> = emptyList(),
    val activeTabIndex: Int = 0,
    val undoStacks: Map<String, List<String>> = emptyMap(),
    val redoStacks: Map<String, List<String>> = emptyMap(),
    val hubScripts: List<HubScript> = emptyList(),
    val favoriteHubIds: Set<String> = emptySet(),
    val consoleEntries: List<ConsoleEntry> = emptyList(),
    val diagnostics: List<DiagnosticItem> = emptyList(),
    val breakpoints: Set<Int> = emptySet(),
    val debugSnapshot: DebugSnapshot? = null,
    val lastRunDurationMs: Long? = null,
    val updateStatus: UpdateStatus = UpdateStatus(),
    val toastMessage: String? = null,
    val jumpToLineRequest: Int? = null
) {
    val activeTab: EditorTab
        get() = tabs.getOrElse(activeTabIndex) {
            EditorTab(title = "main.luau", content = "")
        }
}

class CrabbyViewModel(application: Application) : AndroidViewModel(application) {

    private val store = PersistenceStore(application)
    private val sandbox = LuauSandboxEngine()

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<CrabbyUiState> = _state.asStateFlow()

    private fun loadInitialState(): CrabbyUiState {
        val settings = store.loadSettings()
        val profile = store.loadProfile()
        val shortcuts = store.loadGameShortcuts()
        val saved = store.loadSavedScripts()
        val (tabs, activeIdx) = store.loadOpenTabs()
        val customHub = store.loadCustomHubScripts()
        val favs = store.loadFavoriteIds()
        val activeContent = tabs.getOrNull(activeIdx)?.content ?: ""
        return CrabbyUiState(
            showSplash = true,
            settings = settings,
            profile = profile,
            gameShortcuts = shortcuts,
            savedScripts = saved,
            tabs = tabs,
            activeTabIndex = activeIdx,
            hubScripts = ScriptHubCatalog.builtInScripts + customHub,
            favoriteHubIds = favs,
            diagnostics = LuauSyntaxChecker.analyze(activeContent)
        )
    }

    fun dismissSplash() { _state.update { it.copy(showSplash = false) } }

    fun completeOnboarding() {
        val updated = _state.value.settings.copy(onboardingCompleted = true)
        store.saveSettings(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun replayOnboarding() {
        val updated = _state.value.settings.copy(onboardingCompleted = false)
        store.saveSettings(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun navigateTo(dest: AppDestination) { _state.update { it.copy(destination = dest) } }
    fun clearToast() { _state.update { it.copy(toastMessage = null) } }
    fun showToast(msg: String) { _state.update { it.copy(toastMessage = msg) } }
    fun clearJumpToLine() { _state.update { it.copy(jumpToLineRequest = null) } }

    fun lookupRobloxUser(username: String) {
        if (username.isBlank()) return
        _state.update { it.copy(isLookingUpProfile = true, profileError = null) }
        viewModelScope.launch {
            val res = RobloxApiClient.lookupPublicUser(username)
            res.onSuccess { profile ->
                store.saveProfile(profile)
                _state.update {
                    it.copy(
                        profile = profile,
                        isLookingUpProfile = false,
                        profileError = null,
                        toastMessage = "Linked @${profile.username}"
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(isLookingUpProfile = false, profileError = err.message ?: "Lookup failed")
                }
            }
        }
    }

    fun saveLocalProfile(username: String, displayName: String) {
        val p = RobloxProfile(
            username = username.trim().ifBlank { "CrabbyDev" },
            displayName = displayName.trim().ifBlank { "Crabby Developer" },
            userId = 0L,
            description = "Local Luau development workspace",
            createdDate = "Local Profile",
            isVerifiedApi = false
        )
        store.saveProfile(p)
        _state.update { it.copy(profile = p, profileError = null, toastMessage = "Profile updated") }
    }

    fun addGameShortcut(name: String, placeId: String, category: String) {
        val cleanName = name.trim()
        val cleanId = placeId.trim().filter { it.isDigit() }
        if (cleanName.isEmpty() || cleanId.isEmpty()) {
            showToast("Enter a valid name and numeric Place ID")
            return
        }
        val next = _state.value.gameShortcuts + GameShortcut(
            name = cleanName,
            placeId = cleanId,
            category = category.ifBlank { "Dev Place" }
        )
        store.saveGameShortcuts(next)
        _state.update { it.copy(gameShortcuts = next, toastMessage = "Added shortcut '$cleanName'") }
    }

    fun removeGameShortcut(id: String) {
        val next = _state.value.gameShortcuts.filterNot { it.id == id }
        store.saveGameShortcuts(next)
        _state.update { it.copy(gameShortcuts = next) }
    }

    fun selectTab(index: Int) {
        val tabs = _state.value.tabs
        if (index !in tabs.indices) return
        store.saveOpenTabs(tabs, index)
        _state.update {
            it.copy(activeTabIndex = index, diagnostics = LuauSyntaxChecker.analyze(tabs[index].content))
        }
    }

    fun createNewTab(title: String = "", content: String = "-- New Luau Script\nprint(\"Hello from Crabby!\")\n") {
        val s = _state.value
        val tabName = title.ifBlank { "script_${s.tabs.size + 1}.luau" }
        val newTab = EditorTab(title = tabName, content = content, isDirty = true)
        val nextTabs = s.tabs + newTab
        val nextIdx = nextTabs.lastIndex
        store.saveOpenTabs(nextTabs, nextIdx)
        _state.update {
            it.copy(
                tabs = nextTabs,
                activeTabIndex = nextIdx,
                diagnostics = LuauSyntaxChecker.analyze(content),
                destination = AppDestination.EDITOR
            )
        }
    }

    fun closeTab(index: Int) {
        val s = _state.value
        if (s.tabs.size <= 1) {
            updateActiveContent("")
            showToast("Cleared last open tab")
            return
        }
        val nextTabs = s.tabs.filterIndexed { i, _ -> i != index }
        val nextIdx = index.coerceAtMost(nextTabs.lastIndex)
        store.saveOpenTabs(nextTabs, nextIdx)
        _state.update {
            it.copy(tabs = nextTabs, activeTabIndex = nextIdx, diagnostics = LuauSyntaxChecker.analyze(nextTabs[nextIdx].content))
        }
    }

    fun renameActiveTab(newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        val s = _state.value
        val nextTabs = s.tabs.mapIndexed { idx, tab ->
            if (idx == s.activeTabIndex) tab.copy(title = clean, isDirty = true) else tab
        }
        store.saveOpenTabs(nextTabs, s.activeTabIndex)
        _state.update { it.copy(tabs = nextTabs, toastMessage = "Renamed to $clean") }
    }

    fun updateActiveContent(newContent: String, recordUndo: Boolean = true) {
        val s = _state.value
        val active = s.activeTab
        if (active.content == newContent) return

        val nextUndo = if (recordUndo) {
            val stack = (s.undoStacks[active.id] ?: emptyList()) + active.content
            s.undoStacks + (active.id to stack.takeLast(40))
        } else s.undoStacks
        val nextRedo = if (recordUndo) s.redoStacks - active.id else s.redoStacks

        val nextTabs = s.tabs.mapIndexed { idx, tab ->
            if (idx == s.activeTabIndex) tab.copy(content = newContent, isDirty = true) else tab
        }
        store.saveOpenTabs(nextTabs, s.activeTabIndex)
        _state.update {
            it.copy(
                tabs = nextTabs,
                undoStacks = nextUndo,
                redoStacks = nextRedo,
                diagnostics = LuauSyntaxChecker.analyze(newContent)
            )
        }
    }

    fun undo() {
        val s = _state.value
        val active = s.activeTab
        val stack = s.undoStacks[active.id].orEmpty()
        if (stack.isEmpty()) return
        val previous = stack.last()
        val nextUndo = s.undoStacks + (active.id to stack.dropLast(1))
        val nextRedo = s.redoStacks + (active.id to ((s.redoStacks[active.id] ?: emptyList()) + active.content).takeLast(40))
        val nextTabs = s.tabs.mapIndexed { idx, tab ->
            if (idx == s.activeTabIndex) tab.copy(content = previous, isDirty = true) else tab
        }
        store.saveOpenTabs(nextTabs, s.activeTabIndex)
        _state.update {
            it.copy(tabs = nextTabs, undoStacks = nextUndo, redoStacks = nextRedo, diagnostics = LuauSyntaxChecker.analyze(previous))
        }
    }

    fun redo() {
        val s = _state.value
        val active = s.activeTab
        val stack = s.redoStacks[active.id].orEmpty()
        if (stack.isEmpty()) return
        val restored = stack.last()
        val nextRedo = s.redoStacks + (active.id to stack.dropLast(1))
        val nextUndo = s.undoStacks + (active.id to ((s.undoStacks[active.id] ?: emptyList()) + active.content).takeLast(40))
        val nextTabs = s.tabs.mapIndexed { idx, tab ->
            if (idx == s.activeTabIndex) tab.copy(content = restored, isDirty = true) else tab
        }
        store.saveOpenTabs(nextTabs, s.activeTabIndex)
        _state.update {
            it.copy(tabs = nextTabs, undoStacks = nextUndo, redoStacks = nextRedo, diagnostics = LuauSyntaxChecker.analyze(restored))
        }
    }

    fun formatActiveScript(): String {
        val s = _state.value
        val formatted = LuauFormatter.format(s.activeTab.content, s.settings.tabWidth)
        updateActiveContent(formatted)
        showToast("Formatted Luau code")
        return formatted
    }

    fun saveActiveTabToLibrary() {
        val s = _state.value
        val active = s.activeTab
        val now = System.currentTimeMillis()
        val existingIdx = s.savedScripts.indexOfFirst { it.id == active.scriptId || it.name == active.title }
        val docId = if (existingIdx >= 0) s.savedScripts[existingIdx].id else (active.scriptId ?: UUID.randomUUID().toString())
        val updatedDoc = ScriptDocument(
            id = docId,
            name = active.title,
            content = active.content,
            category = if (existingIdx >= 0) s.savedScripts[existingIdx].category else "Custom",
            updatedAt = now
        )
        val nextSaved = if (existingIdx >= 0) {
            s.savedScripts.toMutableList().apply { set(existingIdx, updatedDoc) }
        } else {
            listOf(updatedDoc) + s.savedScripts
        }.sortedByDescending { it.updatedAt }

        val nextTabs = s.tabs.mapIndexed { idx, tab ->
            if (idx == s.activeTabIndex) tab.copy(scriptId = docId, isDirty = false) else tab
        }
        store.saveScripts(nextSaved)
        store.saveOpenTabs(nextTabs, s.activeTabIndex)
        _state.update { it.copy(savedScripts = nextSaved, tabs = nextTabs, toastMessage = "Saved '${active.title}'") }
    }

    fun openScriptInEditor(doc: ScriptDocument) {
        val s = _state.value
        val existingTabIdx = s.tabs.indexOfFirst { it.scriptId == doc.id }
        if (existingTabIdx >= 0) {
            selectTab(existingTabIdx)
            navigateTo(AppDestination.EDITOR)
            return
        }
        val newTab = EditorTab(scriptId = doc.id, title = doc.name, content = doc.content, isDirty = false)
        val nextTabs = s.tabs + newTab
        val nextIdx = nextTabs.lastIndex
        store.saveOpenTabs(nextTabs, nextIdx)
        _state.update {
            it.copy(
                tabs = nextTabs,
                activeTabIndex = nextIdx,
                diagnostics = LuauSyntaxChecker.analyze(doc.content),
                destination = AppDestination.EDITOR
            )
        }
    }

    fun deleteSavedScript(id: String) {
        val next = _state.value.savedScripts.filterNot { it.id == id }
        store.saveScripts(next)
        _state.update { it.copy(savedScripts = next, toastMessage = "Deleted script from library") }
    }

    fun toggleHubFavorite(scriptId: String) {
        val current = _state.value.favoriteHubIds
        val next = if (scriptId in current) current - scriptId else current + scriptId
        store.saveFavoriteIds(next)
        _state.update { it.copy(favoriteHubIds = next) }
    }

    fun openHubScriptInEditor(hubScript: HubScript) {
        val fileName = hubScript.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') + ".luau"
        createNewTab(title = fileName, content = hubScript.code)
        showToast("Loaded '${hubScript.title}' into Editor")
    }

    fun importLuaFile(fileName: String, content: String, alsoAddToHub: Boolean = true) {
        val safeName = fileName.ifBlank { "imported_${System.currentTimeMillis() % 10000}.luau" }
        val doc = ScriptDocument(name = safeName, content = content, category = "Imported")
        val nextSaved = listOf(doc) + _state.value.savedScripts
        store.saveScripts(nextSaved)

        var nextHub = _state.value.hubScripts
        if (alsoAddToHub) {
            val hubItem = HubScript(
                id = "custom_${doc.id}",
                title = safeName.removeSuffix(".luau").removeSuffix(".lua"),
                category = "Imported",
                author = _state.value.profile.username,
                version = "1.0",
                description = "Imported from local storage ($safeName).",
                tags = listOf("Imported", "Local"),
                code = content,
                isCustomImported = true
            )
            val customOnly = (_state.value.hubScripts.filter { it.isCustomImported }) + hubItem
            store.saveCustomHubScripts(customOnly)
            nextHub = ScriptHubCatalog.builtInScripts + customOnly
        }

        val newTab = EditorTab(scriptId = doc.id, title = safeName, content = content, isDirty = false)
        val nextTabs = _state.value.tabs + newTab
        val nextIdx = nextTabs.lastIndex
        store.saveOpenTabs(nextTabs, nextIdx)

        _state.update {
            it.copy(
                savedScripts = nextSaved,
                hubScripts = nextHub,
                tabs = nextTabs,
                activeTabIndex = nextIdx,
                diagnostics = LuauSyntaxChecker.analyze(content),
                destination = AppDestination.EDITOR,
                toastMessage = "Imported '$safeName'"
            )
        }
    }

    fun runActiveScriptInSandbox(stopAtBreakpoints: Boolean = false, switchToDevTools: Boolean = false) {
        val code = _state.value.activeTab.content
        val diags = LuauSyntaxChecker.analyze(code)
        val result = sandbox.execute(
            source = code,
            breakpoints = _state.value.breakpoints,
            stopAtFirstBreakpoint = stopAtBreakpoints
        )
        val header = ConsoleEntry(
            level = ConsoleLevel.INFO,
            message = "Running '${_state.value.activeTab.title}' in local Luau sandbox...",
            timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        )
        _state.update {
            it.copy(
                consoleEntries = (it.consoleEntries + header + result.logs).takeLast(200),
                diagnostics = diags,
                debugSnapshot = result.debugSnapshot,
                lastRunDurationMs = result.durationMs,
                destination = if (switchToDevTools) AppDestination.DEVTOOLS else it.destination,
                toastMessage = if (result.succeeded) "Executed in ${result.durationMs}ms" else "Script ended with error"
            )
        }
    }

    fun runSyntaxCheck() {
        val diags = LuauSyntaxChecker.analyze(_state.value.activeTab.content)
        val errors = diags.count { it.severity == DiagnosticSeverity.ERROR }
        val warnings = diags.count { it.severity == DiagnosticSeverity.WARNING }
        _state.update {
            it.copy(
                diagnostics = diags,
                toastMessage = if (errors == 0 && warnings == 0) "No Luau issues found"
                else "$errors error(s), $warnings warning(s)"
            )
        }
    }

    fun clearConsole() { _state.update { it.copy(consoleEntries = emptyList()) } }

    fun toggleBreakpoint(line: Int) {
        _state.update { s ->
            val next = if (line in s.breakpoints) s.breakpoints - line else s.breakpoints + line
            s.copy(breakpoints = next)
        }
    }

    fun jumpToEditorLine(line: Int) {
        _state.update {
            it.copy(destination = AppDestination.EDITOR, jumpToLineRequest = line, toastMessage = "Jumped to line $line")
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_state.value.settings)
        store.saveSettings(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun checkForUpdates() {
        _state.update { it.copy(updateStatus = it.updateStatus.copy(isChecking = true, statusText = "Checking for updates...")) }
        viewModelScope.launch {
            val status = RobloxApiClient.checkLatestRelease(_state.value.updateStatus.currentVersion)
            _state.update { it.copy(updateStatus = status, toastMessage = status.statusText) }
        }
    }
}

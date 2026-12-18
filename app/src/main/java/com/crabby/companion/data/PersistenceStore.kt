package com.crabby.companion.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class PersistenceStore(private val context: Context) {

    private val prefs = context.getSharedPreferences("crabby_prefs_v1", Context.MODE_PRIVATE)
    private val dataDir = File(context.filesDir, "crabby_store").apply { mkdirs() }

    private val scriptsFile = File(dataDir, "saved_scripts.json")
    private val tabsFile = File(dataDir, "open_tabs.json")
    private val customHubFile = File(dataDir, "custom_hub.json")
    private val shortcutsFile = File(dataDir, "game_shortcuts.json")

    fun loadSettings(): AppSettings {
        val themeName = prefs.getString("theme_id", CrabbyThemeId.OBSIDIAN_VIOLET.name)
        val animName = prefs.getString("anim_level", AnimationLevel.SMOOTH.name)
        return AppSettings(
            themeId = runCatching { CrabbyThemeId.valueOf(themeName ?: "") }
                .getOrDefault(CrabbyThemeId.OBSIDIAN_VIOLET),
            fontSizeSp = prefs.getInt("font_size", 14).coerceIn(11, 20),
            tabWidth = prefs.getInt("tab_width", 4).let { if (it == 2) 2 else 4 },
            autoIndent = prefs.getBoolean("auto_indent", true),
            showLineNumbers = prefs.getBoolean("line_numbers", true),
            syntaxHighlighting = prefs.getBoolean("syntax_highlighting", true),
            wordWrap = prefs.getBoolean("word_wrap", false),
            animationLevel = runCatching { AnimationLevel.valueOf(animName ?: "") }
                .getOrDefault(AnimationLevel.SMOOTH),
            onboardingCompleted = prefs.getBoolean("onboarding_completed", false)
        )
    }

    fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putString("theme_id", s.themeId.name)
            .putInt("font_size", s.fontSizeSp)
            .putInt("tab_width", s.tabWidth)
            .putBoolean("auto_indent", s.autoIndent)
            .putBoolean("line_numbers", s.showLineNumbers)
            .putBoolean("syntax_highlighting", s.syntaxHighlighting)
            .putBoolean("word_wrap", s.wordWrap)
            .putString("anim_level", s.animationLevel.name)
            .putBoolean("onboarding_completed", s.onboardingCompleted)
            .apply()
    }

    fun loadProfile(): RobloxProfile {
        return RobloxProfile(
            username = prefs.getString("rbx_username", "CrabbyDev") ?: "CrabbyDev",
            displayName = prefs.getString("rbx_display", "Crabby Developer") ?: "Crabby Developer",
            userId = prefs.getLong("rbx_uid", 0L),
            description = prefs.getString("rbx_desc", "Local Luau development workspace") ?: "",
            createdDate = prefs.getString("rbx_created", "Local Profile") ?: "Local Profile",
            isVerifiedApi = prefs.getBoolean("rbx_verified", false)
        )
    }

    fun saveProfile(p: RobloxProfile) {
        prefs.edit()
            .putString("rbx_username", p.username)
            .putString("rbx_display", p.displayName)
            .putLong("rbx_uid", p.userId)
            .putString("rbx_desc", p.description)
            .putString("rbx_created", p.createdDate)
            .putBoolean("rbx_verified", p.isVerifiedApi)
            .apply()
    }

    fun loadFavoriteIds(): Set<String> {
        return prefs.getStringSet("favorite_hub_ids", emptySet())?.toSet() ?: emptySet()
    }

    fun saveFavoriteIds(ids: Set<String>) {
        prefs.edit().putStringSet("favorite_hub_ids", ids).apply()
    }

    fun loadSavedScripts(): List<ScriptDocument> {
        if (!scriptsFile.exists()) return defaultStarterScripts()
        return runCatching {
            val arr = JSONArray(scriptsFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ScriptDocument(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    content = o.getString("content"),
                    category = o.optString("category", "Custom"),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }.getOrElse { defaultStarterScripts() }
    }

    fun saveScripts(scripts: List<ScriptDocument>) {
        val arr = JSONArray()
        scripts.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("content", s.content)
                put("category", s.category)
                put("updatedAt", s.updatedAt)
            })
        }
        scriptsFile.writeText(arr.toString())
    }

    fun loadOpenTabs(): Pair<List<EditorTab>, Int> {
        if (!tabsFile.exists()) {
            val starter = defaultStarterScripts().first()
            return listOf(
                EditorTab(
                    scriptId = starter.id,
                    title = starter.name,
                    content = starter.content,
                    isDirty = false
                )
            ) to 0
        }
        return runCatching {
            val root = JSONObject(tabsFile.readText())
            val activeIdx = root.optInt("activeIndex", 0)
            val arr = root.getJSONArray("tabs")
            val list = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                EditorTab(
                    id = o.getString("id"),
                    scriptId = o.optString("scriptId", "").ifBlank { null },
                    title = o.getString("title"),
                    content = o.getString("content"),
                    isDirty = o.optBoolean("isDirty", false)
                )
            }
            if (list.isEmpty()) {
                listOf(EditorTab(title = "main.luau", content = "-- New Luau Script\n")) to 0
            } else {
                list to activeIdx.coerceIn(0, list.lastIndex)
            }
        }.getOrElse {
            listOf(EditorTab(title = "main.luau", content = "-- New Luau Script\n")) to 0
        }
    }

    fun saveOpenTabs(tabs: List<EditorTab>, activeIndex: Int) {
        val arr = JSONArray()
        tabs.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("scriptId", t.scriptId ?: "")
                put("title", t.title)
                put("content", t.content)
                put("isDirty", t.isDirty)
            })
        }
        val root = JSONObject().apply {
            put("activeIndex", activeIndex)
            put("tabs", arr)
        }
        tabsFile.writeText(root.toString())
    }

    fun loadCustomHubScripts(): List<HubScript> {
        if (!customHubFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(customHubFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val tagsArr = o.optJSONArray("tags") ?: JSONArray()
                val tags = (0 until tagsArr.length()).map { tagsArr.getString(it) }
                HubScript(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    category = o.optString("category", "Imported"),
                    author = o.optString("author", "Local Import"),
                    version = o.optString("version", "1.0"),
                    description = o.optString("description", "Imported Luau script"),
                    tags = tags,
                    code = o.getString("code"),
                    isCustomImported = true
                )
            }
        }.getOrElse { emptyList() }
    }

    fun saveCustomHubScripts(scripts: List<HubScript>) {
        val arr = JSONArray()
        scripts.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("title", s.title)
                put("category", s.category)
                put("author", s.author)
                put("version", s.version)
                put("description", s.description)
                put("tags", JSONArray(s.tags))
                put("code", s.code)
            })
        }
        customHubFile.writeText(arr.toString())
    }

    fun loadGameShortcuts(): List<GameShortcut> {
        if (!shortcutsFile.exists()) return defaultGameShortcuts()
        return runCatching {
            val arr = JSONArray(shortcutsFile.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                GameShortcut(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    placeId = o.getString("placeId"),
                    category = o.optString("category", "Dev Place")
                )
            }
        }.getOrElse { defaultGameShortcuts() }
    }

    fun saveGameShortcuts(shortcuts: List<GameShortcut>) {
        val arr = JSONArray()
        shortcuts.forEach { g ->
            arr.put(JSONObject().apply {
                put("id", g.id)
                put("name", g.name)
                put("placeId", g.placeId)
                put("category", g.category)
            })
        }
        shortcutsFile.writeText(arr.toString())
    }

    private fun defaultGameShortcuts(): List<GameShortcut> = listOf(
        GameShortcut(name = "Baseplate Test", placeId = "95206881", category = "Sandbox"),
        GameShortcut(name = "Creator Hub Docs", placeId = "1818", category = "Classic"),
        GameShortcut(name = "Obby Dev Template", placeId = "606849621", category = "Testing")
    )

    private fun defaultStarterScripts(): List<ScriptDocument> = listOf(
        ScriptDocument(
            id = "starter_welcome",
            name = "welcome_sandbox.luau",
            category = "Starter",
            content = """
-- CRABBY Local Luau Sandbox Demo
-- Tap Run in Editor or DevTools to execute locally!

local workspace = game:GetService("Workspace")
local part = Instance.new("Part")
part.Name = "CrabbyPlatform"
part.Position = Vector3.new(0, 12, 0)
part.Color = Color3.fromRGB(139, 110, 255)

print("Initialized:", part.Name, "at", part.Position)

local function calculateXp(level)
    local base = 100
    return math.floor(base * (level ^ 1.5))
end

for lvl = 1, 5 do
    local needed = calculateXp(lvl)
    print("Level " .. tostring(lvl) .. " -> " .. tostring(needed) .. " XP")
end

warn("Sandbox verification complete.")
""".trimIndent()
        ),
        ScriptDocument(
            id = "starter_inventory",
            name = "inventory_module.luau",
            category = "Gameplay",
            content = """
-- Modular Inventory Helper (Authorized Dev Script)
local Inventory = {}
local items = {
    { name = "Steel Sword", qty = 1, rarity = "Rare" },
    { name = "Health Potion", qty = 5, rarity = "Common" },
    { name = "Crabby Charm", qty = 1, rarity = "Epic" }
}

local function totalCount(list)
    local total = 0
    for i, item in ipairs(list) do
        total = total + item.qty
        print(i .. ". " .. item.name .. " x" .. tostring(item.qty) .. " [" .. item.rarity .. "]")
    end
    return total
end

local sum = totalCount(items)
print("Total stacked items:", sum)
""".trimIndent()
        )
    )
}

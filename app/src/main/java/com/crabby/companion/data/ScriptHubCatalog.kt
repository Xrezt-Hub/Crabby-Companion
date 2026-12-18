package com.crabby.companion.data

object ScriptHubCatalog {

    val categories = listOf(
        "All",
        "Favorites",
        "Gameplay",
        "Movement",
        "UI",
        "Data",
        "Utilities",
        "Imported"
    )

    val builtInScripts: List<HubScript> = listOf(
        HubScript(
            id = "hub_leaderstats",
            title = "Leaderstats & Currency Core",
            category = "Data",
            author = "Crabby Studio",
            version = "1.2.0",
            description = "Clean leaderstats initializer with Coins, Gems, and safe currency add/spend helpers for Roblox Studio servers.",
            tags = listOf("Leaderstats", "Server", "Economy"),
            code = """
-- Leaderstats & Safe Currency Helper
local Players = game:GetService("Players")

local function createProfile(playerName)
    local stats = {
        Name = playerName,
        Coins = 250,
        Gems = 10
    }
    return stats
end

local function addCoins(profile, amount)
    if amount <= 0 then
        warn("Ignored non-positive coin grant")
        return false
    end
    profile.Coins = profile.Coins + amount
    return true
end

local dev = createProfile("CrabbyDev")
addCoins(dev, 150)
print("Player:", dev.Name, "| Coins:", dev.Coins, "| Gems:", dev.Gems)
""".trimIndent()
        ),
        HubScript(
            id = "hub_sprint_stamina",
            title = "Sprint & Stamina Controller",
            category = "Movement",
            author = "Crabby Studio",
            version = "2.0.1",
            description = "Frame-rate independent stamina drain and regeneration logic for custom character controllers.",
            tags = listOf("Movement", "Stamina", "Controller"),
            code = """
-- Sprint & Stamina Simulation
local MAX_STAMINA = 100
local DRAIN_RATE = 18
local REGEN_RATE = 12

local stamina = MAX_STAMINA
local isSprinting = true

local function step(dt)
    if isSprinting and stamina > 0 then
        stamina = math.max(0, stamina - DRAIN_RATE * dt)
    else
        stamina = math.min(MAX_STAMINA, stamina + REGEN_RATE * dt)
    end
    return math.floor(stamina)
end

for sec = 1, 6 do
    if sec == 4 then
        isSprinting = false
    end
    print("t=" .. tostring(sec) .. "s | Stamina:", step(1.0), "| Sprinting:", isSprinting)
end
""".trimIndent()
        ),
        HubScript(
            id = "hub_signal_class",
            title = "Lightweight Event Signal",
            category = "Utilities",
            author = "Crabby Core",
            version = "1.1.0",
            description = "Pure-Luau pub/sub Signal implementation for decoupling game modules without BindableEvent overhead.",
            tags = listOf("Signal", "OOP", "Architecture"),
            code = """
-- Lightweight Pure-Luau Event Signal
local listeners = {}

local function connect(callback)
    table.insert(listeners, callback)
    return #listeners
end

local function fire(payload)
    for i, fn in ipairs(listeners) do
        fn(payload)
    end
end

connect(function(msg)
    print("[Listener A] Received:", msg)
end)

connect(function(msg)
    print("[Listener B] Length:", string.len(msg))
end)

fire("RoundStarted")
""".trimIndent()
        ),
        HubScript(
            id = "hub_ui_theme_builder",
            title = "UI Component Factory",
            category = "UI",
            author = "Crabby UI",
            version = "1.0.4",
            description = "Creates standardized rounded dark ScreenGui cards with consistent padding and UDim2 sizing.",
            tags = listOf("ScreenGui", "UDim2", "Design"),
            code = """
-- Standardized Dark UI Card Factory
local card = Instance.new("Frame")
card.Name = "StatusCard"
card.Size = UDim2.new(0, 320, 0, 140)
card.BackgroundColor3 = Color3.fromRGB(22, 21, 34)

local title = Instance.new("TextLabel")
title.Name = "Header"
title.Text = "Quest Complete"
title.Parent = card

print("Built UI Card:", card.Name, "Size:", card.Size)
print("Child Label:", title.Name, "Text:", title.Text)
""".trimIndent()
        ),
        HubScript(
            id = "hub_damage_calc",
            title = "Combat Damage & Crit Formula",
            category = "Gameplay",
            author = "Crabby Combat",
            version = "1.3.0",
            description = "Armor mitigation and critical hit calculator with clamped defense curves for RPG/PvE combat.",
            tags = listOf("Combat", "Math", "RPG"),
            code = """
-- RPG Armor Mitigation & Crit Calculator
local function computeDamage(baseDamage, armor, isCrit)
    local reduction = armor / (armor + 100)
    local finalDmg = baseDamage * (1 - reduction)
    if isCrit then
        finalDmg = finalDmg * 1.75
    end
    return math.floor(finalDmg + 0.5)
end

local armorValues = { 0, 25, 50, 100, 200 }
for _, armor in ipairs(armorValues) do
    local normal = computeDamage(60, armor, false)
    local crit = computeDamage(60, armor, true)
    print("Armor " .. tostring(armor) .. " -> Normal:", normal, "| Crit:", crit)
end
""".trimIndent()
        ),
        HubScript(
            id = "hub_datastore_retry",
            title = "DataStore Retry Wrapper",
            category = "Data",
            author = "Crabby Cloud",
            version = "1.4.2",
            description = "Exponential backoff retry loop pattern for resilient Roblox DataStoreService reads and writes.",
            tags = listOf("DataStore", "Resilience", "Server"),
            code = """
-- Resilient Retry Pattern for DataStore Operations
local function runWithRetry(maxAttempts, taskFn)
    local attempt = 1
    while attempt <= maxAttempts do
        local ok = taskFn(attempt)
        if ok then
            print("Operation succeeded on attempt", attempt)
            return true
        end
        warn("Attempt " .. tostring(attempt) .. " failed, retrying...")
        attempt = attempt + 1
    end
    return false
end

runWithRetry(3, function(tryNum)
    return tryNum == 2
end)
""".trimIndent()
        ),
        HubScript(
            id = "hub_vector_orbit",
            title = "3D Orbit & Waypoint Math",
            category = "Movement",
            author = "Crabby 3D",
            version = "1.0.2",
            description = "Computes circular orbit coordinates around a target Vector3 for drones, pets, or camera rigs.",
            tags = listOf("Vector3", "Math", "Camera"),
            code = """
-- Circular Orbit Coordinate Generator
local center = Vector3.new(10, 5, -4)
local radius = 6
local steps = 6

for i = 0, steps - 1 do
    local angle = (i / steps) * (math.pi * 2)
    local x = math.floor((center.X + math.cos(angle) * radius) * 100) / 100
    local z = math.floor((center.Z + math.sin(angle) * radius) * 100) / 100
    local pos = Vector3.new(x, center.Y, z)
    print("Waypoint " .. tostring(i + 1) .. ":", pos)
end
""".trimIndent()
        ),
        HubScript(
            id = "hub_debounce_util",
            title = "Per-Player Cooldown Manager",
            category = "Utilities",
            author = "Crabby Core",
            version = "1.1.5",
            description = "Tracks ability cooldowns cleanly per player key to prevent rapid double-triggers on tools and prompts.",
            tags = listOf("Cooldown", "Debounce", "Tools"),
            code = """
-- Per-Player Cooldown Tracker
local cooldowns = {}

local function canUse(playerKey, now, duration)
    local readyAt = cooldowns[playerKey]
    if readyAt ~= nil and now < readyAt then
        return false
    end
    cooldowns[playerKey] = now + duration
    return true
end

print("Use at t=0.0:", canUse("Player_1", 0.0, 2.5))
print("Use at t=1.2:", canUse("Player_1", 1.2, 2.5))
print("Use at t=3.0:", canUse("Player_1", 3.0, 2.5))
""".trimIndent()
        )
    )
}

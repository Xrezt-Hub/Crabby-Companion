package com.crabby.companion.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object RobloxApiClient {

    suspend fun lookupPublicUser(username: String): Result<RobloxProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = username.trim()
            require(cleanName.isNotEmpty()) { "Username cannot be empty." }

            val lookupUrl = URL("https://users.roblox.com/v1/usernames/users")
            val conn = (lookupUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 7000
                readTimeout = 7000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }

            val payload = JSONObject().apply {
                put("usernames", JSONArray().put(cleanName))
                put("excludeBannedUsers", false)
            }.toString()

            OutputStreamWriter(conn.outputStream).use { it.write(payload) }

            val code = conn.responseCode
            val body = BufferedReader(
                InputStreamReader(if (code in 200..299) conn.inputStream else conn.errorStream)
            ).use { it.readText() }
            conn.disconnect()

            if (code !in 200..299) {
                throw IllegalStateException("Roblox API returned HTTP $code")
            }

            val data = JSONObject(body).optJSONArray("data")
            if (data == null || data.length() == 0) {
                throw IllegalArgumentException("Roblox user '$cleanName' not found.")
            }

            val first = data.getJSONObject(0)
            val userId = first.getLong("id")
            val resolvedName = first.optString("name", cleanName)
            val displayName = first.optString("displayName", resolvedName)

            var desc = "Verified Roblox public profile"
            var created = "Public Account"
            runCatching {
                val detailUrl = URL("https://users.roblox.com/v1/users/$userId")
                val dConn = (detailUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                }
                if (dConn.responseCode in 200..299) {
                    val dBody = BufferedReader(InputStreamReader(dConn.inputStream)).use { it.readText() }
                    val dJson = JSONObject(dBody)
                    desc = dJson.optString("description", "").ifBlank { "No bio set on Roblox." }
                    created = dJson.optString("created", "").take(10).ifBlank { "Public Account" }
                }
                dConn.disconnect()
            }

            RobloxProfile(
                username = resolvedName,
                displayName = displayName,
                userId = userId,
                description = desc,
                createdDate = created,
                isVerifiedApi = true
            )
        }
    }

    suspend fun checkLatestRelease(currentVersion: String): UpdateStatus = withContext(Dispatchers.IO) {
        val timestamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date())
        runCatching {
            val url = URL("https://api.github.com/repos/Xrezt-Hub/Crabby-Companion/releases/latest")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            val code = conn.responseCode
            if (code == 200) {
                val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                conn.disconnect()
                val tag = JSONObject(body).optString("tag_name", currentVersion).removePrefix("v")
                val newer = tag != currentVersion
                UpdateStatus(
                    currentVersion = currentVersion,
                    latestVersion = tag,
                    isUpdateAvailable = newer,
                    statusText = if (newer) "Update v$tag available" else "You are on the latest version",
                    lastChecked = "Checked at $timestamp",
                    isChecking = false
                )
            } else {
                conn.disconnect()
                UpdateStatus(
                    currentVersion = currentVersion,
                    latestVersion = currentVersion,
                    isUpdateAvailable = false,
                    statusText = "Up to date (v$currentVersion)",
                    lastChecked = "Checked at $timestamp",
                    isChecking = false
                )
            }
        }.getOrElse {
            UpdateStatus(
                currentVersion = currentVersion,
                latestVersion = currentVersion,
                isUpdateAvailable = false,
                statusText = "Offline — running v$currentVersion",
                lastChecked = "Checked at $timestamp",
                isChecking = false
            )
        }
    }
}

package com.example.data

import com.example.BuildConfig

/**
 * Central Supabase configuration for the P5 app.
 *
 * Reads values from root `supabase_config.properties` first (when filled in),
 * and falls back seamlessly to `BuildConfig.SUPABASE_API_KEY` (from `.env` / Secrets panel)
 * so the app works across AI Studio, GitHub Actions, and local builds.
 */
object SupabaseConfig {
    private const val DEFAULT_REST_URL = "https://irkrslcudmhrromujtpr.supabase.co/rest/v1/"
    private const val DEFAULT_STORAGE_URL = "https://irkrslcudmhrromujtpr.supabase.co/storage/v1"
    private const val DEFAULT_STORAGE_BUCKET = "p5-media"

    private fun isPlaceholder(value: String): Boolean {
        val trimmed = value.trim()
        return trimmed.isEmpty() ||
            trimmed.startsWith("YOUR_", ignoreCase = true) ||
            trimmed.startsWith("PASTE_", ignoreCase = true) ||
            trimmed.equals("REPLACE_ME", ignoreCase = true)
    }

    val REST_URL: String
        get() {
            val fromFile = BuildConfig.SUPABASE_FILE_REST_URL.trim().trimEnd('/')
            val chosen = if (fromFile.startsWith("https://") || fromFile.startsWith("http://")) {
                if (fromFile.contains("/rest/v1")) fromFile else "$fromFile/rest/v1"
            } else {
                DEFAULT_REST_URL.trimEnd('/')
            }
            return "$chosen/"
        }

    val STORAGE_URL: String
        get() {
            val fromFile = BuildConfig.SUPABASE_FILE_STORAGE_URL.trim().trimEnd('/')
            return if (fromFile.startsWith("https://") || fromFile.startsWith("http://")) {
                if (fromFile.contains("/storage/v1")) fromFile else "$fromFile/storage/v1"
            } else {
                DEFAULT_STORAGE_URL
            }
        }

    val STORAGE_BUCKET: String
        get() {
            val fromFile = BuildConfig.SUPABASE_FILE_STORAGE_BUCKET.trim()
            return fromFile.ifBlank { DEFAULT_STORAGE_BUCKET }
        }

    val REALTIME_WS_URL: String
        get() {
            val base = REST_URL
                .replaceFirst("https://", "wss://")
                .replaceFirst("http://", "ws://")
                .substringBefore("/rest/v1")
                .trimEnd('/')
            return "$base/realtime/v1/websocket?apikey=$apiKey&vsn=1.0.0"
        }

    val apiKey: String
        get() {
            val fromFile = BuildConfig.SUPABASE_FILE_API_KEY.trim().trim('"', '\'')
            if (!isPlaceholder(fromFile)) return fromFile
            return BuildConfig.SUPABASE_API_KEY.trim().trim('"', '\'')
        }

    val isConfigured: Boolean
        get() = REST_URL.startsWith("https://") && !isPlaceholder(apiKey)
}

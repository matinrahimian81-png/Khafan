package com.example.data

import com.example.BuildConfig

/**
 * Central Supabase configuration for the P5 app.
 *
 * Public, non-secret project values (REST URL, Storage URL, bucket name) live here
 * alongside the app's source files so every build target shares the same config.
 *
 * The API key is NOT hardcoded in source control for security. Instead, it is read
 * from BuildConfig.SUPABASE_API_KEY, which the Secrets Gradle Plugin populates from:
 *   - AI Studio: Secrets panel (auto-injected into .env)
 *   - GitHub Actions: Repository Secret `SUPABASE_API_KEY` (written to .env at build time)
 *   - Local builds: gitignored `.env` file at the project root (see `.env.example`)
 */
object SupabaseConfig {
    private const val PLACEHOLDER_KEY = "YOUR_SUPABASE_PUBLISHABLE_KEY"

    const val REST_URL = "https://irkrslcudmhrromujtpr.supabase.co/rest/v1/"
    const val STORAGE_URL = "https://irkrslcudmhrromujtpr.supabase.co/storage/v1"
    const val STORAGE_BUCKET = "p5-media"

    val apiKey: String
        get() = BuildConfig.SUPABASE_API_KEY.trim().trim('"', '\'')

    val isConfigured: Boolean
        get() = REST_URL.startsWith("https://") &&
            apiKey.isNotBlank() &&
            apiKey != PLACEHOLDER_KEY &&
            !apiKey.startsWith("YOUR_")
}

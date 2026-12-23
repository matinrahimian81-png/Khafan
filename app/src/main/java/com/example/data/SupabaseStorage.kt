package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface StorageUploadResult {
    data class Success(val publicUrl: String) : StorageUploadResult
    data class Error(val message: String) : StorageUploadResult
}

object SupabaseStorage {
    const val BUCKET_NAME = "p5-media"
    private const val MAX_DIMENSION_PX = 1280
    private const val MAX_FILE_BYTES = 5 * 1024 * 1024 // 5 MB
    private val JPEG_MEDIA_TYPE = "image/jpeg".toMediaType()

    private val uploadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Derives the Supabase Storage REST base URL from SUPABASE_REST_URL.
     * e.g. https://<ref>.supabase.co/rest/v1/ -> https://<ref>.supabase.co/storage/v1
     */
    private fun storageBaseUrl(): String {
        val rest = SupabaseClient.baseUrl.trimEnd('/')
        return if (rest.endsWith("/rest/v1")) {
            rest.removeSuffix("/rest/v1") + "/storage/v1"
        } else {
            "$rest/storage/v1"
        }
    }

    fun isValidImageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    suspend fun uploadImage(
        context: Context,
        uri: Uri,
        folder: String
    ): StorageUploadResult = withContext(Dispatchers.IO) {
        if (!SupabaseClient.isConfigured) {
            return@withContext StorageUploadResult.Error(
                "کلید SUPABASE_API_KEY در پنل Secrets تنظیم نشده است."
            )
        }

        val safeFolder = folder.lowercase().filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { "media" }

        try {
            val jpegBytes = compressImageToJpeg(context, uri)
                ?: return@withContext StorageUploadResult.Error("فایل تصویر معتبر نیست یا قابل خواندن نبود.")

            if (jpegBytes.size > MAX_FILE_BYTES) {
                return@withContext StorageUploadResult.Error("حجم تصویر بیشتر از ۵ مگابایت است.")
            }

            val objectPath = "$safeFolder/${safeFolder}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
            val base = storageBaseUrl()
            val uploadUrl = "$base/object/$BUCKET_NAME/$objectPath"
            val apiKey = SupabaseClient.apiKey

            val requestBuilder = Request.Builder()
                .url(uploadUrl)
                .header("apikey", apiKey)
                .header("x-upsert", "true")
                .header("Cache-Control", "max-age=3600")
                .post(jpegBytes.toRequestBody(JPEG_MEDIA_TYPE))

            if (apiKey.startsWith("eyJ")) {
                requestBuilder.header("Authorization", "Bearer $apiKey")
            }

            uploadClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val friendly = when (response.code) {
                        400, 404 -> "سطل ذخیره‌سازی p5-media یافت نشد. کد SQL مربوط به Storage را در Supabase اجرا کنید."
                        401, 403 -> "دسترسی آپلود در Storage مجاز نیست. سیاست‌های RLS سطل p5-media را بررسی کنید."
                        413 -> "حجم فایل تصویر بیش از حد مجاز است."
                        else -> "خطای سرور هنگام آپلود تصویر (کد ${response.code})"
                    }
                    return@withContext StorageUploadResult.Error(friendly)
                }
            }

            val publicUrl = "$base/object/public/$BUCKET_NAME/$objectPath"
            StorageUploadResult.Success(publicUrl)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            val friendly = when {
                msg.contains("Unable to resolve host") -> "اتصال اینترنت برقرار نیست."
                else -> "خطا در آپلود تصویر: ${msg.take(60).ifBlank { "خطای شبکه" }}"
            }
            StorageUploadResult.Error(friendly)
        }
    }

    suspend fun deleteImageByUrl(publicUrl: String?) = withContext(Dispatchers.IO) {
        if (!SupabaseClient.isConfigured || publicUrl.isNullOrBlank()) return@withContext
        val marker = "/object/public/$BUCKET_NAME/"
        val idx = publicUrl.indexOf(marker)
        if (idx == -1) return@withContext
        val rawPath = publicUrl.substring(idx + marker.length).substringBefore('?').trim('/')
        if (rawPath.isBlank() || rawPath.contains("..")) return@withContext

        try {
            val apiKey = SupabaseClient.apiKey
            val deleteUrl = "${storageBaseUrl()}/object/$BUCKET_NAME/$rawPath"
            val requestBuilder = Request.Builder()
                .url(deleteUrl)
                .header("apikey", apiKey)
                .delete()

            if (apiKey.startsWith("eyJ")) {
                requestBuilder.header("Authorization", "Bearer $apiKey")
            }

            uploadClient.newCall(requestBuilder.build()).execute().close()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            // Best-effort cleanup only
        }
    }

    private fun compressImageToJpeg(context: Context, uri: Uri): ByteArray? {
        val resolver = context.contentResolver

        // First pass: inspect bounds only to prevent OOM on large camera photos
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > MAX_DIMENSION_PX * 2 ||
            bounds.outHeight / sampleSize > MAX_DIMENSION_PX * 2
        ) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val maxSide = maxOf(decoded.width, decoded.height)
        val scaled = if (maxSide > MAX_DIMENSION_PX) {
            val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        return try {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        } finally {
            scaled.recycle()
        }
    }
}

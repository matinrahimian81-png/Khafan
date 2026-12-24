package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface StorageUploadResult {
    data class Success(val publicUrl: String) : StorageUploadResult
    data class Error(val message: String) : StorageUploadResult
}

object SupabaseStorage {
    val BUCKET_NAME: String
        get() = SupabaseConfig.STORAGE_BUCKET
    private const val MAX_DIMENSION_PX = 1280
    private const val MAX_FILE_BYTES = 5 * 1024 * 1024 // 5 MB

    private val uploadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    private data class PreparedImage(
        val bytes: ByteArray,
        val mimeType: String,
        val extension: String
    )

    private fun storageBaseUrl(): String = SupabaseConfig.STORAGE_URL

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
                "کلید Supabase تنظیم نشده است."
            )
        }

        val safeFolder = folder.lowercase().filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { "media" }

        try {
            val prepared = prepareImageForUpload(context, uri)
                ?: return@withContext StorageUploadResult.Error(
                    "فایل انتخاب‌شده قابل خواندن نبود. لطفاً یک تصویر JPG، PNG یا WebP انتخاب کنید."
                )

            if (prepared.bytes.size > MAX_FILE_BYTES) {
                return@withContext StorageUploadResult.Error("حجم تصویر بیشتر از ۵ مگابایت است.")
            }

            val objectPath = "$safeFolder/${safeFolder}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.${prepared.extension}"
            val base = storageBaseUrl()
            val uploadUrl = "$base/object/$BUCKET_NAME/$objectPath"
            val apiKey = SupabaseClient.apiKey
            val mediaType = prepared.mimeType.toMediaType()

            val requestBuilder = Request.Builder()
                .url(uploadUrl)
                .header("apikey", apiKey)
                .header("Content-Type", prepared.mimeType)
                .header("x-upsert", "true")
                .header("Cache-Control", "max-age=3600")
                .post(prepared.bytes.toRequestBody(mediaType))

            if (apiKey.startsWith("eyJ")) {
                requestBuilder.header("Authorization", "Bearer $apiKey")
            }

            uploadClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val rawBody = try {
                        response.body?.string().orEmpty()
                    } catch (_: Exception) {
                        ""
                    }
                    val serverDetail = extractServerError(rawBody)
                    val friendly = when (response.code) {
                        400 -> when {
                            rawBody.contains("mime", ignoreCase = true) ->
                                "فرمت تصویر توسط سطل $BUCKET_NAME پشتیبانی نمی‌شود. (${serverDetail.ifBlank { prepared.mimeType }})"
                            rawBody.contains("Bucket not found", ignoreCase = true) ->
                                "سطل ذخیره‌سازی $BUCKET_NAME یافت نشد. فایل supabase_schema.sql را در Supabase اجرا کنید."
                            else -> "درخواست آپلود نامعتبر بود: ${serverDetail.ifBlank { "کد ۴۰۰" }}"
                        }
                        404 -> "سطل ذخیره‌سازی $BUCKET_NAME یافت نشد. فایل supabase_schema.sql را در Supabase اجرا کنید."
                        401, 403 -> "دسترسی آپلود در Storage مجاز نیست (${serverDetail.ifBlank { "کد ${response.code}" }}). سیاست‌های RLS سطل $BUCKET_NAME را بررسی کنید."
                        413 -> "حجم فایل تصویر بیش از حد مجاز است."
                        415 -> "فرمت تصویر پشتیبانی نمی‌شود (${prepared.mimeType})."
                        else -> "خطای سرور هنگام آپلود تصویر (کد ${response.code})${if (serverDetail.isNotBlank()) ": $serverDetail" else ""}"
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
                else -> "خطا در آپلود تصویر: ${msg.take(80).ifBlank { "خطای شبکه" }}"
            }
            StorageUploadResult.Error(friendly)
        }
    }

    private fun extractServerError(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return try {
            val json = JSONObject(rawBody)
            listOf("message", "error", "msg")
                .firstNotNullOfOrNull { key ->
                    val v = json.optString(key).trim()
                    if (v.isNotEmpty() && v != "null") v else null
                }
                .orEmpty()
                .take(100)
        } catch (_: Exception) {
            rawBody.trim().take(100)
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

    /**
     * Reads any Android Photo Picker URI safely (including HEIC, HEIF, AVIF, WebP, PNG, JPEG)
     * and converts it into a compressed JPEG ready for Supabase Storage.
     */
    private fun prepareImageForUpload(context: Context, uri: Uri): PreparedImage? {
        val resolver = context.contentResolver

        // Attempt 1: ImageDecoder on API 28+ (handles HEIC/HEIF/AVIF/WebP + EXIF rotation reliably)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val source = ImageDecoder.createSource(resolver, uri)
                val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val maxSide = maxOf(w, h)
                    if (maxSide > MAX_DIMENSION_PX) {
                        val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                        val targetW = (w * ratio).toInt().coerceAtLeast(1)
                        val targetH = (h * ratio).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                }
                val bytes = encodeBitmapToJpeg(decoded)
                if (bytes != null && bytes.isNotEmpty()) {
                    return PreparedImage(bytes = bytes, mimeType = "image/jpeg", extension = "jpg")
                }
            } catch (_: Exception) {
                // Fall through to single-pass BitmapFactory decoding below
            }
        }

        // Attempt 2: Read URI stream ONCE into memory (safe for single-pass Photo Picker streams)
        val rawBytes = try {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
            null
        } ?: return null

        if (rawBytes.isEmpty()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            var sampleSize = 1
            while (
                bounds.outWidth / sampleSize > MAX_DIMENSION_PX * 2 ||
                bounds.outHeight / sampleSize > MAX_DIMENSION_PX * 2
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            if (decoded != null) {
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
                val jpegBytes = encodeBitmapToJpeg(scaled)
                if (jpegBytes != null && jpegBytes.isNotEmpty()) {
                    return PreparedImage(bytes = jpegBytes, mimeType = "image/jpeg", extension = "jpg")
                }
            }
        }

        // Attempt 3: Detect image magic bytes or resolver MIME and upload original supported image
        val detected = detectSupportedMime(rawBytes, resolver.getType(uri))
        if (detected != null && rawBytes.size <= MAX_FILE_BYTES) {
            val ext = when (detected) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            return PreparedImage(bytes = rawBytes, mimeType = detected, extension = ext)
        }

        return null
    }

    private fun encodeBitmapToJpeg(bitmap: Bitmap): ByteArray? {
        return try {
            val out = ByteArrayOutputStream()
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            if (ok) out.toByteArray() else null
        } catch (_: Exception) {
            null
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    private fun detectSupportedMime(bytes: ByteArray, resolverMime: String?): String? {
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) return "image/jpeg"

        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) return "image/png"

        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) return "image/webp"

        return when (resolverMime?.lowercase()) {
            "image/jpeg", "image/jpg" -> "image/jpeg"
            "image/png" -> "image/png"
            "image/webp" -> "image/webp"
            else -> null
        }
    }
}

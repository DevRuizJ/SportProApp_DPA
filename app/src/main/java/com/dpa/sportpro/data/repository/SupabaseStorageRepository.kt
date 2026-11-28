package com.dpa.sportpro.data.repository

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

interface SupabaseStorageRepository {
    suspend fun uploadImage(context: Context, imageUri: Uri, fileName: String): String?
    suspend fun uploadImageBytes(imageBytes: ByteArray, fileName: String, mimeType: String): String?
    suspend fun verifyImageExists(fileName: String): Boolean
}

class SupabaseStorageRepositoryImpl(
    private val supabaseUrl: String = SUPABASE_URL,
    private val anonKey: String = SUPABASE_ANON_KEY,
    private val bucketName: String = BUCKET_NAME
) : SupabaseStorageRepository {

    private val httpClient = OkHttpClient()

    override suspend fun uploadImage(
        context: Context,
        imageUri: Uri,
        fileName: String
    ): String? = withContext(Dispatchers.IO) {
        val imageBytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
            ?: return@withContext null
        val mimeType = context.contentResolver.getType(imageUri) ?: "image/jpeg"
        uploadImageBytes(imageBytes, fileName, mimeType)
    }

    override suspend fun uploadImageBytes(
        imageBytes: ByteArray,
        fileName: String,
        mimeType: String
    ): String? = withContext(Dispatchers.IO) {
        require(fileName.isNotBlank()) { "El nombre del archivo no puede estar vacio." }

        val encodedFileName = encodePathSegment(fileName)
        val uploadUrl = "$supabaseUrl/storage/v1/object/$bucketName/$encodedFileName"
        
        val requestBuilder = Request.Builder()
            .url(uploadUrl)
            .post(imageBytes.toRequestBody(mimeType.toMediaType()))
            .addHeader("apikey", anonKey)
            .addHeader("x-upsert", "true")

        if (anonKey.startsWith("eyJ")) {
            requestBuilder.addHeader("Authorization", "Bearer $anonKey")
        }

        val request = requestBuilder.build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val detail = response.body?.string().orEmpty()
                throw IOException("Supabase rechazo la subida (HTTP ${response.code}): $detail")
            }
            "$supabaseUrl/storage/v1/object/public/$bucketName/$encodedFileName"
        }
    }

    override suspend fun verifyImageExists(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val publicUrl = "$supabaseUrl/storage/v1/object/public/$bucketName/${encodePathSegment(fileName)}"
        val requestBuilder = Request.Builder()
            .url(publicUrl)
            .head()
            .addHeader("apikey", anonKey)

        if (anonKey.startsWith("eyJ")) {
            requestBuilder.addHeader("Authorization", "Bearer $anonKey")
        }

        val request = requestBuilder.build()

        httpClient.newCall(request).execute().use { response -> response.isSuccessful }
    }

    private fun encodePathSegment(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    companion object {
        const val SUPABASE_URL = "https://hlbqygympxnckahjnqkp.supabase.co"
        const val SUPABASE_ANON_KEY = "sb_publishable_fCdTtZB6jRDxU3T-ZQ9xBA_1iB-Hkou"
        const val BUCKET_NAME = "SportProIMG"
    }
}

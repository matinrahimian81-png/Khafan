package com.example.data

import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object SupabaseClient {
    val baseUrl: String
        get() = SupabaseConfig.REST_URL

    val apiKey: String
        get() = SupabaseConfig.apiKey

    val isConfigured: Boolean
        get() = SupabaseConfig.isConfigured

    val api: SupabaseApi? by lazy {
        if (!isConfigured) return@lazy null

        val authInterceptor = Interceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder()
                .header("apikey", apiKey)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")

            // Legacy anon JWT keys (eyJ...) also pass Authorization: Bearer;
            // modern sb_publishable_... keys use the apikey header directly.
            if (apiKey.startsWith("eyJ")) {
                builder.header("Authorization", "Bearer $apiKey")
            }

            chain.proceed(builder.build())
        }

        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
            redactHeader("apikey")
            redactHeader("Authorization")
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()

        val moshi = Moshi.Builder()
            .add(KotlinJsonAdapterFactory())
            .build()

        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(SupabaseApi::class.java)
    }
}

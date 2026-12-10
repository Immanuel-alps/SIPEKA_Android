package com.example.sipeka.data.api

import com.example.sipeka.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Pertemuan 13 – satu Retrofit untuk semua tabel Supabase.
 *
 * Setiap request otomatis diberi header:
 * - apikey          : publishable key Supabase
 * - Accept-Profile  : schema "sipeka" (untuk GET)
 * - Content-Profile : schema "sipeka" (untuk POST / PATCH / DELETE)
 *
 * Sumber: modul Pertemuan 12 (Supabase & Retrofit), https://supabase.com/docs/guides/api
 */
object SupabaseClient {

    private const val SCHEMA = "sipeka"
    private val BASE_URL = BuildConfig.SUPABASE_URL.trimEnd('/') + "/rest/v1/"

    private val headerSupabase = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header("apikey", BuildConfig.SUPABASE_KEY)
            .header("Accept-Profile", SCHEMA)
            .header("Content-Profile", SCHEMA)
            .build()
        chain.proceed(request)
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(OkHttpClient.Builder().addInterceptor(headerSupabase).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val userApi: UserApiService by lazy { retrofit.create(UserApiService::class.java) }
    val pemanenApi: PemanenApiService by lazy { retrofit.create(PemanenApiService::class.java) }
    val panenApi: PanenApiService by lazy { retrofit.create(PanenApiService::class.java) }

    /** Filter PostgREST: id=eq.5 → "data dengan id sama dengan 5" */
    fun eq(nilai: Any): String = "eq.$nilai"
}

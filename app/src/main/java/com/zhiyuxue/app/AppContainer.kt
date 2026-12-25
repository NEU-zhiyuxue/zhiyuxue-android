package com.zhiyuxue.app

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.zhiyuxue.app.data.jw.JwTextLineAdapter
import com.zhiyuxue.app.data.local.AppDatabase
import com.zhiyuxue.app.data.prefs.AppPreferences
import com.zhiyuxue.app.data.remote.AdminApi
import com.zhiyuxue.app.data.remote.BlogApi
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.HomeRepository
import com.zhiyuxue.app.data.repo.JwScheduleRepository
import com.zhiyuxue.app.data.repo.MailRepository
import com.zhiyuxue.app.data.repo.ScheduleRepository
import com.zhiyuxue.app.data.repo.StatsRepository
import com.zhiyuxue.app.data.repo.TimerRepository
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val prefs = AppPreferences(context.applicationContext)
    private val db = AppDatabase.create(context.applicationContext)

    private val moshi: Moshi = Moshi.Builder()
        .add(JwTextLineAdapter())
        .add(KotlinJsonAdapterFactory())
        .build()

    private val authInterceptor = Interceptor { chain ->
        val token = prefs.tokenBlocking()
        val req = if (token.isNotBlank()) {
            chain.request().newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            chain.request()
        }
        chain.proceed(req)
    }

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(authInterceptor)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
                )
            }
        }
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(prefs.baseUrl.ensureSlash().toHttpUrl())
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val blogApi: BlogApi = retrofit.create(BlogApi::class.java)
    val adminApi: AdminApi = retrofit.create(AdminApi::class.java)

    val homeRepository by lazy { HomeRepository(blogApi, adminApi) }
    val authRepository by lazy { AuthRepository(adminApi, prefs) }
    val statsRepository by lazy { StatsRepository(adminApi) }
    val mailRepository by lazy { MailRepository(adminApi) }
    val scheduleRepository by lazy {
        ScheduleRepository(context.applicationContext, db.scheduleDao(), adminApi, authRepository)
    }
    val timerRepository by lazy {
        TimerRepository(context.applicationContext, db.timerSessionDao(), adminApi, authRepository)
    }
    val jwScheduleRepository by lazy {
        JwScheduleRepository(context.applicationContext, prefs, moshi, adminApi, authRepository)
    }

    private fun String.ensureSlash(): String = if (endsWith("/")) this else "$this/"
}

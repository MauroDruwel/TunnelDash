package be.maurodruwel.tunneldash.data.api

import android.util.Log
import be.maurodruwel.tunneldash.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

object ApiClient {

    private const val TAG = "CloudflareAPI"

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        Log.d(TAG, message)
    }.apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BODY
        } else {
            HttpLoggingInterceptor.Level.BASIC
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .addInterceptor { chain ->
            val request = chain.request()
            Log.d(TAG, "➡️ Request: ${request.method} ${request.url}")
            val response = chain.proceed(request)
            Log.d(TAG, "⬅️ Response: ${response.code} from ${request.url}")
            response
        }
        .build()

    private val cloudflareRetrofit = Retrofit.Builder()
        .baseUrl("https://api.cloudflare.com/client/v4/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val githubRetrofit = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val cloudflareApi: CloudflareApi = cloudflareRetrofit.create(CloudflareApi::class.java)
    val githubApi: GitHubApi = githubRetrofit.create(GitHubApi::class.java)

}
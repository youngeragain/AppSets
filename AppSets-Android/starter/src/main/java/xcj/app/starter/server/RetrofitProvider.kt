package xcj.app.starter.server

import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.foundation.Provider
import java.util.concurrent.TimeUnit

object RetrofitProvider {
    private const val TAG = "RetrofitProvider"
    private val retrofitMap: LinkedHashMap<String, retrofit2.Retrofit> =
        LinkedHashMap(2, 0.75f, true)

    /**
     * Retrofit creation is cheap; the OkHttp/SSL stack is not. Defer building
     * the actual client until the first network call, which happens on an IO
     * dispatcher in the repositories.
     */
    private class LazyCallFactory(
        private val clientProvider: Provider<OkHttpClient>,
    ) : Call.Factory {
        private val client by lazy { clientProvider.provide() }

        override fun newCall(request: Request): Call {
            return client.newCall(request)
        }
    }

    private val mRetrofitBuilder: retrofit2.Retrofit.Builder
        get() = makeRetrofitBuilder()

    val defaultOkHttpClient: OkHttpClient
        get() = defaultOkHttpClientBuilder().build()

    private fun makeRetrofitBuilder(): retrofit2.Retrofit.Builder {
        PurpleLogger.current.d(TAG, "makeRetrofitBuilder")
        return retrofit2.Retrofit.Builder()
            .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
    }

    fun defaultOkHttpClientBuilder(): OkHttpClient.Builder {
        PurpleLogger.current.d(TAG, "defaultOkHttpClientBuilder")
        return OkHttpClient.Builder().apply {
            if (PurpleLogger.current.enable) {
                val loggingInterceptor = okhttp3.logging.HttpLoggingInterceptor().apply {
                    level = okhttp3.logging.HttpLoggingInterceptor.Level.BODY
                }
                addInterceptor(loggingInterceptor)
            }
            callTimeout(20, TimeUnit.SECONDS)
            connectTimeout(20, TimeUnit.SECONDS)
            readTimeout(20, TimeUnit.SECONDS)
            writeTimeout(600, TimeUnit.SECONDS)
            retryOnConnectionFailure(true)
            fastFallback(true)
        }
    }

    @Synchronized
    fun release() {
        retrofitMap.clear()
    }

    @Synchronized
    fun <T> getService(
        baseUrl: String,
        clazz: Class<T>,
        okHttpClientProvider: Provider<OkHttpClient>?,
        reuse: Boolean = true,
    ): T {
        if (!reuse) {
            return buildRetrofit(baseUrl, okHttpClientProvider).create(clazz) as T
        }
        return retrofitMap.getOrPut(baseUrl) {
            buildRetrofit(baseUrl, okHttpClientProvider)
        }.create(clazz) as T
    }

    private fun buildRetrofit(
        baseUrl: String,
        okHttpClientProvider: Provider<OkHttpClient>?,
    ): retrofit2.Retrofit {
        val clientProvider = Provider {
            okHttpClientProvider?.provide() ?: defaultOkHttpClient
        }
        return mRetrofitBuilder
            .baseUrl(baseUrl)
            .callFactory(LazyCallFactory(clientProvider))
            .build()
    }
}
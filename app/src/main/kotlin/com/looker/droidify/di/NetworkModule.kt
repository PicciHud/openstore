package com.looker.droidify.di

import android.util.Log
import com.looker.droidify.BuildConfig.BUILD_TYPE
import com.looker.droidify.BuildConfig.VERSION_NAME
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.model.ProxyPreference
import com.looker.droidify.datastore.model.ProxyType
import com.looker.droidify.network.Downloader
import com.looker.droidify.network.OkHttpDownloader
import com.looker.droidify.utility.common.log
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Singleton
    @Provides
    fun provideHttpClient(settingsRepository: SettingsRepository): OkHttpClient {
        val proxyPreference = runBlocking { settingsRepository.getInitial().proxy }
        val proxy = proxyPreference.toProxy()
        return OkHttpClient.Builder()
            .apply {
                if (proxy != null) {
                    proxy(proxy)
                } else {
                    // Fail closed: a broken proxy setting must never turn into a direct connection.
                    log("Invalid proxy configuration, blocking all requests", "NetworkModule", Log.WARN)
                    addInterceptor { throw IOException("Invalid proxy configuration") }
                }
            }
            .connectTimeout(30_000L, TimeUnit.MILLISECONDS)
            .readTimeout(15_000L, TimeUnit.MILLISECONDS)
            .writeTimeout(15_000L, TimeUnit.MILLISECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", "OpenStore/${VERSION_NAME}-${BUILD_TYPE}")
                        .build(),
                )
            }
            .build()
    }

    @Singleton
    @Provides
    fun provideDownloader(
        httpClient: OkHttpClient,
        @IoDispatcher
        dispatcher: CoroutineDispatcher,
    ): Downloader = OkHttpDownloader(
        client = httpClient,
        dispatcher = dispatcher,
    )
}

/**
 * Returns the [Proxy] for this preference, [Proxy.NO_PROXY] for a direct connection, or null when
 * an HTTP or SOCKS proxy is configured with an unusable host or port.
 */
internal fun ProxyPreference.toProxy(): Proxy? {
    val proxyType = when (type) {
        ProxyType.DIRECT -> return Proxy.NO_PROXY
        ProxyType.HTTP -> Proxy.Type.HTTP
        ProxyType.SOCKS -> Proxy.Type.SOCKS
    }
    if (host.isBlank() || !isValidProxyPort(port)) return null
    return Proxy(proxyType, InetSocketAddress.createUnresolved(host.trim(), port))
}

internal fun isValidProxyPort(port: Int): Boolean = port in 1..65535

package com.looker.droidify.di

import android.util.Log
import com.looker.droidify.BuildConfig.BUILD_TYPE
import com.looker.droidify.BuildConfig.VERSION_NAME
import com.looker.droidify.datastore.SettingsRepository
import com.looker.droidify.datastore.model.ProxyPreference
import com.looker.droidify.datastore.model.ProxyType
import com.looker.droidify.network.Downloader
import com.looker.droidify.network.OkHttpDownloader
import com.looker.droidify.network.isGitHubHost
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
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Singleton
    @Provides
    fun provideHttpClient(settingsRepository: SettingsRepository): OkHttpClient =
        // The client is created on the main thread at app start: read the proxy setting lazily,
        // on the thread of the first request (R-30).
        buildHttpClient { runBlocking { settingsRepository.getInitial().proxy }.toProxy() }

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
 * Builds the app's HTTP client. [readProxy] runs once, at the first request, never here; a null
 * proxy blocks every request.
 */
internal fun buildHttpClient(readProxy: () -> Proxy?): OkHttpClient {
    val proxySelector = SettingsProxySelector(readProxy)
    return OkHttpClient.Builder()
        .proxySelector(proxySelector)
        .addInterceptor { chain ->
            // Fail closed: a broken proxy setting must never turn into a direct connection.
            if (proxySelector.proxy == null) {
                throw IOException("Invalid proxy configuration")
            }
            chain.proceed(chain.request())
        }
        .addInterceptor { chain ->
            // GitHub hosts (API and CDN, including redirect targets) are HTTPS-only: never let
            // a redirect downgrade a request to a GitHub host to plain HTTP. Other hosts keep
            // their own scheme, so plain-HTTP F-Droid repositories are unaffected.
            val url = chain.request().url
            if (isGitHubHost(url.host) && !url.isHttps) {
                throw IOException("Refusing non-HTTPS request to GitHub host: ${url.host}")
            }
            chain.proceed(chain.request())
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

/**
 * Selects the proxy given by [readProxy], read once on first use; changes need a restart. A null
 * proxy means an invalid configuration: the caller must block the request.
 */
internal class SettingsProxySelector(readProxy: () -> Proxy?) : ProxySelector() {

    val proxy: Proxy? by lazy {
        readProxy().also {
            if (it == null) {
                log("Invalid proxy configuration, blocking all requests", "NetworkModule", Log.WARN)
            }
        }
    }

    override fun select(uri: URI?): List<Proxy> = listOf(proxy ?: Proxy.NO_PROXY)

    override fun connectFailed(uri: URI?, address: SocketAddress?, exception: IOException?) = Unit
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

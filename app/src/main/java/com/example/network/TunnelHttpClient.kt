package com.example.network

import com.example.vpn.SingBoxConfigBuilder
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * Dedicated OkHttp client routed strictly through the sing-box loopback mixed inbound
 * (127.0.0.1:10811) so in-app exit IP, GeoIP, IPv6, and Gemini checks traverse the REAL tunnel
 * even though HivaVpnService excludes the app package from the TUN interface.
 */
object TunnelHttpClient {

    const val LOOPBACK_HOST: String = SingBoxConfigBuilder.LOOPBACK_PROXY_HOST
    const val LOOPBACK_PORT: Int = SingBoxConfigBuilder.LOOPBACK_PROXY_PORT

    private val loopbackProxy: Proxy = Proxy(
        Proxy.Type.HTTP,
        InetSocketAddress(LOOPBACK_HOST, LOOPBACK_PORT)
    )

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .proxy(loopbackProxy)
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    fun shortTimeoutClient(timeoutMs: Long = 3500L): OkHttpClient {
        return client.newBuilder()
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .build()
    }
}

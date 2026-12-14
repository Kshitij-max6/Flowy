package com.example.core.util

import com.example.core.update.AppUpdateManager
import com.example.core.update.UpdateCheckResult
import com.sun.net.httpserver.HttpServer
import okhttp3.Dns
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.InetSocketAddress

class AppUpdateNetworkTest {

    @Test
    fun isNat64Address_identifiesRfc6052PrefixOnly() {
        val nat64A = InetAddress.getByName("64:ff9b::4ba:9dc0")
        val nat64B = InetAddress.getByName("64:ff9b::14cf:4955")
        val nativeV6 = InetAddress.getByName("2606:50c0:8000::154")
        val ipv4 = InetAddress.getByName("140.82.114.4")

        assertTrue(AppUpdateManager.PreferIpv4BeforeNat64Dns.isNat64Address(nat64A))
        assertTrue(AppUpdateManager.PreferIpv4BeforeNat64Dns.isNat64Address(nat64B))
        assertFalse(AppUpdateManager.PreferIpv4BeforeNat64Dns.isNat64Address(nativeV6))
        assertFalse(AppUpdateManager.PreferIpv4BeforeNat64Dns.isNat64Address(ipv4))
    }

    @Test
    fun orderAddresses_placesIpv4AndNativeIpv6BeforeNat64WhileKeepingAll() {
        val nat64 = InetAddress.getByName("64:ff9b::4ba:9dc0")
        val nativeV6 = InetAddress.getByName("2606:50c0:8000::154")
        val ipv4 = InetAddress.getByName("140.82.114.4")

        val ordered = AppUpdateManager.PreferIpv4BeforeNat64Dns.orderAddresses(
            listOf(nat64, nativeV6, ipv4)
        )

        assertEquals(listOf(ipv4, nativeV6, nat64), ordered)
    }

    @Test
    fun fetchLatest_succeedsWhenSystemDnsIncludesNat64BeforeIpv4() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/repos/Kshitij-max6/Flowy/releases/latest") { exchange ->
            exchange.sendResponseHeaders(404, 0)
            exchange.responseBody.close()
        }
        server.start()
        try {
            val port = server.address.port
            val nat64FirstDns = object : Dns {
                override fun lookup(hostname: String) = AppUpdateManager.PreferIpv4BeforeNat64Dns.orderAddresses(
                    listOf(
                        InetAddress.getByName("64:ff9b::4ba:9dc0"),
                        InetAddress.getByName("127.0.0.1")
                    )
                )
            }
            val client = AppUpdateManager.buildHttpClient(
                connectTimeoutSeconds = 2L,
                readTimeoutSeconds = 5L,
                dns = nat64FirstDns
            )
            var marked = false
            val result = AppUpdateManager.fetchLatest(
                repo = "Kshitij-max6/Flowy",
                currentVersion = "1.3.2",
                force = true,
                apiBase = "http://localhost:$port",
                markChecked = { marked = true },
                client = client
            )
            assertTrue("Expected server 404 to be reached via IPv4-first ordering, got $result", marked)
            assertTrue(result is UpdateCheckResult.Failed)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun httpClient_fallsBackAcrossAddressesWhenFirstRouteFails() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/ping") { exchange ->
            val body = "ok".toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val port = server.address.port
            // First address (::1) has no listener and refuses immediately; second (127.0.0.1) serves the response.
            val fallbackDns = object : Dns {
                override fun lookup(hostname: String) = listOf(
                    InetAddress.getByName("::1"),
                    InetAddress.getByName("127.0.0.1")
                )
            }
            val client = AppUpdateManager.buildHttpClient(
                connectTimeoutSeconds = 2L,
                readTimeoutSeconds = 5L,
                dns = fallbackDns
            )
            val body = client.newCall(
                Request.Builder().url("http://localhost:$port/ping").build()
            ).execute().use { resp ->
                assertEquals(200, resp.code)
                resp.body?.string()
            }
            assertEquals("ok", body)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun httpClient_followsRedirectsAcrossLocations() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/release-asset") { exchange ->
            exchange.responseHeaders.add("Location", "/cdn/Flowly.apk")
            exchange.sendResponseHeaders(302, -1)
            exchange.close()
        }
        server.createContext("/cdn/Flowly.apk") { exchange ->
            val payload = "apk-bytes".toByteArray()
            exchange.sendResponseHeaders(200, payload.size.toLong())
            exchange.responseBody.use { it.write(payload) }
        }
        server.start()
        try {
            val port = server.address.port
            val client = AppUpdateManager.buildHttpClient(
                connectTimeoutSeconds = 2L,
                readTimeoutSeconds = 5L,
                dns = object : Dns {
                    override fun lookup(hostname: String) = listOf(InetAddress.getByName("127.0.0.1"))
                }
            )
            val body = client.newCall(
                Request.Builder().url("http://127.0.0.1:$port/release-asset").build()
            ).execute().use { resp ->
                assertEquals(200, resp.code)
                resp.body?.string()
            }
            assertEquals("apk-bytes", body)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun fetchLatest_returnsClearFailureWhenDnsFails() {
        val failingDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                throw java.net.UnknownHostException("Simulated DNS failure for $hostname")
            }
        }
        val client = AppUpdateManager.buildHttpClient(
            connectTimeoutSeconds = 2L,
            readTimeoutSeconds = 5L,
            dns = failingDns
        )
        val result = AppUpdateManager.fetchLatest(
            repo = "Kshitij-max6/Flowy",
            currentVersion = "1.3.2",
            force = true,
            apiBase = "https://api.github.com",
            client = client
        )
        assertTrue(result is UpdateCheckResult.Failed)
        assertEquals(
            "Couldn't reach GitHub. Check your internet connection and try again.",
            (result as UpdateCheckResult.Failed).reason
        )
    }
}

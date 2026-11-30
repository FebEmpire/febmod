package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.StoppableProvider
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

internal class CryptoPricePoller(
    override val id: String,
    private val apiUrl: String
) : StoppableProvider {
    private val logger = LoggerFactory.getLogger("febmod/providers/$id")
    private val lifecycleLock = Any()
    private val stopped = AtomicBoolean(false)
    private var started = false
    private var refreshTask: ScheduledFuture<*>? = null

    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build()

    private val executor = Executors.newSingleThreadScheduledExecutor(
        ThreadFactory { runnable ->
            Thread(runnable, "FebMod-Provider-$id").apply {
                isDaemon = true
            }
        }
    )

    @Volatile
    private var price = 0.0

    fun get(): Double = price

    override fun initialize() {
        synchronized(lifecycleLock) {
            if (stopped.get() || started) return
            started = true
            refreshTask = executor.scheduleAtFixedRate(
                ::refresh,
                0,
                REFRESH_INTERVAL_SECONDS,
                TimeUnit.SECONDS
            )
        }
    }

    override fun shutdown() {
        synchronized(lifecycleLock) {
            if (!stopped.compareAndSet(false, true)) return
            refreshTask?.cancel(true)
            refreshTask = null
        }

        executor.shutdownNow()
        client.shutdownNow()
    }

    private fun refresh() {
        if (stopped.get()) return

        try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create(apiUrl))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build()

            val response = client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
            )
            if (stopped.get() || response.statusCode() != 200) return

            val marker = "\"usd\":"
            val start = response.body().indexOf(marker)
            if (start == -1) return

            val valueStart = start + marker.length
            val valueEnd = response.body().indexOf('}', valueStart)
            if (valueEnd == -1) return

            val newPrice = response.body()
                .substring(valueStart, valueEnd)
                .trim()
                .toDoubleOrNull()
                ?: return

            if (newPrice > 0.0 && !stopped.get()) {
                price = newPrice
            }
        } catch (e: Exception) {
            if (!stopped.get()) {
                logger.warn("Price refresh failed", e)
            }
        }
    }

    private companion object {
        const val REFRESH_INTERVAL_SECONDS = 60L
        val REQUEST_TIMEOUT: Duration = Duration.ofSeconds(10)
    }
}

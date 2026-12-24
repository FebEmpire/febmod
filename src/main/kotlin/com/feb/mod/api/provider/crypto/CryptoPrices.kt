package com.feb.mod.api.provider.crypto

import com.feb.mod.api.provider.StoppableProvider
import com.google.gson.JsonParser
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object CryptoPrices : StoppableProvider {
    override val id = "crypto"

    private const val TICK_SECONDS = 2L
    private const val IDLE_AFTER_MILLIS = 10_000L
    private const val BASE_DELAY_SECONDS = 60L
    private const val MAX_DELAY_SECONDS = 600L

    private val logger = LoggerFactory.getLogger("febmod/providers/crypto")

    private val coinIds = listOf("bitcoin", "ethereum", "litecoin", "solana", "nano")

    private val request: HttpRequest = HttpRequest.newBuilder()
        .uri(
            URI.create(
                "https://api.coingecko.com/api/v3/simple/price" +
                        "?ids=${coinIds.joinToString(",")}&vs_currencies=usd"
            )
        )
        .timeout(Duration.ofSeconds(10))
        .header("Accept", "application/json")
        .GET()
        .build()

    private val prices = ConcurrentHashMap<String, Double>()
    private val started = AtomicBoolean(false)
    private val stopped = AtomicBoolean(false)

    @Volatile
    private var lastRequestMillis = 0L

    private var nextFetchMillis = 0L
    private var delaySeconds = BASE_DELAY_SECONDS

    private val client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build()

    private val executor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "FebMod-Provider-crypto").apply {
            isDaemon = true
        }
    }

    fun get(coinId: String): Double {
        lastRequestMillis = System.currentTimeMillis()
        return prices[coinId] ?: 0.0
    }

    override fun initialize() {
        if (stopped.get() || !started.compareAndSet(false, true)) return

        executor.scheduleWithFixedDelay(::tick, 0, TICK_SECONDS, TimeUnit.SECONDS)
    }

    override fun shutdown() {
        if (!stopped.compareAndSet(false, true)) return

        executor.shutdownNow()
        client.shutdownNow()
    }

    private fun tick() {
        if (stopped.get()) return

        val now = System.currentTimeMillis()
        if (now - lastRequestMillis > IDLE_AFTER_MILLIS || now < nextFetchMillis) return

        delaySeconds = fetch()
        nextFetchMillis = System.currentTimeMillis() + delaySeconds * 1000L
    }

    private fun fetch(): Long {
        return try {
            val response = client.send(request, HttpResponse.BodyHandlers.ofString())

            when (response.statusCode()) {
                200 -> {
                    parse(response.body())
                    BASE_DELAY_SECONDS
                }

                429 -> response.headers()
                    .firstValueAsLong("Retry-After")
                    .orElse(delaySeconds * 2)
                    .coerceIn(BASE_DELAY_SECONDS, MAX_DELAY_SECONDS)

                else -> backoff()
            }
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            delaySeconds
        } catch (e: Exception) {
            if (!stopped.get()) {
                logger.warn("Price refresh failed", e)
            }
            backoff()
        }
    }

    private fun parse(body: String) {
        val json = JsonParser.parseString(body).asJsonObject

        for (coinId in coinIds) {
            val price = json.getAsJsonObject(coinId)?.get("usd")?.asDouble ?: continue
            if (price > 0.0) {
                prices[coinId] = price
            }
        }
    }

    private fun backoff(): Long =
        (delaySeconds * 2).coerceAtMost(MAX_DELAY_SECONDS)
}
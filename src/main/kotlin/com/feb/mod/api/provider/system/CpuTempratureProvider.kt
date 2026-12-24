package com.feb.mod.api.provider.system

// Most likely only works on Linux :(

import com.feb.mod.api.provider.StoppableProvider
import org.slf4j.LoggerFactory
import oshi.SystemInfo
import oshi.hardware.Sensors
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object CpuTemperatureProvider : StoppableProvider {
    override val id = "cpu_temperature"

    private const val TICK_SECONDS = 1L
    private const val IDLE_AFTER_MILLIS = 10_000L
    private const val READ_INTERVAL_MILLIS = 2_000L
    private const val RETRY_INTERVAL_MILLIS = 60_000L
    private const val FAILURES_BEFORE_UNSUPPORTED = 3

    private val logger = LoggerFactory.getLogger("febmod/providers/cpu")

    private val started = AtomicBoolean(false)
    private val stopped = AtomicBoolean(false)

    @Volatile
    private var lastRequestMillis = 0L

    @Volatile
    private var cachedTemperature = 0.0

    @Volatile
    var unsupported = false
        private set

    private var sensors: Sensors? = null
    private var nextReadMillis = 0L
    private var failures = 0

    private val executor = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "FebMod-Provider-cpu").apply {
            isDaemon = true
        }
    }

    val temperature: Double
        get() {
            lastRequestMillis = System.currentTimeMillis()
            return cachedTemperature
        }

    override fun initialize() {
        if (stopped.get() || !started.compareAndSet(false, true)) return

        executor.scheduleWithFixedDelay(::tick, 0, TICK_SECONDS, TimeUnit.SECONDS)
    }

    override fun shutdown() {
        if (!stopped.compareAndSet(false, true)) return

        executor.shutdownNow()
    }

    private fun tick() {
        if (stopped.get()) return

        val now = System.currentTimeMillis()
        if (now - lastRequestMillis > IDLE_AFTER_MILLIS || now < nextReadMillis) return

        val value = read()

        if (value != null) {
            failures = 0
            unsupported = false
            cachedTemperature = value
            nextReadMillis = System.currentTimeMillis() + READ_INTERVAL_MILLIS
            return
        }

        failures++

        if (failures >= FAILURES_BEFORE_UNSUPPORTED) {
            unsupported = true
            cachedTemperature = 0.0
            nextReadMillis = System.currentTimeMillis() + RETRY_INTERVAL_MILLIS
        } else {
            nextReadMillis = System.currentTimeMillis() + READ_INTERVAL_MILLIS
        }
    }

    private fun read(): Double? {
        return try {
            val source = sensors ?: SystemInfo().hardware.sensors.also { sensors = it }
            source.cpuTemperature.takeIf { it.isFinite() && it > 0.0 }
        } catch (t: Throwable) {
            if (failures == 0) {
                logger.warn("CPU temperature is unavailable on this system", t)
            }
            null
        }
    }
}
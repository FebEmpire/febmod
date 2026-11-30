package com.feb.mod.api.provider

import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object ProviderManager {
    private val logger = LoggerFactory.getLogger("febmod/providers")
    private val providers = ConcurrentHashMap<String, Provider>()
    private val lifecycleLock = Any()
    private var shuttingDown = false

    fun register(provider: Provider) {
        val previous = synchronized(lifecycleLock) {
            if (shuttingDown) {
                logger.warn("Ignoring provider registration after shutdown: ${provider.id}")
                return
            }
            providers.put(provider.id, provider)
        }

        if (previous !== provider) stopProvider(previous)

        try {
            provider.initialize()
        } catch (t: Throwable) {
            logger.error("Failed to initialize provider: ${provider.id}", t)
            synchronized(lifecycleLock) {
                providers.remove(provider.id, provider)
            }
            stopProvider(provider)
        }
    }

    fun unregister(id: String) {
        stopProvider(providers.remove(id))
    }

    fun get(id: String): Provider? {
        return providers[id]
    }

    fun getAll(): Collection<Provider> {
        return providers.values
    }

    fun clear() {
        val removed = synchronized(lifecycleLock) {
            providers.values.toList().also { providers.clear() }
        }
        removed.forEach(::stopProvider)
    }

    fun shutdown() {
        val removed = synchronized(lifecycleLock) {
            if (shuttingDown) return
            shuttingDown = true
            providers.values.toList().also { providers.clear() }
        }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(1)
        removed.forEach { provider ->
            stopProviderWithBudget(provider, deadline)
        }
    }

    private fun stopProvider(provider: Provider?) {
        if (provider !is StoppableProvider) return

        try {
            provider.shutdown()
        } catch (t: Throwable) {
            logger.error("Failed to shut down provider: ${provider.id}", t)
        }
    }

    private fun stopProviderWithBudget(provider: Provider, deadline: Long) {
        if (provider !is StoppableProvider) return

        val finished = CountDownLatch(1)
        val thread = Thread({
            try {
                provider.shutdown()
            } catch (t: Throwable) {
                logger.error("Failed to shut down provider: ${provider.id}", t)
            } finally {
                finished.countDown()
            }
        }, "FebMod-Provider-Shutdown-${provider.id}").apply {
            isDaemon = true
        }

        try {
            thread.start()
        } catch (t: Throwable) {
            logger.error("Could not start shutdown thread for provider: ${provider.id}", t)
            stopProvider(provider)
            return
        }

        val remaining = deadline - System.nanoTime()
        if (remaining > 0) {
            try {
                if (!finished.await(remaining, TimeUnit.NANOSECONDS)) {
                    logger.warn("Provider '${provider.id}' is still shutting down; cleanup continues in a daemon thread")
                    thread.interrupt()
                }
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                logger.warn("Interrupted while waiting for provider '${provider.id}' shutdown", e)
                thread.interrupt()
            }
        } else {
            logger.warn("Provider '${provider.id}' shutdown started after the cleanup budget")
        }
    }
}
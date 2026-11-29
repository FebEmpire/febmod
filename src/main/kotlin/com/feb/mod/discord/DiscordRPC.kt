package com.feb.mod.discord

import meteordevelopment.discordipc.DiscordIPC
import meteordevelopment.discordipc.RichPresence
import com.feb.mod.manager.ConfigManager
import net.fabricmc.api.ModInitializer
import java.util.Timer
import java.util.TimerTask
import java.util.concurrent.atomic.AtomicBoolean
import com.feb.mod.ModInfo

/*
 * Very sick Discord RPC indeed
 * +rep @meteorclient
 * +rep @februari10
 * Disabled by default but can be enabled in the gui :fire:
 */

object DiscordRPC : ModInitializer {

    @Volatile
    var isEnabled = false
        private set

    private var updateTimer: Timer? = null
    private val lifecycleLock = Any()
    private val connecting = AtomicBoolean(false)
    private val shuttingDown = AtomicBoolean(false)

    @Volatile
    private var isConnected = false
    private var startTime = 0L

    override fun onInitialize() {
        setEnabled(ConfigManager.current.discordRpc, persist = false)
    }

    private fun connect() {
        if (!isEnabled || shuttingDown.get() || isConnected) return
        if (!connecting.compareAndSet(false, true)) return

        try {
            if (!DiscordIPC.start(1396248557270601889, null)) {
                logger.warn("Discord RPC connection was not started")
                return
            }

            val accepted = synchronized(lifecycleLock) {
                if (!isEnabled || shuttingDown.get()) {
                    false
                } else {
                    isConnected = true
                    startTimer()
                    true
                }
            }
            if (!accepted) {
                DiscordIPC.stop()
                return
            }

            startTime = System.currentTimeMillis() / 1000L
            updateRPC()
            logger.info("Discord RPC connected")
        } catch (t: Throwable) {
            logger.warn("Failed to connect Discord RPC", t)
            synchronized(lifecycleLock) {
                isConnected = false
                cancelTimer()
            }
            runCatching { DiscordIPC.stop() }
                .onFailure { logger.warn("Failed to stop Discord IPC after connection failure", it) }
        } finally {
            connecting.set(false)
        }
    }

    fun toggle() {
        setEnabled(!isEnabled)
    }

    fun setEnabled(enabled: Boolean) {
        setEnabled(enabled, persist = true)
    }

    private fun setEnabled(enabled: Boolean, persist: Boolean) {
        if (shuttingDown.get() && enabled) return

        synchronized(lifecycleLock) {
            if (isEnabled == enabled) return
            isEnabled = enabled
        }

        if (persist) {
            ConfigManager.current.discordRpc = enabled
            try {
                ConfigManager.save()
            } catch (t: Throwable) {
                logger.error("Failed to save Discord RPC setting", t)
            }
        }

        if (enabled) connect() else disconnect()
    }

    private fun updateRPC() {
        if (!isEnabled || !isConnected) return
        try {
            val rpc = RichPresence()
            rpc.setStart(startTime)
            rpc.setDetails("Using FebMod")
            rpc.setState(ModInfo.VERSION)
            rpc.setLargeImage("logo", "FebMod")
            DiscordIPC.setActivity(rpc)
        } catch (t: Throwable) {
            logger.warn("Failed to update Discord RPC", t)
        }
    }

    fun shutdown() {
        if (!shuttingDown.compareAndSet(false, true)) return
        synchronized(lifecycleLock) {
            isEnabled = false
            cancelTimer()
        }
        disconnect()
    }

    private fun disconnect() {
        val wasConnected = synchronized(lifecycleLock) {
            cancelTimer()
            val connected = isConnected
            isConnected = false
            connected
        }
        if (!wasConnected) return

        try {
            DiscordIPC.stop()
            logger.info("Discord RPC disconnected")
        } catch (t: Throwable) {
            logger.warn("Failed to disconnect Discord RPC", t)
        }
    }

    private fun startTimer() {
        if (updateTimer != null || shuttingDown.get() || !isEnabled) return
        updateTimer = Timer("FebMod-Discord-RPC", true).apply {
            scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    if (isEnabled && isConnected && !shuttingDown.get()) updateRPC()
                }
            }, TIMER_PERIOD_MILLIS, TIMER_PERIOD_MILLIS)
        }
    }

    private fun cancelTimer() {
        updateTimer?.cancel()
        updateTimer = null
    }

    private val logger = org.slf4j.LoggerFactory.getLogger("febmod/discord")

    private const val TIMER_PERIOD_MILLIS = 5 * 60 * 1000L
}
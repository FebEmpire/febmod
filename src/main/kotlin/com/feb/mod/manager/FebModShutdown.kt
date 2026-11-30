package com.feb.mod.manager

import com.feb.mod.addon.AddonResourceGate
import com.feb.mod.api.event.EventBus
import com.feb.mod.api.provider.ProviderManager
import com.feb.mod.discord.DiscordRPC
import com.feb.mod.internal.sound.SoundManager
import org.slf4j.LoggerFactory
import java.util.concurrent.atomic.AtomicBoolean

object FebModShutdown {
    private val logger = LoggerFactory.getLogger("febmod/shutdown")
    private val started = AtomicBoolean(false)

    fun shutdown() {
        if (!started.compareAndSet(false, true)) return

        logger.info("Starting FebMod shutdown")

        shutdownStep("addon resource gate") { AddonResourceGate.beginShutdown() }
        shutdownStep("event bus") { EventBus.shutdown() }
        shutdownStep("addons") { AddonManager.shutdown() }
        shutdownStep("core registrations") { FebModManager.shutdown() }
        shutdownStep("providers") { ProviderManager.shutdown() }
        shutdownStep("Discord RPC") { DiscordRPC.shutdown() }
        shutdownStep("sound resources") { SoundManager.shutdown() }

        logger.info("FebMod shutdown pass complete")
    }

    private inline fun shutdownStep(name: String, action: () -> Unit) {
        try {
            action()
        } catch (t: Throwable) {
            logger.error("Failed to shut down $name", t)
        }
    }
}

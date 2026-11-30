package com.feb.mod

import com.feb.mod.api.event.EventBus
import com.feb.mod.internal.gui.GuiTracker
import com.feb.mod.api.event.events.ChatReceivedEvent
import com.feb.mod.api.event.events.GameTickEvent
import com.feb.mod.api.event.events.RenderFrameEvent
import com.feb.mod.api.provider.ProviderRegister
import com.feb.mod.discord.DiscordRPC
import com.feb.mod.manager.AddonManager
import com.feb.mod.manager.FebModManager
import com.feb.mod.manager.FebModShutdown
import com.feb.mod.ui.hud.FebModHud
import com.feb.mod.feature.Feature
import com.feb.mod.internal.sound.SoundDirectory
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import org.slf4j.LoggerFactory

object Febmod : ModInitializer {

    private val logger = LoggerFactory.getLogger("febmod")

    override fun onInitialize() {
        logger.info("Initializing FebMod")
        ClientLifecycleEvents.CLIENT_STOPPING.register {
            FebModShutdown.shutdown()
        }

        logger.info("")
        logger.info("FebFebFebFebFeb  FebFebFebFebFeb  FebFebFebFeb")
        logger.info("Feb              Feb         Feb  Feb        Feb")
        logger.info("Feb              Feb         Feb  Feb        Feb")
        logger.info("FebFebFebFeb     FebFebFebFebFeb  FebFebFebFebFeb")
        logger.info("Feb              Feb              Feb        Feb")
        logger.info("Feb              Feb              Feb        Feb")
        logger.info("Feb              FebFebFebFebFeb  FebFebFebFeb")
        logger.info("")
        logger.info("Mod         Mod  ModModModModMod  ModModModMod")
        logger.info("ModMod   ModMod  Mod         Mod  Mod        Mod")
        logger.info("Mod Mod Mod Mod  Mod         Mod  Mod        Mod")
        logger.info("Mod  Mod  Mod    Mod         Mod  Mod        Mod")
        logger.info("Mod         Mod  Mod         Mod  Mod        Mod")
        logger.info("Mod         Mod  Mod         Mod  Mod        Mod")
        logger.info("Mod         Mod  ModModModModMod  ModModModMod")
        logger.info("")
        logger.info("              Thank you for using FebMod!")
        logger.info("                    You are goated.")
        logger.info("")

        FebModManager.init()
        DiscordRPC.onInitialize()
        ProviderRegister.registerAll()
        Feature.registerAll()
        GuiTracker.initialize()
        SoundDirectory.initialize()

        LevelRenderEvents.END_MAIN.register {
            EventBus.post(RenderFrameEvent())
        }

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            EventBus.post(GameTickEvent())
        }

        ClientReceiveMessageEvents.ALLOW_CHAT.register { text, _, _, _, _ ->
            val event = ChatReceivedEvent(
                text = text.string,
                isSystem = false
            )

            EventBus.post(event)

            !event.cancelled
        }

        FebModHud.register()

        ClientReceiveMessageEvents.GAME.register { text, overlay ->
            if (!overlay) {
                EventBus.post(
                    ChatReceivedEvent(
                        text = text.string,
                        isSystem = true
                    )
                )
            }
        }

        logger.info("Loaded ${AddonManager.getAddons().size} addon(s)")
    }
}
package com.feb.mod.manager


import com.feb.mod.api.input.KeybindApi
import com.feb.mod.ui.gui.FebModGui
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import org.lwjgl.glfw.GLFW

object FebModKeybindManager {

    fun register() {
        KeybindApi.register(
            "febmod",
            "open_gui",
            GLFW.GLFW_KEY_RIGHT_SHIFT
        )

        KeybindApi.register(
            "febmod",
            "open_addons",
            GLFW.GLFW_KEY_RIGHT_ALT
        )

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            while (KeybindApi.wasPressed("febmod", "open_gui")) {
                client.execute {
                    client.gui.setScreen(FebModGui())
                }
            }

            while (KeybindApi.wasPressed("febmod", "open_addons")) {
                client.execute {
                    client.gui.setScreen(
                        FebModGui(FebModGui.TopTab.ADDONS)
                    )
                }
            }
        }
    }
}
package com.feb.mod.manager

import com.feb.mod.api.command.CommandApi
import com.feb.mod.api.input.KeybindApi
import com.feb.mod.command.*
import com.feb.mod.ui.hud.HudManager

object FebModManager {

    private val commands = CommandApi("febmod")

    fun init() {
        ConfigManager.load()

        FebCommand.register(commands)
        CoinFlipCommand.register(commands)
        PingCommand.register(commands)
        DiceCommand.register(commands)

        FebModKeybindManager.register()
        AddonManager.loadAddons()
    }

    fun shutdown() {
        commands.clear()
        KeybindApi.clear("febmod")
        HudManager.clear()
    }
}
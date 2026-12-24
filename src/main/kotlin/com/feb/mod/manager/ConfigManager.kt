package com.feb.mod.manager

import com.feb.mod.feature.HypixelRank
import com.feb.mod.feature.NameChanger
import com.google.gson.GsonBuilder
import net.minecraft.client.Minecraft
import java.io.File

object ConfigManager {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    private val configFile: File
        get() {
            val dir = File(Minecraft.getInstance().gameDirectory, "config/febmod")
            if (!dir.exists()) dir.mkdirs()
            return File(dir, "settings.json")
        }

    data class HudConfig(
        var enabled: Boolean = true,
        var entries: MutableMap<String, Boolean> = mutableMapOf(),
        var x: Int = -1,
        var y: Int = 10,
        var scale: Float = 1.0f
    )

    data class AddonHudConfig(
        var enabled: Boolean = true,
        var x: Int = 10,
        var y: Int = 10,
        var scale: Float = 1.0f
    )

    data class NameChangerConfig(
        var enabled: Boolean = true,
        var replacementName: String = "FebMod",
        var rank: String = "NON"
    )

    data class Config(
        var discordRpc: Boolean = false,
        var theme: String = "WINTER",
        var hud: HudConfig = HudConfig(),
        var customTitleScreen: Boolean = false,
        var addonHuds: MutableMap<String, AddonHudConfig> = mutableMapOf(),
        var nameChanger: NameChangerConfig = NameChangerConfig()
    )

    var current = Config()

    fun save() {
        configFile.writeText(gson.toJson(current))
    }

    fun load() {
        if (!configFile.exists()) {
            save()
            applyNameChangerConfig()
            return
        }

        runCatching {
            current = gson.fromJson(
                configFile.readText(),
                Config::class.java
            ) ?: Config()

            current.hud.scale = current.hud.scale
                .takeIf { it.isFinite() && it > 0f }
                ?.coerceIn(0.5f, 2.0f)
                ?: 1.0f

            current.addonHuds.values.forEach { config ->
                config.scale = config.scale
                    .takeIf { it.isFinite() && it > 0f }
                    ?.coerceIn(0.5f, 2.0f)
                    ?: 1.0f
            }

            if (current.nameChanger.replacementName.isBlank()) {
                current.nameChanger.replacementName = "FebMod"
            }

            if (current.nameChanger.rank !in HypixelRank.entries.map { it.name }) {
                current.nameChanger.rank = HypixelRank.NON.name
            }

            applyNameChangerConfig()
            save()
        }.onFailure {
            current = Config()
            applyNameChangerConfig()
        }
    }

    fun saveNameChanger() {
        current.nameChanger.enabled = NameChanger.enabled
        current.nameChanger.replacementName = NameChanger.replacementName
        current.nameChanger.rank = NameChanger.rank.name
        save()
    }

    private fun applyNameChangerConfig() {
        NameChanger.enabled = current.nameChanger.enabled
        NameChanger.replacementName = current.nameChanger.replacementName
        NameChanger.rank = runCatching {
            HypixelRank.valueOf(current.nameChanger.rank)
        }.getOrDefault(HypixelRank.NON)
    }
}
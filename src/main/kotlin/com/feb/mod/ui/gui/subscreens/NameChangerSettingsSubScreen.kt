package com.feb.mod.ui.gui.subscreens

import com.feb.mod.feature.HypixelRank
import com.feb.mod.feature.NameChanger
import com.feb.mod.manager.ConfigManager
import com.feb.mod.ui.gui.FebModGui
import com.feb.mod.ui.gui.components.FebCheckBox
import com.feb.mod.ui.gui.components.FebTextField
import net.minecraft.client.gui.GuiGraphicsExtractor

class NameChangerSettingsSubScreen(parent: FebModGui) : AbstractSubScreen(parent) {

    private val checkboxes = mutableListOf<FebCheckBox>()
    private val rankCheckboxes = mutableListOf<Pair<HypixelRank, FebCheckBox>>()

    override fun getTitle() = "Name Changer Settings"

    override val contentX: Int
        get() = FebModGui.CONTENT_X_FEBMOD

    override fun initializeContent() {
        val left = contentX + 10
        val top = FebModGui.TOP_BAR_HEIGHT + 48

        val enabledCheckbox = FebCheckBox(
            left,
            top,
            18,
            NameChanger.enabled
        ) { enabled ->
            NameChanger.enabled = enabled
            ConfigManager.saveNameChanger()
        }

        checkboxes.add(enabledCheckbox)
        addWidget(enabledCheckbox)

        val nameField = FebTextField(
            left,
            top + 54,
            220,
            22,
            placeholder = "Replacement name",
            initialValue = NameChanger.replacementName,
            maxLength = 32
        ) { value ->
            NameChanger.replacementName = value
            ConfigManager.saveNameChanger()
        }

        addWidget(nameField)

        HypixelRank.entries.forEachIndexed { index, rank ->
            val checkbox = FebCheckBox(
                left,
                top + 112 + index * 24,
                18,
                NameChanger.rank == rank
            ) {
                NameChanger.rank = rank

                rankCheckboxes.forEach { (otherRank, otherCheckbox) ->
                    otherCheckbox.setChecked(otherRank == rank)
                }

                ConfigManager.saveNameChanger()
            }

            rankCheckboxes.add(rank to checkbox)
            addWidget(checkbox)
        }
    }

    override fun renderContent(
        graphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        delta: Float
    ) {
        val left = contentX + 10
        val top = FebModGui.TOP_BAR_HEIGHT + 48

        graphics.text(parent.font, "Enabled", left + 26, top + 4, 0xFFFFFFFF.toInt(), false)
        graphics.text(parent.font, "Replacement Name", left, top + 34, 0xFFFFFFFF.toInt(), false)
        graphics.text(parent.font, "Hypixel Rank", left, top + 88, 0xFFFFFFFF.toInt(), true)

        rankCheckboxes.forEachIndexed { index, (rank, _) ->
            val y = top + 116 + index * 24
            graphics.text(
                parent.font,
                rank.prefix,
                left + 26,
                y + 4,
                0xFFFFFFFF.toInt(),
                false
            )
        }
    }

    override fun onClose() {
        checkboxes.clear()
        rankCheckboxes.clear()
    }
}
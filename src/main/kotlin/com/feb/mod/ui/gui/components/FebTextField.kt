
package com.feb.mod.ui.gui.components

import com.feb.mod.ui.gui.FebModGui
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.narration.NarrationElementOutput
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW
import net.minecraft.client.input.CharacterEvent

class FebTextField(
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    placeholder: String = "",
    initialValue: String = "",
    private val maxLength: Int = 256,
    private val onChanged: (String) -> Unit = {}
) : AbstractWidget(x, y, width, height, Component.empty()) {

    private var value = initialValue.take(maxLength)
    private var placeholder = placeholder
    private var cursor = value.length
    private var selectionStart = cursor
    private var focused = false

    fun getValue(): String = value

    fun setValue(newValue: String) {
        value = newValue.take(maxLength)
        cursor = value.length
        selectionStart = cursor
        onChanged(value)
    }

    fun setPlaceholder(text: String) {
        placeholder = text
    }

    override fun extractWidgetRenderState(
        graphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        delta: Float
    ) {
        val theme = FebModGui.activeGuiTheme
        val hovered = isHovered
        val selected = isFocused

        val background = when {
            selected -> theme.buttonActive
            hovered -> theme.buttonHover
            else -> theme.buttonIdle
        }

        val border = when {
            selected -> theme.buttonActiveBorder
            hovered -> 0xFFFFFFFF.toInt()
            else -> 0x80FFFFFF.toInt()
        }

        graphics.fill(x, y, x + width, y + height, background)
        graphics.fill(x, y, x + width, y + 1, border)
        graphics.fill(x, y + height - 1, x + width, y + height, border)
        graphics.fill(x, y, x + 1, y + height, border)
        graphics.fill(x + width - 1, y, x + width, y + height, border)

        val font = Minecraft.getInstance().font
        val textX = x + 6
        val textY = y + (height - 9) / 2

        val displayText = if (value.isEmpty() && !selected) placeholder else value
        val textColor = if (value.isEmpty() && !selected) {
            0xFFAAAAAA.toInt()
        } else {
            0xFFFFFFFF.toInt()
        }

        graphics.text(
            font,
            displayText,
            textX,
            textY,
            textColor,
            false
        )

        if (selected) {
            val cursorX = textX + font.width(value.substring(0, cursor))
            graphics.fill(
                cursorX,
                textY - 1,
                cursorX + 1,
                textY + 10,
                0xFFFFFFFF.toInt()
            )
        }
    }

    override fun onClick(event: MouseButtonEvent, doubleClick: Boolean) {
        setFocused(true)
        val font = Minecraft.getInstance().font
        val relativeX = (event.x - x - 6).toInt().coerceAtLeast(0)

        cursor = value.indices.minByOrNull {
            kotlin.math.abs(font.width(value.substring(0, it + 1)) - relativeX)
        }?.plus(1) ?: 0

        cursor = cursor.coerceIn(0, value.length)
        selectionStart = cursor
    }

    override fun setFocused(focused: Boolean) {
        super.setFocused(focused)
        this.focused = focused

        if (!focused) {
            selectionStart = cursor
        }
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (!isFocused || !isActive) return false

        val key = event.key

        when (key) {
            GLFW.GLFW_KEY_BACKSPACE -> {
                if (cursor > 0) {
                    value = value.removeRange(cursor - 1, cursor)
                    cursor--
                    selectionStart = cursor
                    onChanged(value)
                }
                return true
            }

            GLFW.GLFW_KEY_DELETE -> {
                if (cursor < value.length) {
                    value = value.removeRange(cursor, cursor + 1)
                    selectionStart = cursor
                    onChanged(value)
                }
                return true
            }

            GLFW.GLFW_KEY_LEFT -> {
                cursor = (cursor - 1).coerceAtLeast(0)
                selectionStart = cursor
                return true
            }

            GLFW.GLFW_KEY_RIGHT -> {
                cursor = (cursor + 1).coerceAtMost(value.length)
                selectionStart = cursor
                return true
            }

            GLFW.GLFW_KEY_HOME -> {
                cursor = 0
                selectionStart = cursor
                return true
            }

            GLFW.GLFW_KEY_END -> {
                cursor = value.length
                selectionStart = cursor
                return true
            }

            GLFW.GLFW_KEY_ENTER,
            GLFW.GLFW_KEY_KP_ENTER -> {
                setFocused(false)
                return true
            }
        }

        return false
    }

    override fun charTyped(event: CharacterEvent): Boolean {
        if (!isFocused || !isActive) return false

        val character = event.codepoint.toChar()

        if (character.code < 32 || character.code == 127) return false
        if (value.length >= maxLength) return false

        value = value.substring(0, cursor) + character + value.substring(cursor)
        cursor++
        selectionStart = cursor
        onChanged(value)

        return true
    }

    override fun updateWidgetNarration(builder: NarrationElementOutput) {
        defaultButtonNarrationText(builder)
    }
}

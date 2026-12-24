package com.feb.mod.feature

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.TextColor
import net.minecraft.util.FormattedCharSequence
import java.util.Optional
import java.util.regex.Matcher
import java.util.regex.Pattern

object NameChanger {

    private data class StyledChar(
        val value: Char,
        val style: Style
    )

    private const val CODES = "(?:§[0-9A-FK-ORa-fk-or])*"

    private val rankPattern: String = listOf(
        "VIP", "VIP+", "MVP", "MVP+", "MVP++",
        "YOUTUBE", "MOJANG", "EVENTS", "MCP", "PIG+++",
        "INNIT", "GM", "ADMIN", "OWNER"
    ).joinToString("|") { rankName ->
        "[$rankName]".map { Pattern.quote(it.toString()) }.joinToString(CODES)
    }

    var enabled = true
    var replacementName = "FebMod"
    var rank = HypixelRank.NON

    @Volatile
    private var cachedUsername: String? = null

    @Volatile
    private var cachedPattern: Pattern? = null

    @JvmStatic
    fun modify(text: String): String {
        val pattern = activePattern() ?: return text
        val prefix = rank.prefix
        val fullName = if (prefix.isEmpty()) replacementName else "$prefix $replacementName"

        return pattern.matcher(text).replaceAll(
            Matcher.quoteReplacement(fullName)
        )
    }

    @JvmStatic
    fun modifyOrderedText(text: FormattedCharSequence): FormattedCharSequence {
        val pattern = activePattern() ?: return text
        val chars = extractChars(text) ?: return text
        val transformed = replace(chars, pattern) ?: return text

        return FormattedCharSequence.composite(
            transformed.toRuns().map { (value, style) ->
                FormattedCharSequence.forward(value, style)
            }
        )
    }

    @JvmStatic
    fun modifyFormattedText(text: FormattedText): FormattedText {
        val pattern = activePattern() ?: return text
        val chars = extractChars(text) ?: return text
        val transformed = replace(chars, pattern) ?: return text

        return FormattedText.composite(
            transformed.toRuns().map { (value, style) ->
                FormattedText.of(value, style)
            }
        )
    }

    @JvmStatic
    fun modifyComponent(component: Component): Component {
        val pattern = activePattern() ?: return component
        val chars = extractChars(component) ?: return component
        val transformed = replace(chars, pattern) ?: return component

        return Component.empty().also { result ->
            transformed.toRuns().forEach { (value, style) ->
                result.append(Component.literal(value).withStyle(style))
            }
        }
    }

    private fun extractChars(text: FormattedCharSequence): List<StyledChar>? {
        val chars = mutableListOf<StyledChar>()

        text.accept { _, style, codePoint ->
            Character.toChars(codePoint).forEach {
                chars.add(StyledChar(it, style))
            }
            true
        }

        return chars.ifEmpty { null }
    }

    private fun extractChars(text: FormattedText): List<StyledChar>? {
        val chars = mutableListOf<StyledChar>()

        text.visit(
            FormattedText.StyledContentConsumer<Unit> { style, content ->
                content.forEach {
                    chars.add(StyledChar(it, style))
                }
                Optional.empty()
            },
            Style.EMPTY
        )

        return chars.ifEmpty { null }
    }

    private fun activePattern(): Pattern? {
        if (!enabled || replacementName.isBlank()) return null

        val username = Minecraft.getInstance().user.name

        if (username.isBlank()) return null

        if (cachedUsername != username) {
            cachedUsername = username
            cachedPattern = Pattern.compile(
                "(?<!(?<!§)[A-Za-z0-9_])" +
                        "(?:(?:$rankPattern)$CODES $CODES)?" +
                        Pattern.quote(username) +
                        "(?![A-Za-z0-9_])",
                Pattern.CASE_INSENSITIVE
            )
        }

        return cachedPattern
    }

    private fun replace(
        source: List<StyledChar>,
        pattern: Pattern
    ): List<StyledChar>? {
        if (source.isEmpty()) return null

        val original = buildString(source.size) {
            source.forEach { append(it.value) }
        }

        val matcher = pattern.matcher(original)

        if (!matcher.find()) return null

        val output = mutableListOf<StyledChar>()
        var cursor = 0

        do {
            for (index in cursor until matcher.start()) {
                output.add(source[index])
            }

            val originalStyle = source[matcher.start()].style
            val selectedRank = rank

            selectedRank.prefix.forEachIndexed { index, char ->
                val color = when {
                    selectedRank == HypixelRank.YOUTUBE &&
                            index in 1 until selectedRank.prefix.lastIndex -> 0xFFFFFF

                    char == '+' && selectedRank.plusColor != null ->
                        selectedRank.plusColor

                    else -> selectedRank.color
                }

                output.add(
                    StyledChar(
                        char,
                        originalStyle.withColor(TextColor.fromRgb(color))
                    )
                )
            }

            val rankStyle = originalStyle.withColor(
                TextColor.fromRgb(selectedRank.color)
            )

            if (selectedRank.prefix.isNotEmpty()) {
                output.add(StyledChar(' ', rankStyle))
            }

            replacementName.forEach { char ->
                output.add(StyledChar(char, rankStyle))
            }

            cursor = matcher.end()

        } while (matcher.find())

        for (index in cursor until source.size) {
            output.add(source[index])
        }

        return output
    }

    private fun List<StyledChar>.toRuns(): List<Pair<String, Style>> {
        if (isEmpty()) return emptyList()

        val result = mutableListOf<Pair<String, Style>>()
        var currentStyle = first().style
        val currentText = StringBuilder()

        forEach { char ->
            if (char.style != currentStyle) {
                result.add(currentText.toString() to currentStyle)
                currentText.setLength(0)
                currentStyle = char.style
            }

            currentText.append(char.value)
        }

        result.add(currentText.toString() to currentStyle)

        return result
    }
}
package com.engemaa.fileflow.app.automation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Colour for the script editor, for this language only.
 *
 * The words are coloured by what they are, not by what the reader accepted: a keyword, an
 * action, a quoted value, a number and a comment each have their own colour, and everything
 * else is left plain. Nothing here decides whether a script is right - that is the reader's
 * job, and it says so in words under the field - so a misspelled action stays plain rather
 * than pretending to be a keyword.
 *
 * The transformation does not change the text's length, so the cursor's offset maps to itself
 * and the field behaves exactly as it would with no colour at all.
 */
internal object CatScriptHighlight : VisualTransformation {

    private val KEYWORDS = setOf(
        "rule", "when", "from", "where", "do", "limit", "group", "by", "except",
        "and", "or", "not", "recursive", "flat", "oldest", "newest",
    )

    private val ACTIONS = setOf(
        "quarantine", "move", "copy", "rename", "tag", "favourite", "favorite",
        "collection", "zip", "extract", "notify", "report", "delete",
    )

    private val FIELDS = setOf("name", "ext", "extension", "size", "age", "hash", "name_before")

    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(colour(text.text), OffsetMapping.Identity)

    /** The same text with a style on each word that has one. */
    fun colour(text: String): AnnotatedString = buildAnnotatedString {
        append(text)
        var index = 0
        while (index < text.length) {
            val character = text[index]
            when {
                character == '#' -> {
                    val end = text.indexOf('\n', index).let { if (it < 0) text.length else it }
                    addStyle(SpanStyle(color = COMMENT), index, end)
                    index = end
                }
                character == '"' -> {
                    val end = closingQuote(text, index)
                    addStyle(SpanStyle(color = STRING), index, end)
                    index = end
                }
                character.isLetter() || character == '_' -> {
                    var end = index
                    while (end < text.length &&
                        (text[end].isLetterOrDigit() || text[end] == '_')
                    ) { end++ }
                    val word = text.substring(index, end)
                    val style = when {
                        word in KEYWORDS -> SpanStyle(color = KEYWORD, fontWeight = FontWeight.Medium)
                        word in ACTIONS -> SpanStyle(color = ACTION)
                        word in FIELDS -> SpanStyle(color = FIELD)
                        else -> null
                    }
                    if (style != null) addStyle(style, index, end)
                    index = end
                }
                character.isDigit() -> {
                    var end = index
                    while (end < text.length && (text[end].isLetterOrDigit())) end++
                    addStyle(SpanStyle(color = NUMBER), index, end)
                    index = end
                }
                else -> index++
            }
        }
    }

    private fun closingQuote(text: String, start: Int): Int {
        var index = start + 1
        while (index < text.length) {
            when (text[index]) {
                '\\' -> index += 2
                '"' -> return index + 1
                '\n' -> return index
                else -> index++
            }
        }
        // An unclosed quote colours to the end of the line: the reader is the one that says
        // the quote is never closed, and it says it at the line and column where it starts.
        return text.length
    }

    private val KEYWORD = Color(0xFF7B1FA2)
    private val ACTION = Color(0xFF1565C0)
    private val FIELD = Color(0xFF00695C)
    private val STRING = Color(0xFF2E7D32)
    private val NUMBER = Color(0xFFEF6C00)
    private val COMMENT = Color(0xFF757575)
}

package com.engemaa.fileflow.core.automation

/**
 * One thing wrong with a script, where it is and what to do about it.
 *
 * The line and the column are for underlining the word in the editor, and the message is a
 * whole sentence a person can act on: "moev is not an action, did you mean move?" says both
 * what is wrong and what to type instead.
 */
data class CatScriptError(val line: Int, val column: Int, val message: String)

/** What reading a script came to. */
sealed interface CatScriptResult {

    /** A rule, ready to be shown as a dry run. It is never switched on by being read. */
    data class Read(val rule: AutomationRule, val notes: List<String> = emptyList()) : CatScriptResult

    data class Wrong(val errors: List<CatScriptError>) : CatScriptResult
}

/**
 * CatScript: the third way into a rule, and the one that is text.
 *
 * It reads the language his design describes - a rule with a name, when it runs, where it
 * looks, what it takes, and what it does - and it produces the same [AutomationRule] the
 * visual builder produces. That is the whole point: one stored shape, one matcher, one
 * planner, one approval. A second engine would be a second set of safety rules, and the
 * language is declarative on purpose: no loops, no commands, no network, and no permanent
 * delete, so there is nothing in a script that a dry run cannot show him first.
 *
 * Slice one reads one rule: `rule`, `when`, `from`, `where`, `do`, `limit`. Anything it does
 * not understand yet says so at its line and column rather than being read as something else.
 */
object CatScript {

    private val ACTION_WORDS = listOf(
        "quarantine", "move", "copy", "rename", "tag", "favourite", "favorite",
        "collection", "zip", "extract", "notify", "report", "delete",
    )

    fun read(text: String, id: String = ""): CatScriptResult {
        val tokens = Lexer(text).read()
        if (tokens.errors.isNotEmpty()) return CatScriptResult.Wrong(tokens.errors)
        return Parser(tokens.tokens, id).parse()
    }

    // ---------------------------------------------------------------- words

    private enum class Kind { WORD, STRING, NUMBER, OP, LBRACE, RBRACE, LPAREN, RPAREN }

    private data class Token(
        val kind: Kind,
        val text: String,
        val line: Int,
        val column: Int,
    )

    private class Lexer(private val text: String) {
        val errors = mutableListOf<CatScriptError>()
        val tokens = mutableListOf<Token>()

        fun read(): Lexer {
            var line = 1
            var column = 1
            var index = 0
            while (index < text.length) {
                val character = text[index]
                when {
                    character == '\n' -> { line++; column = 1; index++ }
                    character.isWhitespace() -> { column++; index++ }
                    character == '#' -> {
                        while (index < text.length && text[index] != '\n') { index++; column++ }
                    }
                    character == '"' -> {
                        val startLine = line
                        val startColumn = column
                        val word = StringBuilder()
                        index++; column++
                        var closed = false
                        while (index < text.length) {
                            val next = text[index]
                            if (next == '\\' && index + 1 < text.length) {
                                word.append(text[index + 1]); index += 2; column += 2; continue
                            }
                            if (next == '"') { closed = true; index++; column++; break }
                            if (next == '\n') break
                            word.append(next); index++; column++
                        }
                        if (!closed) {
                            errors += CatScriptError(startLine, startColumn, "this quote is never closed")
                        } else {
                            tokens += Token(Kind.STRING, word.toString(), startLine, startColumn)
                        }
                    }
                    character == '{' || character == '}' ||
                        character == '(' || character == ')' -> {
                        val kind = when (character) {
                            '{' -> Kind.LBRACE
                            '}' -> Kind.RBRACE
                            '(' -> Kind.LPAREN
                            else -> Kind.RPAREN
                        }
                        tokens += Token(kind, character.toString(), line, column)
                        index++; column++
                    }
                    character in "=!<>" -> {
                        val two = if (index + 1 < text.length) text.substring(index, index + 2) else ""
                        if (two in listOf("==", "!=", ">=", "<=")) {
                            tokens += Token(Kind.OP, two, line, column)
                            index += 2; column += 2
                        } else {
                            tokens += Token(Kind.OP, character.toString(), line, column)
                            index++; column++
                        }
                    }
                    else -> {
                        val start = index
                        val startColumn = column
                        while (index < text.length &&
                            !text[index].isWhitespace() &&
                            text[index] !in "{}()=!<>\"#"
                        ) { index++; column++ }
                        val word = text.substring(start, index)
                        val kind = if (word.toLongOrNull() != null) Kind.NUMBER else Kind.WORD
                        tokens += Token(kind, word, line, startColumn)
                    }
                }
            }
            return this
        }
    }

    // --------------------------------------------------------------- parsing

    private class Parser(private val tokens: List<Token>, private val id: String) {
        private val errors = mutableListOf<CatScriptError>()
        private val notes = mutableListOf<String>()
        private var index = 0

        private var name: String? = null
        private var opened = false
        private var closed = false
        private var trigger: AutomationTrigger = AutomationTrigger.OnDemand
        private var triggerSet = false
        private val folders = mutableListOf<String>()
        private var recursive = true
        private val conditions = mutableListOf<Condition>()
        private val actions = mutableListOf<AutomationAction>()
        private var limit = 0
        private var grouping: GroupRule? = null

        fun parse(): CatScriptResult {
            while (index < tokens.size) {
                val token = tokens[index]
                if (token.kind == Kind.RBRACE) {
                    closed = true
                    index++
                    if (index < tokens.size) {
                        errors += CatScriptError(
                            tokens[index].line,
                            tokens[index].column,
                            "one script holds one rule, and this rule already ended",
                        )
                        break
                    }
                    continue
                }
                if (!opened) {
                    if (token.kind == Kind.WORD && token.text == "rule") {
                        readRuleHead()
                    } else {
                        errors += CatScriptError(
                            token.line,
                            token.column,
                            "a script starts with rule \"its name\" {",
                        )
                        break
                    }
                    continue
                }
                when {
                    token.kind != Kind.WORD -> {
                        errors += CatScriptError(token.line, token.column, "this does not belong here")
                        index++
                    }
                    token.text == "when" -> readWhen(token)
                    token.text == "from" -> readFrom(token)
                    token.text == "where" -> readWhere(token)
                    token.text == "do" -> readAction(token)
                    token.text == "limit" -> readLimit(token)
                    token.text == "group" -> readGroup(token)
                    else -> {
                        errors += CatScriptError(
                            token.line,
                            token.column,
                            "${token.text} is not a line a rule can have; try when, from, where, do or limit",
                        )
                        skipLine()
                    }
                }
            }
            if (!opened) {
                errors += CatScriptError(1, 1, "a script starts with rule \"its name\" {")
            }
            if (opened && !closed) {
                errors += CatScriptError(1, 1, "this rule never closes: add a } at the end")
            }
            if (name == null && opened) {
                errors += CatScriptError(1, 1, "the rule needs a name: rule \"its name\" {")
            }
            if (opened && errors.isEmpty()) {
                if (folders.isEmpty()) {
                    errors += CatScriptError(
                        1,
                        1,
                        "the rule does not say where to look: add from \"a folder\"",
                    )
                }
                if (actions.isEmpty()) {
                    errors += CatScriptError(1, 1, "the rule does not do anything: add a do line")
                }
            }
            if (errors.isNotEmpty()) return CatScriptResult.Wrong(errors)
            val rule = AutomationRule(
                id = id,
                name = name.orEmpty(),
                folders = folders.toList(),
                includeSubfolders = recursive,
                blocks = if (conditions.isEmpty()) {
                    emptyList()
                } else {
                    listOf(ConditionBlock(conditions.toList()))
                },
                actions = actions.toList(),
                trigger = trigger,
                grouping = grouping,
                stopAbove = limit,
            )
            return CatScriptResult.Read(rule, notes.toList())
        }

        private fun readRuleHead() {
            index++ // rule
            val nameToken = tokens.getOrNull(index)
            if (nameToken == null || nameToken.kind != Kind.STRING) {
                errors += CatScriptError(
                    tokens.firstOrNull()?.line ?: 1,
                    tokens.firstOrNull()?.column ?: 1,
                    "the rule needs a name in quotes: rule \"Old APKs\" {",
                )
                skipLine()
                return
            }
            name = nameToken.text
            index++
            val brace = tokens.getOrNull(index)
            if (brace == null || brace.kind != Kind.LBRACE) {
                errors += CatScriptError(
                    nameToken.line,
                    nameToken.column,
                    "the name is followed by { and then the rule's lines",
                )
                skipLine()
                return
            }
            opened = true
            index++
        }

        private fun readWhen(at: Token) {
            index++
            val words = lineWords()
            val text = words.joinToString(" ").lowercase()
            if (words.isEmpty()) {
                errors += CatScriptError(at.line, at.column, "when what? manual, every day, on charge")
                return
            }
            val chosen = when {
                text == "manual" -> AutomationTrigger.OnDemand
                text == "every hour" -> AutomationTrigger.EveryHours(1)
                text == "every day" -> AutomationTrigger.EveryHours(24)
                text == "every week" -> AutomationTrigger.EveryHours(168)
                text.matches(Regex("every [0-9]+ hours?")) ->
                    AutomationTrigger.EveryHours(words[1].toInt())
                text == "on folder change" -> AutomationTrigger.OnFolderChange
                text == "on charge" -> AutomationTrigger.OnCharge
                text.startsWith("when low storage") || text == "low storage" ->
                    AutomationTrigger.OnLowStorage()
                text.matches(Regex("more than [0-9]+ files")) ->
                    AutomationTrigger.OnFileCount(words[2].toInt())
                else -> null
            }
            if (chosen == null) {
                errors += CatScriptError(
                    at.line,
                    at.column,
                    "\"$text\" is not a schedule; try manual, every hour, every day, every week, on charge or on folder change",
                )
                return
            }
            if (triggerSet) notes += "the rule said when more than once; the last one is used"
            trigger = chosen
            triggerSet = true
        }

        private fun readFrom(at: Token) {
            index++
            val path = tokens.getOrNull(index)
            if (path == null || path.kind != Kind.STRING) {
                errors += CatScriptError(at.line, at.column, "from needs a folder in quotes: from \"Download\"")
                skipLine()
                return
            }
            folders += path.text
            index++
            // "recursive" or "only this folder" on the same line.
            val next = tokens.getOrNull(index)
            if (next != null && next.kind == Kind.WORD && next.line == path.line) {
                when (next.text.lowercase()) {
                    "recursive" -> { recursive = true; index++ }
                    "flat", "only" -> { recursive = false; index++ }
                    else -> errors += CatScriptError(
                        next.line,
                        next.column,
                        "${next.text} is not something a from line takes; try recursive",
                    ).also { skipLine() }
                }
            }
        }

        private fun readWhere(at: Token) {
            index++
            val line = tokens.drop(index).takeWhile { it.line == at.line }
            index += line.size
            if (line.isEmpty()) {
                errors += CatScriptError(at.line, at.column, "where what? ext == \"apk\" and age > 7d")
                return
            }
            val parts = line.map { it }.toMutableList()
            // Only "and" is a block: a block is a list of conditions that must all hold.
            val groups = mutableListOf<MutableList<Token>>()
            var current = mutableListOf<Token>()
            parts.forEach { token ->
                if (token.kind == Kind.WORD && token.text.equals("and", true)) {
                    groups += current
                    current = mutableListOf()
                } else if (token.kind == Kind.WORD && token.text.equals("or", true)) {
                    errors += CatScriptError(
                        token.line,
                        token.column,
                        "or is not read yet; split it into two rules so each one is clear",
                    )
                } else {
                    current += token
                }
            }
            groups += current
            groups.forEach { group ->
                val condition = conditionOf(group)
                if (condition != null) conditions += condition
            }
        }

        private fun conditionOf(group: List<Token>): Condition? {
            val field = group.getOrNull(0)
            val op = group.getOrNull(1)
            val value = group.getOrNull(2)
            if (field == null || op == null || value == null) {
                val where = field ?: group.lastOrNull()
                errors += CatScriptError(
                    where?.line ?: 1,
                    where?.column ?: 1,
                    "a condition is a field, a comparison and a value: ext == \"apk\"",
                )
                return null
            }
            val raw = value.text
            fun textComparison(): TextComparison? = when (op.text.lowercase()) {
                "==" -> TextComparison.IS
                "!=" -> TextComparison.IS_NOT
                "contains" -> TextComparison.CONTAINS
                "starts" -> TextComparison.STARTS_WITH
                "ends" -> TextComparison.ENDS_WITH
                else -> null
            }
            return when (field.text.lowercase()) {
                "ext", "extension" -> {
                    val comparison = textComparison()
                    if (comparison == null) {
                        errors += CatScriptError(
                            op.line, op.column,
                            "${op.text} is not a comparison for ext; try == or !=",
                        )
                        null
                    } else {
                        Condition.Extension(comparison, raw.removePrefix("."))
                    }
                }
                "name" -> {
                    val comparison = textComparison()
                    if (comparison == null) {
                        errors += CatScriptError(
                            op.line, op.column,
                            "${op.text} is not a comparison for name; try ==, !=, contains, starts or ends",
                        )
                        null
                    } else {
                        Condition.Name(comparison, raw)
                    }
                }
                "size" -> {
                    val bytes = bytesOf(raw)
                    if (bytes == null) {
                        errors += CatScriptError(
                            value.line, value.column,
                            "$raw is not a size; write it like 10mb or 500kb",
                        )
                        null
                    } else {
                        Condition.Size(
                            when (op.text) {
                                ">" -> NumberComparison.GREATER
                                "<" -> NumberComparison.LESS
                                "==" -> NumberComparison.EQUALS
                                else -> NumberComparison.EQUALS
                            },
                            bytes,
                        )
                    }
                }
                "age" -> {
                    val amount = raw.dropLast(1).toIntOrNull()
                    val unit = when (raw.lastOrNull()?.lowercaseChar()) {
                        'd' -> AgeUnit.DAYS
                        'w' -> AgeUnit.DAYS
                        'm' -> AgeUnit.MONTHS
                        else -> null
                    }
                    if (amount == null || unit == null) {
                        errors += CatScriptError(
                            value.line, value.column,
                            "$raw is not an age; write it like 7d or 2m",
                        )
                        null
                    } else {
                        Condition.Modified(
                            if (op.text == "<") TimeComparison.NEWER_THAN else TimeComparison.OLDER_THAN,
                            if (raw.last().lowercaseChar() == 'w') amount * 7 else amount,
                            unit,
                        )
                    }
                }
                else -> {
                    errors += CatScriptError(
                        field.line, field.column,
                        "${field.text} is not something a rule can ask about; try name, ext, size or age",
                    )
                    null
                }
            }
        }

        private fun bytesOf(raw: String): Long? {
            val text = raw.lowercase()
            val multiplier = when {
                text.endsWith("gb") -> 1024L * 1024 * 1024
                text.endsWith("mb") -> 1024L * 1024
                text.endsWith("kb") -> 1024L
                else -> 1L
            }
            val number = text.removeSuffix("gb").removeSuffix("mb").removeSuffix("kb")
            return number.toLongOrNull()?.times(multiplier)
        }

        private fun readAction(at: Token) {
            index++
            val word = tokens.getOrNull(index)
            if (word == null || word.kind != Kind.WORD) {
                errors += CatScriptError(at.line, at.column, "do what? do quarantine, do notify \"done\"")
                return
            }
            val action = word.text.lowercase()
            index++
            // "do move to \"Archive\"" and "do move \"Archive\"" mean the same thing.
            val next = tokens.getOrNull(index)
            if (next != null && next.kind == Kind.WORD && next.line == word.line &&
                next.text.equals("to", true)
            ) {
                index++
            }
            val argument = tokens.getOrNull(index)?.takeIf { it.kind == Kind.STRING && it.line == word.line }
            when (action) {
                "quarantine" -> actions += Actions.moveToBin()
                "delete" -> errors += CatScriptError(
                    word.line,
                    word.column,
                    "no rule deletes: use quarantine, and delete by hand from the bin",
                )
                "move", "copy" -> {
                    val destination = argumentOf(word, argument, "a folder in quotes")
                    if (destination != null) {
                        actions += if (action == "move") {
                            Actions.moveTo(destination)
                        } else {
                            Actions.copyTo(destination)
                        }
                        if (argument != null) index++
                    }
                }
                "rename" -> {
                    val pattern = argumentOf(word, argument, "a pattern in quotes")
                    if (pattern != null) {
                        actions += Actions.rename(pattern)
                        if (argument != null) index++
                    }
                }
                "tag" -> {
                    val tag = argumentOf(word, argument, "a tag in quotes")
                    if (tag != null) {
                        actions += Actions.addTag(tag)
                        if (argument != null) index++
                    }
                }
                "favourite", "favorite" -> actions += Actions.addToFavourites()
                "collection" -> {
                    val name = argumentOf(word, argument, "a collection name in quotes")
                    if (name != null) {
                        actions += Actions.addToCollection(name)
                        if (argument != null) index++
                    }
                }
                "zip" -> {
                    val folder = argumentOf(word, argument, "a folder in quotes")
                    if (folder != null) {
                        actions += Actions.compress(folder)
                        if (argument != null) index++
                    }
                }
                "extract" -> {
                    val folder = argumentOf(word, argument, "a folder in quotes")
                    if (folder != null) {
                        actions += Actions.extract(folder)
                        if (argument != null) index++
                    }
                }
                "notify" -> actions += Actions.notify(message = argument?.text.orEmpty())
                "report" -> {
                    val folder = argumentOf(word, argument, "a folder in quotes")
                    if (folder != null) {
                        actions += Actions.report(folder)
                        if (argument != null) index++
                    }
                }
                else -> {
                    val suggestion = nearest(action, ACTION_WORDS)
                    errors += CatScriptError(
                        word.line,
                        word.column,
                        if (suggestion == null) {
                            "$action is not an action"
                        } else {
                            "$action is not an action, did you mean $suggestion?"
                        },
                    )
                }
            }
            // "to" between the verb and its folder: do move to "Archive".
            skipLine()
        }

        private fun argumentOf(word: Token, argument: Token?, what: String): String? {
            if (argument == null) {
                errors += CatScriptError(
                    word.line,
                    word.column,
                    "${word.text} needs $what",
                )
                return null
            }
            return argument.text
        }

        /**
         * `group by hash except oldest 1`, `group by name_before("-") except newest 2`.
         *
         * The words are his design's: what makes a set, and which of the set survives.
         */
        private fun readGroup(at: Token) {
            index++ // group
            val by = tokens.getOrNull(index)
            if (by == null || !by.text.equals("by", true)) {
                errors += CatScriptError(at.line, at.column, "group by what? hash or name_before(\"-\")")
                skipLine()
                return
            }
            index++
            val what = tokens.getOrNull(index)
            val chosen: Grouping? = when {
                what == null -> null
                what.text.equals("hash", true) -> { index++; Grouping.ByHash }
                what.text.equals("name_before", true) -> {
                    val open = tokens.getOrNull(index + 1)
                    val separator = tokens.getOrNull(index + 2)
                    val close = tokens.getOrNull(index + 3)
                    if (open?.kind == Kind.LPAREN && separator?.kind == Kind.STRING &&
                        close?.kind == Kind.RPAREN
                    ) {
                        index += 4
                        Grouping.ByNameBefore(separator.text)
                    } else {
                        null
                    }
                }
                else -> null
            }
            if (chosen == null) {
                errors += CatScriptError(
                    at.line,
                    at.column,
                    "group by what? hash or name_before(\"-\")",
                )
                skipLine()
                return
            }
            var keep = Keep.OLDEST
            var howMany = 1
            val except = tokens.getOrNull(index)
            if (except != null && except.kind == Kind.WORD && except.text.equals("except", true)) {
                val which = tokens.getOrNull(index + 1)
                val number = tokens.getOrNull(index + 2)
                val chosenKeep = when {
                    which?.text?.equals("oldest", true) == true -> Keep.OLDEST
                    which?.text?.equals("newest", true) == true -> Keep.NEWEST
                    else -> null
                }
                if (chosenKeep == null || number?.kind != Kind.NUMBER) {
                    errors += CatScriptError(
                        except.line,
                        except.column,
                        "except what? except oldest 1 or except newest 1",
                    )
                    skipLine()
                    return
                }
                keep = chosenKeep
                howMany = number.text.toInt()
                index += 3
            }
            grouping = GroupRule(grouping = chosen, keep = keep, howMany = howMany)
            skipLine()
        }

        private fun readLimit(at: Token) {
            index++
            val number = tokens.getOrNull(index)
            if (number == null || number.kind != Kind.NUMBER) {
                errors += CatScriptError(at.line, at.column, "limit needs a number: limit 200")
                return
            }
            limit = number.text.toInt()
            index++
        }

        /** The rest of the line the cursor is on, consumed. */
        private fun lineWords(): List<String> {
            if (index >= tokens.size) return emptyList()
            val line = tokens[index].line
            val words = mutableListOf<String>()
            while (index < tokens.size && tokens[index].line == line) {
                words += tokens[index].text
                index++
            }
            return words
        }

        private fun skipLine() {
            if (index >= tokens.size) return
            val line = tokens[index - 1].line
            while (index < tokens.size && tokens[index].line == line) index++
        }
    }

    /** The closest known word, for "did you mean". */
    private fun nearest(word: String, known: List<String>): String? {
        var best: String? = null
        var bestDistance = Int.MAX_VALUE
        known.forEach { candidate ->
            val distance = distance(word, candidate)
            if (distance < bestDistance) {
                bestDistance = distance
                best = candidate
            }
        }
        // Only worth suggesting when the words are close: half the length, at most.
        return if (bestDistance <= (word.length / 2).coerceAtLeast(1) + 1) best else null
    }

    private fun distance(a: String, b: String): Int {
        val rows = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) rows[i][0] = i
        for (j in 0..b.length) rows[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                rows[i][j] = minOf(
                    rows[i - 1][j] + 1,
                    rows[i][j - 1] + 1,
                    rows[i - 1][j - 1] + cost,
                )
            }
        }
        return rows[a.length][b.length]
    }
}

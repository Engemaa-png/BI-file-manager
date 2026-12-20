package com.engemaa.fileflow.core.model

/**
 * The little language he asked for in a rename pattern.
 *
 * His rule, in his words: `{}` is the block, and only what is inside one runs; a file that
 * wants a real brace in its name puts a backslash before it, the way a programming language
 * does. So `File {n}` renames, and `a \{b\}` is a file called `a {b}`.
 *
 * Inside a block: numbers and text, `+`, `-`, `*` and `/`, and the commands below.
 * Multiplication and division bind tighter than addition, as in arithmetic: `{n*2+1}` is
 * two of the counter plus one, and `{n+1*2}` is the counter plus two. A pattern that does
 * not parse is refused with the place it went wrong, and a pattern that parses but cannot be
 * worked out for a file (a line number past the end of it) is refused for that file. Nothing
 * is renamed while any row has a problem.
 *
 * The commands, all of them his unless noted:
 * - `name` the file's name without its extension, `ext` its extension (mine, and it is what
 *   `{ext}` used to mean), `fullname` the name as it is on the phone (mine)
 * - `n` the counter, `Pad(n, 3)` to fill it with zeroes (mine)
 * - `line[i]` the i-th line of the file, `line[i][w]` the w-th word of that line
 * - `Upper(x)`, `Lower(x)`, `Capitalize(x)` (his `Cabtialize` is accepted too), `Reverse(x)`
 * - `Num('c')` how many times a character appears in the name, `Num("word")` how many times a
 *   piece of text appears in it, `Num()` how many words it has
 * - `Type` the file's extension, or `folder` for a folder
 * - `nl` how many lines the file has
 * - `Len(x)`, `Trim(x)`, `Repeat(x, times)`, `Replace(x, from, to)` (mine)
 */
object RenamePattern {

    /** What the text of a file is, when the pattern asks for its lines. */
    fun interface TextOf {
        /** The file's text, or null when it could not be read. */
        fun of(file: StorageFile): String?
    }

    /** The pattern could not be understood: what is wrong and where. */
    data class Failure(val message: String, val position: Int)

    /** A parsed pattern: the literal text and the blocks, in order. */
    class Compiled internal constructor(internal val parts: List<Part>) {
        /** Whether the pattern asks to read the file's contents, which costs a read. */
        val readsText: Boolean get() = parts.any { it is Part.Block && it.readsText }
    }

    internal sealed interface Part {
        data class Literal(val text: String) : Part

        data class Block(val expression: Expr, val readsText: Boolean) : Part
    }

    /** One value the language works with: a number, or text. */
    internal sealed interface Value {
        /** A number, with the text it is written as: a counter may be padded. */
        data class Num(val value: Long, val text: String = value.toString()) : Value

        data class Txt(val text: String) : Value
    }

    internal sealed interface Expr {
        data class Number(val value: Long) : Expr
        data class Text(val text: String) : Expr
        data class Sum(val left: Expr, val right: Expr, val minus: Boolean) : Expr
        data class Product(val left: Expr, val right: Expr, val divide: Boolean) : Expr
        data class Name(val which: NameKind) : Expr
        data class Counter(val padding: Int) : Expr
        data class Line(val line: Expr, val word: Expr?) : Expr
        data class LineCount(val text: Expr?) : Expr
        data class Call(val name: String, val arguments: List<Expr>, val position: Int) : Expr
        data class TypeOf(val position: Int) : Expr
    }

    internal enum class NameKind { BASE, EXTENSION, FULL }

    // ---------------------------------------------------------------- parsing

    fun parse(pattern: String): Result<Compiled> {
        val parts = mutableListOf<Part>()
        val literal = StringBuilder()
        var index = 0
        while (index < pattern.length) {
            val char = pattern[index]
            when {
                char == '\\' && index + 1 < pattern.length -> {
                    // A backslash makes the next character literal, which is how a real brace
                    // gets into a name: he asked for exactly this rule.
                    literal.append(pattern[index + 1])
                    index += 2
                }

                char == '{' -> {
                    if (literal.isNotEmpty()) {
                        parts += Part.Literal(literal.toString())
                        literal.clear()
                    }
                    val parser = BlockParser(pattern, index + 1)
                    val expression = parser.readExpression()
                    if (expression is BlockParser.Refused) {
                        return Result.failure(
                            IllegalArgumentException(
                                expression.message + " (position " + expression.position + ")",
                            ),
                        )
                    }
                    val close = parser.expectClose()
                    if (close is BlockParser.Refused) {
                        return Result.failure(
                            IllegalArgumentException(close.message + " (position " + close.position + ")"),
                        )
                    }
                    parts += Part.Block(
                        expression = (expression as BlockParser.Parsed).expression,
                        readsText = readsText((expression).expression),
                    )
                    index = parser.position
                }

                char == '}' -> {
                    return Result.failure(
                        IllegalArgumentException(
                            "A } here closes nothing: put a backslash before it for a real brace " +
                                "(position " + index + ")",
                        ),
                    )
                }

                else -> {
                    literal.append(char)
                    index++
                }
            }
        }
        if (literal.isNotEmpty()) parts += Part.Literal(literal.toString())
        return Result.success(Compiled(parts))
    }

    private fun readsText(expression: Expr): Boolean = when (expression) {
        is Expr.Line -> true
        is Expr.LineCount -> true
        is Expr.Sum -> readsText(expression.left) || readsText(expression.right)
        is Expr.Product -> readsText(expression.left) || readsText(expression.right)
        is Expr.Call -> expression.arguments.any { readsText(it) }
        else -> false
    }

    /** Reads one block's expression. Separate so the position it stopped at comes back. */
    private class BlockParser(private val source: String, start: Int) {
        var position: Int = start
            private set

        sealed interface Outcome
        data class Parsed(val expression: Expr) : Outcome
        data class Refused(val message: String, val position: Int) : Outcome

        fun readExpression(): Outcome = readSum()

        private fun readSum(): Outcome {
            val first = readProduct()
            if (first is Refused) return first
            var left = (first as Parsed).expression
            while (true) {
                skipSpaces()
                if (position >= source.length) break
                val sign = source[position]
                if (sign != '+' && sign != '-') break
                position++
                val next = readProduct()
                if (next is Refused) return next
                left = Expr.Sum(left, (next as Parsed).expression, minus = sign == '-')
            }
            return Parsed(left)
        }

        /**
         * One product: the values that `*` and `/` join.
         *
         * He wrote `{n*2}` and was told the block held more than one expression, because the
         * language had only `+` and `-` and the `*` was left over. It sits here, under the
         * sum, so it binds tighter: `{n+1*2}` is the counter plus two, the way arithmetic
         * reads, not three times two.
         */
        private fun readProduct(): Outcome {
            val first = readValue()
            if (first is Refused) return first
            var left = (first as Parsed).expression
            while (true) {
                skipSpaces()
                if (position >= source.length) break
                val sign = source[position]
                if (sign != '*' && sign != '/' && sign != '\u00d7' && sign != '\u00f7') break
                position++
                val next = readValue()
                if (next is Refused) return next
                left = Expr.Product(left, (next as Parsed).expression, divide = sign == '/' || sign == '\u00f7')
            }
            return Parsed(left)
        }

        private fun readValue(): Outcome {
            skipSpaces()
            if (position >= source.length) {
                return Refused("A { was opened and never closed", position)
            }
            val char = source[position]
            if (char == '\'' || char == '"') return readString(char)
            // A bracket groups, the way it does in arithmetic: `{(n+1)*2}` is twice the
            // counter plus one. It costs nothing to parse and keeps him from meeting a
            // refusal the day he wants the sum before the product.
            if (char == '(') {
                position++
                val inner = readSum()
                if (inner is Refused) return inner
                skipSpaces()
                if (position >= source.length || source[position] != ')') {
                    return Refused("A ( was opened and never closed", position)
                }
                position++
                return inner
            }
            if (char.isDigit()) {
                val start = position
                while (position < source.length && source[position].isDigit()) position++
                return Parsed(Expr.Number(source.substring(start, position).toLong()))
            }
            if (char.isLetter() || char == '_') {
                val start = position
                while (position < source.length &&
                    (source[position].isLetterOrDigit() || source[position] == '_')
                ) {
                    position++
                }
                val word = source.substring(start, position)
                skipSpaces()
                if (position < source.length && source[position] == '(') {
                    return readCall(word, start)
                }
                return when (word.lowercase()) {
                    "name" -> Parsed(Expr.Name(NameKind.BASE))
                    "fullname" -> Parsed(Expr.Name(NameKind.FULL))
                    "ext" -> Parsed(Expr.Name(NameKind.EXTENSION))
                    "n" -> Parsed(Expr.Counter(padding = -1))
                    "nl" -> Parsed(Expr.LineCount(null))
                    "type" -> Parsed(Expr.TypeOf(start))
                    "line" -> readLine(start)
                    else -> Refused(
                        "There is no command called " + word + ": the commands are name, ext, " +
                            "fullname, n, nl, line[i], line[i][w], Type, Upper, Lower, " +
                            "Capitalize, Reverse, Num, Len, Trim, Repeat, Replace, Pad",
                        start,
                    )
                }
            }
            return Refused("This character cannot start a value", position)
        }

        private fun readLine(start: Int): Outcome {
            skipSpaces()
            if (position >= source.length || source[position] != '[') {
                return Refused("line needs a line number, written line[1]", start)
            }
            position++
            val first = readSum()
            if (first is Refused) return first
            skipSpaces()
            if (position >= source.length || source[position] != ']') {
                return Refused("line[ is missing its ]", position)
            }
            position++
            skipSpaces()
            if (position < source.length && source[position] == '[') {
                position++
                val second = readSum()
                if (second is Refused) return second
                skipSpaces()
                if (position >= source.length || source[position] != ']') {
                    return Refused("The word number is missing its ]", position)
                }
                position++
                return Parsed(Expr.Line((first as Parsed).expression, (second as Parsed).expression))
            }
            return Parsed(Expr.Line((first as Parsed).expression, null))
        }

        private fun readCall(word: String, start: Int): Outcome {
            // The ( is behind us.
            position++
            val arguments = mutableListOf<Expr>()
            skipSpaces()
            if (position < source.length && source[position] == ')') {
                position++
                return finishCall(word, arguments, start)
            }
            while (true) {
                val argument = readSum()
                if (argument is Refused) return argument
                arguments += (argument as Parsed).expression
                skipSpaces()
                if (position >= source.length) {
                    return Refused(word + "( is never closed", start)
                }
                if (source[position] == ',') {
                    position++
                    continue
                }
                if (source[position] == ')') {
                    position++
                    break
                }
                return Refused(word + "( holds something that is not a value", position)
            }
            return finishCall(word, arguments, start)
        }

        private fun finishCall(word: String, arguments: List<Expr>, start: Int): Outcome {
            val arity = when (word.lowercase()) {
                "upper", "lower", "capitalize", "cabtialize", "reverse", "len", "trim" -> 1
                "repeat", "replace", "pad" -> if (word.lowercase() == "replace") 3 else 2
                "num" -> -1
                else -> return Refused(
                    "There is no command called " + word + "()",
                    start,
                )
            }
            if (arity >= 0 && arguments.size != arity) {
                return Refused(
                    word + " takes " + arity + (if (arity == 1) " value" else " values") +
                        ", not " + arguments.size,
                    start,
                )
            }
            if (arity < 0 && arguments.size > 1) {
                return Refused("Num takes one value or none", start)
            }
            return Parsed(Expr.Call(word.lowercase(), arguments, start))
        }

        private fun readString(quote: Char): Outcome {
            val start = position
            position++
            val text = StringBuilder()
            while (position < source.length) {
                val char = source[position]
                if (char == '\\' && position + 1 < source.length) {
                    text.append(source[position + 1])
                    position += 2
                    continue
                }
                if (char == quote) {
                    position++
                    return Parsed(Expr.Text(text.toString()))
                }
                text.append(char)
                position++
            }
            return Refused("This quote is never closed", start)
        }

        fun expectClose(): Outcome {
            skipSpaces()
            if (position >= source.length) {
                return Refused("A { was opened and never closed", position)
            }
            if (source[position] != '}') {
                return Refused("A { holds more than one expression", position)
            }
            position++
            return Parsed(Expr.Number(0))
        }

        private fun skipSpaces() {
            while (position < source.length && source[position].isWhitespace()) position++
        }
    }

    // ------------------------------------------------------------- evaluating

    /** What one file's name comes out as, or why it could not be worked out. */
    data class Built(val text: String, val problem: String? = null)

    fun build(
        compiled: Compiled,
        file: StorageFile,
        counter: Long,
        padding: Int,
        textOf: TextOf,
    ): Built {
        val text by lazy { textOf.of(file) }
        val out = StringBuilder()
        compiled.parts.forEach { part ->
            when (part) {
                is Part.Literal -> out.append(part.text)
                is Part.Block -> {
                    when (val value = evaluate(part.expression, file, counter, padding) { text }) {
                        is ResultValue.Ok -> out.append(asText(value.value))
                        is ResultValue.Failed -> return Built("", value.message)
                    }
                }
            }
        }
        return Built(out.toString())
    }

    private sealed interface ResultValue {
        data class Ok(val value: Value) : ResultValue
        data class Failed(val message: String) : ResultValue
    }

    private fun asText(value: Value): String = when (value) {
        is Value.Num -> value.text
        is Value.Txt -> value.text
    }

    private fun asNumber(value: Value): Long? = (value as? Value.Num)?.value

    private fun evaluate(
        expression: Expr,
        file: StorageFile,
        counter: Long,
        padding: Int,
        text: () -> String?,
    ): ResultValue {
        return when (expression) {
        is Expr.Number -> ResultValue.Ok(Value.Num(expression.value))
        is Expr.Text -> ResultValue.Ok(Value.Txt(expression.text))
        is Expr.Name -> ResultValue.Ok(
            Value.Txt(
                when (expression.which) {
                    NameKind.BASE -> FileNames.baseName(file.name, file.isDirectory)
                    NameKind.EXTENSION -> FileNames.extensionOf(file.name, file.isDirectory)
                    NameKind.FULL -> file.name
                },
            ),
        )

        is Expr.Counter -> ResultValue.Ok(
            Value.Num(counter, counter.toString().padStart(padding.coerceIn(1, 6), '0')),
        )

        is Expr.TypeOf -> ResultValue.Ok(
            Value.Txt(
                if (file.isDirectory) "folder" else FileNames.extensionOf(file.name, false)
                    .ifEmpty { "file" },
            ),
        )

        is Expr.LineCount -> {
            val body = text() ?: return ResultValue.Failed("The file's text could not be read.")
            ResultValue.Ok(Value.Num(if (body.isEmpty()) 0L else body.lines().size.toLong()))
        }

        is Expr.Line -> {
            val body = text() ?: return ResultValue.Failed("The file's text could not be read.")
            val lines = if (body.isEmpty()) emptyList() else body.lines()
            val wanted = when (val index = evaluate(expression.line, file, counter, padding, text)) {
                is ResultValue.Failed -> return index
                is ResultValue.Ok -> asNumber(index.value)
                    ?: return ResultValue.Failed("A line number has to be a number.")
            }
            if (wanted < 1 || wanted > lines.size) {
                return ResultValue.Failed(
                    "line[" + wanted + "]: this file has " + lines.size +
                        (if (lines.size == 1) " line" else " lines") + ".",
                )
            }
            val line = lines[(wanted - 1).toInt()]
            val word = expression.word ?: return ResultValue.Ok(Value.Txt(line))
            val position = when (val index = evaluate(word, file, counter, padding, text)) {
                is ResultValue.Failed -> return index
                is ResultValue.Ok -> asNumber(index.value)
                    ?: return ResultValue.Failed("A word number has to be a number.")
            }
            val words = line.split(' ', '\t').filter { it.isNotEmpty() }
            if (position < 1 || position > words.size) {
                return ResultValue.Failed(
                    "line[" + wanted + "][" + position + "]: that line has " + words.size +
                        (if (words.size == 1) " word" else " words") + ".",
                )
            }
            ResultValue.Ok(Value.Txt(words[(position - 1).toInt()]))
        }

        is Expr.Sum -> {
            val left = evaluate(expression.left, file, counter, padding, text)
            if (left is ResultValue.Failed) return left
            val right = evaluate(expression.right, file, counter, padding, text)
            if (right is ResultValue.Failed) return right
            val a = (left as ResultValue.Ok).value
            val b = (right as ResultValue.Ok).value
            val leftNumber = asNumber(a)
            val rightNumber = asNumber(b)
            if (expression.minus) {
                if (leftNumber == null || rightNumber == null) {
                    return ResultValue.Failed("Only numbers can be subtracted.")
                }
                return ResultValue.Ok(Value.Num(leftNumber - rightNumber))
            }
            // + adds two numbers and joins anything else, which is what he asked for: words
            // are joined with + '' and numbers are added.
            if (leftNumber != null && rightNumber != null) {
                return ResultValue.Ok(Value.Num(leftNumber + rightNumber))
            }
            return ResultValue.Ok(Value.Txt(asText(a) + asText(b)))
        }

        is Expr.Product -> {
            val left = evaluate(expression.left, file, counter, padding, text)
            if (left is ResultValue.Failed) return left
            val right = evaluate(expression.right, file, counter, padding, text)
            if (right is ResultValue.Failed) return right
            val a = asNumber((left as ResultValue.Ok).value)
                ?: return ResultValue.Failed("Only numbers can be multiplied or divided.")
            val b = asNumber((right as ResultValue.Ok).value)
                ?: return ResultValue.Failed("Only numbers can be multiplied or divided.")
            if (expression.divide) {
                if (b == 0L) return ResultValue.Failed("A number cannot be divided by zero.")
                return ResultValue.Ok(Value.Num(a / b))
            }
            return ResultValue.Ok(Value.Num(a * b))
        }

        is Expr.Call -> {
            val arguments = mutableListOf<Value>()
            expression.arguments.forEach { argument ->
                when (val value = evaluate(argument, file, counter, padding, text)) {
                    is ResultValue.Failed -> return value
                    is ResultValue.Ok -> arguments += value.value
                }
            }
            call(
                expression,
                arguments,
                FileNames.baseName(file.name, file.isDirectory),
            )
        }
        }
    }

    private fun call(
        expression: Expr.Call,
        arguments: List<Value>,
        baseName: String,
    ): ResultValue {
        val name = expression.name
        fun text(index: Int): String = asText(arguments[index])
        return when (name) {
            "upper" -> ResultValue.Ok(Value.Txt(text(0).uppercase()))
            "lower" -> ResultValue.Ok(Value.Txt(text(0).lowercase()))
            "capitalize", "cabtialize" -> ResultValue.Ok(
                Value.Txt(
                    text(0).replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() },
                ),
            )

            "reverse" -> ResultValue.Ok(Value.Txt(text(0).reversed()))
            "len" -> ResultValue.Ok(Value.Num(text(0).length.toLong()))
            "trim" -> ResultValue.Ok(Value.Txt(text(0).trim()))
            "repeat" -> {
                val times = asNumber(arguments[1])
                    ?: return ResultValue.Failed("Repeat needs a number of times.")
                if (times < 0 || times > 200) {
                    return ResultValue.Failed("Repeat can repeat between 0 and 200 times.")
                }
                ResultValue.Ok(Value.Txt(text(0).repeat(times.toInt())))
            }

            "replace" -> ResultValue.Ok(Value.Txt(text(0).replace(text(1), text(2))))
            "pad" -> {
                val width = asNumber(arguments[1])
                    ?: return ResultValue.Failed("Pad needs a width.")
                if (width < 1 || width > 12) {
                    return ResultValue.Failed("Pad fills between 1 and 12 places.")
                }
                ResultValue.Ok(
                    Value.Num(
                        asNumber(arguments[0]) ?: return ResultValue.Failed(
                            "Pad fills a number, not text.",
                        ),
                        text(0).padStart(width.toInt(), '0'),
                    ),
                )
            }

            // Num counts in the name, which is what he described: a character, or a piece of
            // text, inside the name; with nothing in it, the name's words are counted.
            "num" -> ResultValue.Ok(
                Value.Num(countIn(baseName, arguments.firstOrNull()?.let { asText(it) })),
            )

            else -> ResultValue.Failed("There is no command called " + name + "()")
        }
    }

    private fun countIn(name: String, needle: String?): Long {
        if (needle == null) return name.split(' ', '\t').count { it.isNotEmpty() }.toLong()
        if (needle.isEmpty()) return 0L
        var count = 0L
        var index = name.indexOf(needle)
        while (index >= 0) {
            count++
            index = name.indexOf(needle, index + needle.length)
        }
        return count
    }
}

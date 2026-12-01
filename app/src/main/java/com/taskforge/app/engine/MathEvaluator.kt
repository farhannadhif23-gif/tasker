package com.taskforge.app.engine

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt

object MathEvaluator {
    fun evaluate(expression: String): Double {
        val tokens = tokenize(expression)
        if (tokens.isEmpty()) throw IllegalArgumentException("Ekspresi matematika kosong")
        val parser = Parser(tokens)
        val result = parser.parseExpression()
        if (!parser.isAtEnd()) {
            throw IllegalArgumentException("Token tidak terduga di ekspresi: $expression")
        }
        if (result.isNaN() || result.isInfinite()) {
            throw IllegalArgumentException("Hasil matematika tidak valid: $expression")
        }
        return result
    }

    fun evaluateFormatted(expression: String): String {
        val value = evaluate(expression)
        return formatDouble(value)
    }

    fun formatDouble(value: Double): String {
        val longVal = value.toLong()
        return if (value == longVal.toDouble()) {
            longVal.toString()
        } else {
            value.toBigDecimal().stripTrailingZeros().toPlainString()
        }
    }

    private sealed interface Token {
        data class Num(val value: Double) : Token
        data class Ident(val name: String) : Token
        data class Op(val ch: Char) : Token
        data object LParen : Token
        data object RParen : Token
        data object Comma : Token
    }

    private fun tokenize(input: String): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    var hasDot = c == '.'
                    i++
                    while (i < input.length && (input[i].isDigit() || (!hasDot && input[i] == '.'))) {
                        if (input[i] == '.') hasDot = true
                        i++
                    }
                    val numStr = input.substring(start, i)
                    val num = numStr.toDoubleOrNull()
                        ?: throw IllegalArgumentException("Angka tidak valid: $numStr")
                    out.add(Token.Num(num))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    i++
                    while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_')) {
                        i++
                    }
                    out.add(Token.Ident(input.substring(start, i)))
                }
                c == '(' -> {
                    out.add(Token.LParen); i++
                }
                c == ')' -> {
                    out.add(Token.RParen); i++
                }
                c == ',' -> {
                    out.add(Token.Comma); i++
                }
                c in charArrayOf('+', '-', '*', '/', '%') -> {
                    out.add(Token.Op(c)); i++
                }
                else -> throw IllegalArgumentException("Karakter tidak dikenali di ekspresi: '$c'")
            }
        }
        return out
    }

    private class Parser(private val tokens: List<Token>) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size
        private fun peek(): Token? = tokens.getOrNull(pos)
        private fun consume(): Token = tokens[pos++]

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                val t = peek()
                if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                    consume()
                    val right = parseTerm()
                    left = if (t.ch == '+') left + right else left - right
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseUnary()
            while (true) {
                val t = peek()
                if (t is Token.Op && (t.ch == '*' || t.ch == '/' || t.ch == '%')) {
                    consume()
                    val right = parseUnary()
                    left = when (t.ch) {
                        '*' -> left * right
                        '/' -> {
                            if (right == 0.0) throw IllegalArgumentException("Pembagian dengan nol")
                            left / right
                        }
                        '%' -> {
                            if (right == 0.0) throw IllegalArgumentException("Modulo dengan nol")
                            left % right
                        }
                        else -> left
                    }
                } else {
                    break
                }
            }
            return left
        }

        private fun parseUnary(): Double {
            val t = peek()
            if (t is Token.Op && (t.ch == '+' || t.ch == '-')) {
                consume()
                val v = parseUnary()
                return if (t.ch == '-') -v else v
            }
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            val t = peek() ?: throw IllegalArgumentException("Ekspresi matematika tidak lengkap")
            return when (t) {
                is Token.Num -> {
                    consume()
                    t.value
                }
                is Token.LParen -> {
                    consume()
                    val v = parseExpression()
                    if (peek() !is Token.RParen) {
                        throw IllegalArgumentException("Kurung tutup ')' tidak ditemukan")
                    }
                    consume()
                    v
                }
                is Token.Ident -> {
                    consume()
                    if (peek() !is Token.LParen) {
                        throw IllegalArgumentException("Fungsi '${t.name}' harus diikuti '('")
                    }
                    consume()
                    val args = mutableListOf<Double>()
                    if (peek() !is Token.RParen) {
                        args.add(parseExpression())
                        while (peek() is Token.Comma) {
                            consume()
                            args.add(parseExpression())
                        }
                    }
                    if (peek() !is Token.RParen) {
                        throw IllegalArgumentException("Kurung tutup ')' fungsi '${t.name}' hilang")
                    }
                    consume()
                    callFunction(t.name.lowercase(), args)
                }
                else -> throw IllegalArgumentException("Token tidak valid: $t")
            }
        }

        private fun callFunction(name: String, args: List<Double>): Double {
            return when (name) {
                "round" -> {
                    requireArgs(name, args, 1)
                    round(args[0])
                }
                "floor" -> {
                    requireArgs(name, args, 1)
                    floor(args[0])
                }
                "ceil" -> {
                    requireArgs(name, args, 1)
                    ceil(args[0])
                }
                "abs" -> {
                    requireArgs(name, args, 1)
                    abs(args[0])
                }
                "sqrt" -> {
                    requireArgs(name, args, 1)
                    if (args[0] < 0.0) throw IllegalArgumentException("sqrt bilangan negatif")
                    sqrt(args[0])
                }
                "min" -> {
                    requireArgs(name, args, 2)
                    min(args[0], args[1])
                }
                "max" -> {
                    requireArgs(name, args, 2)
                    max(args[0], args[1])
                }
                else -> throw IllegalArgumentException("Fungsi matematika tidak dikenal: $name")
            }
        }

        private fun requireArgs(name: String, args: List<Double>, expected: Int) {
            if (args.size != expected) {
                throw IllegalArgumentException("Fungsi $name membutuhkan $expected argumen, diberi ${args.size}")
            }
        }
    }
}

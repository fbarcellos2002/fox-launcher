package com.fbarcellos.foxlauncher.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

data class MathEvalResult(
    val expression: String,
    val formattedValue: String,
    val copyableValue: String,
)

/**
 * Avaliador aritmético seguro e leve para a Busca Inteligente da gaveta.
 * Suporta +, -, *, ×, /, ÷, %, ^, parênteses e decimais com vírgula ou ponto (pt-BR).
 */
object MathEvaluator {

    private val allowedChars = setOf(
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
        '+', '-', '*', '/', '×', '÷', '%', '^', '(', ')', '.', ',', ' ',
    )
    private val operatorChars = setOf('+', '-', '*', '/', '×', '÷', '%', '^')

    fun evaluateOrNull(rawInput: String): MathEvalResult? {
        val trimmed = rawInput.trim()
        if (trimmed.length < 2 || trimmed.length > 80) return null

        var hasDigit = false
        var hasOperator = false
        for (ch in trimmed) {
            if (ch !in allowedChars) return null
            if (ch in '0'..'9') hasDigit = true
            if (ch in operatorChars) hasOperator = true
        }
        if (!hasDigit || !hasOperator) return null

        val normalized = trimmed
            .replace('×', '*')
            .replace('÷', '/')
            .replace(',', '.')
            .replace(" ", "")

        val parser = Parser(normalized)
        val value = runCatching { parser.parseFull() }.getOrNull() ?: return null
        if (!value.isFinite()) return null

        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("pt-BR"))
        val isNearInt = abs(value - value.toLong().toDouble()) < 1e-9 && abs(value) < 1e15
        val formatted = if (isNearInt) {
            DecimalFormat("#,##0", symbols).format(value.toLong())
        } else {
            DecimalFormat("#,##0.######", symbols).format(value)
        }
        val copyable = if (isNearInt) {
            value.toLong().toString()
        } else {
            DecimalFormat("0.######", symbols).format(value)
        }
        return MathEvalResult(
            expression = trimmed,
            formattedValue = formatted,
            copyableValue = copyable,
        )
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseFull(): Double {
            val result = parseExpression()
            if (pos != src.length) throw IllegalArgumentException("Trailing chars")
            return result
        }

        private fun parseExpression(): Double {
            var left = parseTerm()
            while (pos < src.length) {
                when (src[pos]) {
                    '+' -> {
                        pos++
                        val right = parseTerm()
                        left += right
                    }
                    '-' -> {
                        pos++
                        val right = parseTerm()
                        left -= right
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (pos < src.length) {
                when (src[pos]) {
                    '*' -> {
                        pos++
                        left *= parsePower()
                    }
                    '/' -> {
                        pos++
                        val denom = parsePower()
                        if (denom == 0.0) throw ArithmeticException("Divisão por zero")
                        left /= denom
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parsePower(): Double {
            var base = parseUnary()
            if (pos < src.length && src[pos] == '^') {
                pos++
                val exp = parsePower()
                base = base.pow(exp)
            }
            return base
        }

        private fun parseUnary(): Double {
            if (pos < src.length) {
                when (src[pos]) {
                    '+' -> {
                        pos++
                        return parseUnary()
                    }
                    '-' -> {
                        pos++
                        return -parseUnary()
                    }
                }
            }
            var value = parsePrimary()
            while (pos < src.length && src[pos] == '%') {
                pos++
                value /= 100.0
            }
            return value
        }

        private fun parsePrimary(): Double {
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end")
            if (src[pos] == '(') {
                pos++
                val inside = parseExpression()
                if (pos >= src.length || src[pos] != ')') {
                    throw IllegalArgumentException("Missing closing parenthesis")
                }
                pos++
                return inside
            }
            val start = pos
            var seenDot = false
            while (pos < src.length) {
                val c = src[pos]
                if (c in '0'..'9') {
                    pos++
                } else if (c == '.' && !seenDot) {
                    seenDot = true
                    pos++
                } else {
                    break
                }
            }
            if (start == pos) throw IllegalArgumentException("Expected number")
            return src.substring(start, pos).toDouble()
        }
    }
}

package com.example.accountingprogram.util

import java.util.Locale
import kotlin.math.roundToLong

/**
 * Stateful expression calculator tailored for quick accounting entry (digits, decimal, +, -).
 */
class KeypadCalculator {

    private var expression: String = "0"

    fun setInitialAmountCents(cents: Long) {
        if (cents <= 0L) {
            expression = "0"
        } else {
            expression = Formatters.formatEditableAmount(cents)
        }
    }

    fun getDisplayExpression(): String {
        return expression
            .replace("+", " + ")
            .replace("-", " - ")
    }

    fun getRawExpression(): String = expression

    fun hasOperator(): Boolean {
        // Ignore a potential leading minus sign if result became negative
        val body = if (expression.startsWith("-")) expression.substring(1) else expression
        return body.contains('+') || body.contains('-')
    }

    fun inputDigit(digit: Char) {
        require(digit in '0'..'9') { "Digit must be 0..9" }

        val currentNumber = currentTrailingNumber()
        if (currentNumber.contains('.')) {
            val decimals = currentNumber.substringAfter('.')
            if (decimals.length >= MAX_DECIMAL_DIGITS) return
        } else {
            val intDigits = currentNumber.trimStart('-')
            if (intDigits.length >= MAX_INTEGER_DIGITS && currentNumber != "0") return
        }

        expression = when {
            expression == "0" -> digit.toString()
            expression.endsWith("+0") || expression.endsWith("-0") -> {
                expression.dropLast(1) + digit
            }
            else -> expression + digit
        }
    }

    fun inputDecimal() {
        val currentNumber = currentTrailingNumber()
        if (currentNumber.contains('.')) return

        expression = if (expression.endsWith('+') || expression.endsWith('-')) {
            "${expression}0."
        } else {
            "$expression."
        }
    }

    fun inputOperator(op: Char) {
        require(op == '+' || op == '-') { "Only + and - operators are supported" }

        if (expression.endsWith('+') || expression.endsWith('-')) {
            expression = expression.dropLast(1) + op
            return
        }
        if (expression.endsWith('.')) {
            expression = expression.dropLast(1)
        }
        expression += op
    }

    fun backspace() {
        if (expression.length <= 1) {
            expression = "0"
            return
        }
        expression = expression.dropLast(1)
        if (expression.isEmpty() || expression == "-") {
            expression = "0"
        }
    }

    fun clear() {
        expression = "0"
    }

    /**
     * Evaluates the current expression, collapses it into a single number string, and returns cents.
     */
    fun evaluateAndCollapse(): Long {
        val cents = evaluateToCents()
        expression = if (cents <= 0L) {
            "0"
        } else {
            formatCentsPlain(cents)
        }
        return cents
    }

    /**
     * Evaluates the current expression left-to-right into cents without mutating expression state.
     * Negative intermediate/final results clamp or return signed cents (callers validate > 0).
     */
    fun evaluateToCents(): Long {
        val clean = expression.trimEnd('+', '-', '.')
        if (clean.isEmpty()) return 0L

        var totalCents = 0L
        var sign = 1L
        val token = StringBuilder()

        fun flushToken() {
            if (token.isNotEmpty()) {
                val value = token.toString().toDoubleOrNull() ?: 0.0
                totalCents += sign * (value * 100.0).roundToLong()
                token.clear()
            }
        }

        for (i in clean.indices) {
            val ch = clean[i]
            if ((ch == '+' || ch == '-') && i > 0) {
                flushToken()
                sign = if (ch == '+') 1L else -1L
            } else if (ch == '-' && i == 0) {
                sign = -1L
            } else if (ch == '+' && i == 0) {
                sign = 1L
            } else {
                token.append(ch)
            }
        }
        flushToken()
        return totalCents
    }

    private fun currentTrailingNumber(): String {
        val lastPlus = expression.lastIndexOf('+')
        val lastMinus = expression.lastIndexOf('-')
        val lastOp = maxOf(lastPlus, lastMinus)
        return if (lastOp <= 0) {
            expression
        } else {
            expression.substring(lastOp + 1)
        }
    }

    private fun formatCentsPlain(cents: Long): String {
        val whole = cents / 100L
        val rem = cents % 100L
        return if (rem == 0L) {
            whole.toString()
        } else {
            val dec = String.format(Locale.US, "%02d", rem).trimEnd('0')
            "$whole.$dec"
        }
    }

    companion object {
        private const val MAX_INTEGER_DIGITS = 9
        private const val MAX_DECIMAL_DIGITS = 2
    }
}

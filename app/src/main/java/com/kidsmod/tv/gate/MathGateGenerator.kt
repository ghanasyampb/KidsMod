package com.kidsmod.tv.gate

import kotlin.random.Random

object MathGateGenerator {

    data class Challenge(
        val question: String,
        val answer: Int
    )

    private val ONES = arrayOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen"
    )

    private val TENS = arrayOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    )

    fun nextChallenge(excludeAnswer: Int? = null): Challenge {
        repeat(16) {
            val candidate = generateOnce()
            if (candidate.answer in 10..99 && candidate.answer != excludeAnswer) {
                return candidate
            }
        }
        return generateOnce()
    }

    private fun generateOnce(): Challenge {
        return when (Random.nextInt(3)) {
            0 -> {
                // Addition: a in 6..49, b in 6..49, sum in 12..99
                val a = Random.nextInt(6, 50)
                val maxB = minOf(49, 99 - a)
                val b = Random.nextInt(6, maxB + 1)
                Challenge(
                    question = "What is ${numberToWords(a)} plus ${numberToWords(b)}?",
                    answer = a + b
                )
            }
            1 -> {
                // Subtraction: a in 20..95, b in 6..(a - 10), diff in 10..89
                val a = Random.nextInt(20, 96)
                val b = Random.nextInt(6, a - 9)
                Challenge(
                    question = "What is ${numberToWords(a)} minus ${numberToWords(b)}?",
                    answer = a - b
                )
            }
            else -> {
                // Multiplication: a in 3..12, b in 3..9, product in 12..99
                var a: Int
                var b: Int
                do {
                    a = Random.nextInt(3, 13)
                    b = Random.nextInt(3, 10)
                } while (a * b !in 10..99)
                Challenge(
                    question = "What is ${numberToWords(a)} times ${numberToWords(b)}?",
                    answer = a * b
                )
            }
        }
    }

    internal fun numberToWords(n: Int): String {
        require(n in 0..99) { "Number out of range: $n" }
        return if (n < 20) {
            ONES[n]
        } else {
            val tens = TENS[n / 10]
            val ones = n % 10
            if (ones == 0) tens else "$tens-${ONES[ones]}"
        }
    }
}

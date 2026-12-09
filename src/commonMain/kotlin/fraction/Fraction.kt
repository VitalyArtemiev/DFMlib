/*
 * To change this license header, choose License Headers in Project Properties.
 * To change this template file, choose Tools | Templates
 * and open the template in the editor.
 */
package fraction

import kotlin.math.abs
import kotlin.math.sign

/**
 * @author Виталий
 */

fun factorize(number: Long): IntList {
    var n = abs(number)

    val factors = IntList()
    var i = 2
    while (i <= n / i) {
        while (n % i == 0L) {
            factors.add(i)
            n /= i
        }
        i++
    }

    if (n > 1) {
        factors.add(n.toInt())//todo: potential conversion problem
    }
    return factors
}

val factorCache = AccessOrderHashMap(512)
val maxCacheCapacity = 1024

fun factorizeCached(num: Long): IntArray {
    if (num in factorCache) {
        return factorCache[num]!!
    } else {
        var n = abs(num)

        val factors = ArrayList<Int>()
        var i = 2
        while (i <= n / i) {
            while (n % i == 0L) {
                factors.add(i)
                n /= i

                if (n in factorCache) {
                    factors.addAll(factorCache[n]!!.toTypedArray())

                    val result = factors.toIntArray()
                    factorCache[num] = result
                    return result
                }
            }
            i++
        }

        if (n > 1) {
            factors.add(n.toInt())//todo: potential conversion problem
        }

        val result = factors.toIntArray()

        factorCache[num] = result
        /*if (factorCache.size > maxCacheCapacity) {
            factorCache.trim()
        }*/

        return result
    }
}

class Fraction : Number, Comparable<Number> {
    override fun toChar(): Char {
        return 'f'
    }

    override fun toDouble(): Double {
        return (num.toDouble() / den.toDouble())
    }

    override fun toFloat(): Float {
        return (num.toFloat() / den.toFloat())
    }

    override fun toInt(): Int {
        return (num / den).toInt()
    }

    override fun toLong(): Long {
        return (num / den)
    }

    override fun toShort(): Short {
        return (num / den).toShort()
    }

    override fun toByte(): Byte {
        return (num / den).toByte()
    }

    var num: Long = 0
    var den: Long = 1

    val sign: Int
        get() = num.sign

    val isZero: Boolean
        get() = num == 0L

    constructor()

    constructor(num: Int, den: Int = 1) {
        this.num = num.toLong()
        this.den = den.toLong()

        //require(den != 0) {}
        if (this.den == 0L) {
            throw NumberFormatException("denominator cannot be null")
        }

        simplify()
    }

    fun copy(): Fraction {
        val result = Fraction()
        result.num = num
        result.den = den
        return result
    }

    override fun equals(other: Any?): Boolean { //cannot make it an operator. possible bug
        return when (other) {
            is Fraction -> {
                num == other.num && den == other.den
            }
            is Int -> {
                num == other.toLong() && den == 1L
            }
            else -> {
                false
            }
        }
    }

    override fun hashCode(): Int {
        return toString().hashCode()
    }

    fun negate() {
        if (num != 0L) {
            num *= -1
        }
    }

    operator fun unaryMinus(): Fraction {
        val result = copy()
        with(result) {
            negate()
        }
        return result
    }

    //every multiplication and addition is checked: a value that does not fit into a Long throws instead of wrapping.
    //Long.MIN_VALUE is refused as well, because it cannot be negated
    private fun multiplyExact(x: Long, y: Long): Long {
        val r = x * y

        if (((abs(x) or abs(y)) ushr 31) != 0L) { //two operands below 2^31 cannot overflow
            if (r == Long.MIN_VALUE || (y != 0L && r / y != x)) {
                throw ArithmeticException("Long overflow: $x * $y")
            }
        }

        return r
    }

    private fun addExact(x: Long, y: Long): Long {
        val r = x + y

        if (r == Long.MIN_VALUE || ((x xor r) and (y xor r)) < 0L) {
            throw ArithmeticException("Long overflow: $x + $y")
        }

        return r
    }

    private fun subtractExact(x: Long, y: Long): Long {
        val r = x - y

        if (r == Long.MIN_VALUE || ((x xor y) and (x xor r)) < 0L) {
            throw ArithmeticException("Long overflow: $x - $y")
        }

        return r
    }

    //most calls in matrix arithmetic have an operand equal to 1, so they skip the loop and its division
    private fun gcd(a: Long, b: Long): Long {
        if (a == 1L || a == -1L || b == 1L || b == -1L) {
            return 1L
        }

        var x = a
        var y = b

        while (y != 0L) {
            val t = x % y
            x = y
            y = t
        }

        return abs(x)
    }

    //zero is always 0/1
    private fun setValue(n: Long, d: Long) {
        num = n
        den = if (n == 0L) 1L else d
    }

    //a/b + c/d = (a * (d / g) + c * (b / g)) / (b * (d / g)) with g = gcd(b, d),
    //so that the common divisor of the denominators is cancelled before anything is multiplied.
    //The new numerator can then only share a divisor with g, which h takes out
    private fun addOrSubtract(f: Fraction, sign: Int) {
        val g = gcd(den, f.den)
        val n = addExact(multiplyExact(num, f.den / g), multiplyExact(f.num, den / g) * sign)
        val h = gcd(n, g)
        val d = multiplyExact(den / h, f.den / g)

        setValue(n / h, d)
    }

    fun add(f: Fraction) {
        addOrSubtract(f, 1)
    }

    fun subtract(f: Fraction) {
        addOrSubtract(f, -1)
    }

    fun multiply(f: Fraction) {
        //the divisors that would cancel are taken out of both sides before anything is multiplied
        val g1 = gcd(num, f.den)
        val g2 = gcd(f.num, den)
        val n = multiplyExact(num / g1, f.num / g2)
        val d = multiplyExact(den / g2, f.den / g1)

        setValue(n, d)
    }

    fun divide(f: Fraction) {
        if (f.isZero) {
            throw NumberFormatException("Division by zero")
        }

        val g1 = gcd(num, f.num)
        val g2 = gcd(f.den, den)
        var n = multiplyExact(num / g1, f.den / g2)
        var d = multiplyExact(den / g2, f.num / g1)

        if (d < 0L) {
            n = -n
            d = -d
        }

        setValue(n, d)
    }

    fun add(a: Int) {
        setValue(addExact(num, multiplyExact(a.toLong(), den)), den)
    }

    fun subtract(a: Int) {
        setValue(subtractExact(num, multiplyExact(a.toLong(), den)), den)
    }

    fun multiply(a: Int) {
        val g = gcd(a.toLong(), den)

        setValue(multiplyExact(num, a.toLong() / g), den / g)
    }

    fun divide(a: Int) {
        if (a == 0) {
            throw NumberFormatException("Division by zero")
        }

        val g = gcd(a.toLong(), num)
        var n = num / g
        var d = multiplyExact(den, a.toLong() / g)

        if (d < 0L) {
            n = -n
            d = -d
        }

        setValue(n, d)
    }

    operator fun plus(f: Number): Fraction {
        val result = copy()
        with (result) {
            when (f) {
                is Fraction -> {
                    add(f)
                }
                is Int -> {
                    add(f)
                }
                else -> {
                    throw Exception("Wrong parameter type")
                }
            }
        }
        return result
    }

    operator fun minus(f: Number): Fraction {
        val result = copy()
        with (result) {
            when (f) {
                is Fraction -> {
                    subtract(f)
                }
                is Int -> {
                    subtract(f)
                }
                else -> {
                    throw Exception("Wrong parameter type")
                }
            }
        }
        return result
    }

    operator fun times(f: Number): Fraction {
        val result = copy()
        with (result) {
            when (f) {
                is Fraction -> {
                    multiply(f)
                }
                is Int -> {
                    multiply(f)
                }
                else -> {
                    throw Exception("Wrong parameter type")
                }
            }
        }
        return result
    }

    operator fun div(f: Number): Fraction {
        val result = copy()
        with (result) {
            when (f) {
                is Fraction -> {
                    divide(f)
                }
                is Int -> {
                    divide(f)
                }
                else -> {
                    throw Exception("Wrong parameter type")
                }
            }
        }
        return result
    }

    //cancels the common divisor of num and den and keeps the sign in num
    fun simplify() {
        if (num == 0L) {
            den = 1
            return
        }

        if (den < 0L) {
            num *= -1
            den = abs(den)
        }

        val g = gcd(num, den)
        num /= g
        den /= g
    }

    fun toStringTruncated(): String {
        if (num == 0L) {
            return "0"
        }
        if (den == 1L) {
            return num.toString()
        }
        return toString()
    }

    override fun toString(): String {
        return "$num/$den"
    }

    fun toStringFactorized(): String {
        return (if (num < 0) "-" else "") + factorText(abs(num)) + "/" + factorText(den)
    }

    //prime factors of n joined by *, unlike IntList this keeps a factor above Int.MAX_VALUE
    private fun factorText(n: Long): String {
        if (n < 2L) {
            return n.toString()
        }

        var rest = n
        var s = ""
        var i = 2L

        while (i <= rest / i) {
            if (rest % i == 0L) {
                s += "$i*"
                rest /= i
            } else
                i++
        }

        return s + rest
    }

    companion object {
        fun valueOf(s: String): Fraction {
            try {
                return if (s.contains("/")) {
                    val elements = s.split("/").toTypedArray()
                    if (elements.size > 2)
                        throw NumberFormatException("Malformed fraction: '$s'")

                    val n: Int
                    val d: Int
                    n = elements[0].toInt()
                    d = elements[1].toInt()
                    Fraction(n, d)
                } else {
                    Fraction(s.toInt())
                }
            } catch (e: NumberFormatException) {
                throw NumberFormatException("Malformed fraction: '$s'")
            }
        }
    }

    operator fun compareTo(other: Int): Int {
        return num.compareTo(den * other)
    }

    operator fun compareTo(other: Double): Int {
        return (num.toDouble() / den).compareTo(other)
    }

    operator fun compareTo(other: Fraction): Int {
        val dif = this - other
        return dif.num.sign
    }

    override operator fun compareTo(other: Number): Int {
        return when(other) {
            is Fraction -> compareTo(other)
            is Int -> compareTo(other)
            is Double -> compareTo(other)

            else -> throw NotImplementedError()
        }
    }
}

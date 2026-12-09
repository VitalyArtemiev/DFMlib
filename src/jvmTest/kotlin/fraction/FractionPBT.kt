package fraction

import net.jqwik.api.*
import net.jqwik.api.constraints.IntRange
import net.jqwik.api.constraints.LongRange
import net.jqwik.api.constraints.Positive
import org.junit.jupiter.api.Assertions.*
import java.math.BigInteger
import kotlin.math.absoluteValue
import kotlin.math.sign

@PropertyDefaults(afterFailure = AfterFailureMode.SAMPLE_FIRST)
internal class FractionPBT {
    private val longMax = BigInteger.valueOf(Long.MAX_VALUE)

    @Provide
    fun fraction1(): Arbitrary<Fraction> =
        Combinators.combine(Arbitraries.integers().between(-100, 100),
            Arbitraries.integers().between(-100, 100).filter { i -> i != 0 })
            .`as` { a, b -> Fraction(a, b) }

    //factors are stored as Int, so numbers with a prime factor above Int.MAX_VALUE cannot be factorized
    @Property(seed = "1234567")
    fun factorizeIsCorrect(@ForAll @LongRange(min = 2, max = 2147483647L) i: Long) {
        val arr = factorize(i).toArray()

        val l = IntList(* arr.toIntArray())
        val prod = l.product()
        assertEquals(i, prod) { "$i : ${arr.toList()} = $prod\n${factorCache}" }
    }
    @Property(seed = "1234567")
    fun factorizeCachedIsCorrect(@ForAll @LongRange(min = 2, max = 2147483647L) i: Long) {
        val arr = factorizeCached(i)

        val l = IntList(* arr)
        val prod = l.product()

        assertEquals(i, prod) { "$i : ${arr.toList()} = $prod\n${factorCache}" }
    }

    @Property
    fun cachedFactorizeIsIdentical(@ForAll @LongRange(min = 2, max = 10000000) i: Long) {
        val expected = factorize(i).toArray().toIntArray()
        val actual = factorizeCached(i.absoluteValue)

        assertArrayEquals(expected, actual) { "$i:   ${expected.toList()}    ${actual.toList()}\n${factorCache}" }
    }

    @Property
    fun sumProps(@ForAll("fraction1") f1: Fraction, @ForAll("fraction1") f2: Fraction) {
        assertEquals(f1, f1 + f2 - f2, "f1: $f1    f2: $f2")

        assertEquals(f1, -(-f1), "f1: $f1 ")

        assertTrue((f1 - f1).isZero())

        if (f1 > f2) {
            assertTrue(f2 - f1 < 0)
        } else
        if (f1 < f2) {
            assertTrue(f2 - f1 > 0)
        }
    }

    @Property
    fun sumPropsInt(@ForAll("fraction1") f1: Fraction, @ForAll @IntRange(min = -100, max = +100) int: Int) {
        assertEquals(f1, f1 + int - int, "f1: $f1    int: $int")

        assertEquals(f1 + Fraction(int), f1 + int, "f1: $f1    int: $int")
        assertEquals(f1 - Fraction(int), f1 - int, "f1: $f1    int: $int")
    }

    @Property
    fun mulProps(@ForAll("fraction1") f1: Fraction, @ForAll("fraction1") f2: Fraction) {
        try {
            assertEquals(Fraction(1), f1 / f1, "f1: $f1")
        } catch (e: NumberFormatException) {
            println(e.message + "\nf1: $f1")
        }

        try {
            assertEquals(f1, f1 * f2 / f2, "f1: $f1    f2: $f2")
        } catch (e: NumberFormatException) {
            println(e.message + "\nf1: $f1    f2: $f2")
        }
    }

    @Property
    fun mulPropsInt(@ForAll("fraction1") f1: Fraction, @ForAll @IntRange(min = -100, max = +100) int: Int) {
        try {
            assertEquals(f1, f1 * int / int, "f1: $f1    int: $int")
        } catch (e: NumberFormatException) {
            println(e.message + "\nf1: $f1    int: $int")
        }

        assertEquals(f1 * Fraction(int), f1 * int, "f1: $f1    int: $int")

        try {
            assertEquals(f1 / Fraction(int), f1 / int, "f1: $f1    int: $int")
        } catch (e: NumberFormatException) {
            println(e.message + "\nf1: $f1    int: $int")
        }
    }

    //numerators and denominators over the whole range of Int, not only -100..100
    @Provide
    fun fractionFullIntRange(): Arbitrary<Fraction> =
        Combinators.combine(Arbitraries.integers(),
            Arbitraries.integers().filter { i -> i != 0 })
            .`as` { a, b -> Fraction(a, b) }

    @Property
    fun sumPropsFullIntRange(@ForAll("fractionFullIntRange") f1: Fraction, @ForAll("fractionFullIntRange") f2: Fraction) {
        assertEquals(f1, f1 + f2 - f2, "f1: $f1    f2: $f2")
    }

    @Property
    fun mulPropsFullIntRange(@ForAll("fractionFullIntRange") f1: Fraction, @ForAll("fractionFullIntRange") f2: Fraction) {
        if (!f2.isZero) {
            assertEquals(f1, f1 * f2 / f2, "f1: $f1    f2: $f2")
        }
    }

    //a fraction given exactly, with parts up to Long.MAX_VALUE: the constructors only take Ints
    @Provide
    fun longFraction(): Arbitrary<Pair<BigInteger, BigInteger>> =
        Combinators.combine(Arbitraries.longs().between(-Long.MAX_VALUE, Long.MAX_VALUE),
            Arbitraries.longs().between(1, Long.MAX_VALUE))
            .`as` { n, d -> BigInteger.valueOf(n) to BigInteger.valueOf(d) }

    //checked against exact arithmetic: a result that fits into two Longs is computed exactly,
    //one that does not fit is refused with ArithmeticException, as is the numerator Long.MIN_VALUE,
    //which cannot be negated. Addition and subtraction can also be refused when one of the
    //summands they multiply out does not fit
    @Property
    fun operationsAreExact(
        @ForAll("longFraction") x: Pair<BigInteger, BigInteger>,
        @ForAll("longFraction") y: Pair<BigInteger, BigInteger>
    ) {
        val (a, b) = x
        val (c, d) = y
        val fx = fractionOf(a, b)
        val fy = fractionOf(c, d)

        //the summands as addOrSubtract() forms them, from the reduced operands
        val fa = a.divide(a.gcd(b))
        val fb = b.divide(a.gcd(b))
        val fc = c.divide(c.gcd(d))
        val fd = d.divide(c.gcd(d))
        val g = fb.gcd(fd)
        val summand1 = fa.multiply(fd.divide(g))
        val summand2 = fc.multiply(fb.divide(g))

        checkExact("sum", { fx + fy }, a.multiply(d).add(c.multiply(b)), b.multiply(d),
            listOf(summand1, summand2, summand1.add(summand2)))
        checkExact("difference", { fx - fy }, a.multiply(d).subtract(c.multiply(b)), b.multiply(d),
            listOf(summand1, summand2, summand1.subtract(summand2)))
        checkExact("product", { fx * fy }, a.multiply(c), b.multiply(d))
        if (c.signum() != 0) {
            checkExact("quotient", { fx / fy }, a.multiply(d), b.multiply(c))
        }
    }

    private fun fractionOf(n: BigInteger, d: BigInteger): Fraction {
        val g = n.gcd(d)

        return Fraction().apply {
            num = n.divide(g).toLong()
            den = d.divide(g).toLong()
        }
    }

    private fun checkExact(
        name: String,
        op: () -> Fraction,
        exactN: BigInteger,
        exactD: BigInteger,
        intermediates: List<BigInteger> = listOf()
    ) {
        val g = exactN.gcd(exactD)
        var expectedN = exactN.divide(g)
        var expectedD = exactD.divide(g)

        if (expectedD.signum() < 0) {
            expectedN = expectedN.negate()
            expectedD = expectedD.negate()
        }

        val fits = expectedN.abs() <= longMax && expectedD <= longMax
        val mayBeRefused = intermediates.any { it.abs() > longMax }

        val result = try {
            op()
        } catch (e: ArithmeticException) {
            if (fits && !mayBeRefused) {
                fail<Nothing>("$name: refused although the result $expectedN/$expectedD fits: ${e.message}")
            }

            return
        }

        if (!fits) {
            fail<Nothing>("$name: accepted although the result $expectedN/$expectedD does not fit: $result")
        }

        assertEquals("$expectedN/$expectedD", result.toString(), name)
    }

    @Property
    fun compareToInt(@ForAll("fraction1") f: Fraction, @ForAll i: Int) {
        if (f.num > f.den) {
            assertTrue(f > 1.absoluteValue * f.sign)
        }

        val frac = Fraction(i)
        assertEquals(f > i, f > frac, "$f > $i   $f > $frac")
    }

    @Property
    fun comparisonInversible(@ForAll("fraction1") f1: Fraction, @ForAll("fraction1") f2: Fraction) {
        assertEquals((f1 < f2), (f2 > f1), "$f1 < $f2")

    }

    @Property
    fun comparisonIsCorrect(@ForAll("fraction1") f: Fraction, @ForAll i: Int) {
        assertEquals(f.compareTo(Fraction(i)), f.compareTo(i), "$f <=> $i")

        assertEquals(f.compareTo(i).sign, f.compareTo(i.toDouble()).sign, "$f <=> $i")
    }
}
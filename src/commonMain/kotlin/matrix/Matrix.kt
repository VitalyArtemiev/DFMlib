package matrix

import fraction.*
import kotlin.math.abs
import kotlin.math.pow

enum class MatrixMode { mDouble, mFraction }

open class MatrixException(msg: String): Exception(msg)
class LinearDependence(msg: String): MatrixException(msg)

class Matrix {
    var a: Array2D
    var mode: MatrixMode
    var rows: Int
    var cols: Int

    var precision = 100000

    constructor(r: Int, c: Int, m: MatrixMode = MatrixMode.mDouble) {
        rows = r
        cols = c
        mode = m

        a = when (mode) {
            MatrixMode.mDouble -> {
                Array2DDouble(rows, cols)
            }
            MatrixMode.mFraction -> {
                Array2DFraction(rows, cols)
            }
        }
    }

    constructor(s: String) {
        val lines = s.dropLastWhile { it == '\n' }.split("\n")
        rows = lines.size
        cols = lines[0].dropLastWhile { it == '\t' || it == ' ' }
            .replace("\\s+".toRegex(), " ").split(" ", "\t").size

        if (s.contains("/")) {
            mode = MatrixMode.mFraction
            a = Array2DFraction(rows, cols)

            for ((i, line) in lines.withIndex()) {
                val elements = line.dropLastWhile { it == '\t' || it == ' ' }
                    .replace("\\s+".toRegex(), " ").split(" ", "\t")

                if (elements.size != cols)
                    throw MatrixException("Invalid matrix: malformed columns")

                for ((j, element) in elements.withIndex()) {
                    a[i, j] = Fraction.valueOf(element)
                }
            }
        } else {
            mode = MatrixMode.mDouble
            a = Array2DDouble(rows, cols)

            for ((i, line) in lines.withIndex()) {
                val elements = line.dropLastWhile { it == '\t' || it == ' ' }
                    .replace("\\s+".toRegex(), " ").split(" ", "\t")

                if (elements.size != cols)
                    throw MatrixException("Invalid matrix: malformed columns")

                for ((j, element) in elements.withIndex()) {
                    a[i, j] = element.toDouble()
                }
            }
        }
    }

    override operator fun equals(other: Any?): Boolean {
        return if (other is Matrix) {
            require(mode == other.mode) { "Matrix mode mismatch" }

            if (other.rows != rows || other.cols != cols)
                return false

            for (i in 0 until rows) {
                for (j in 0 until cols) {
                    if (other.a[i, j] != a[i, j]) {
                        return false
                    }
                }
            }
            true
        } else
            false
    }

    override fun hashCode(): Int {
        return toString().hashCode()
    }

    operator fun get(i: Int): Any {
        return a[i]
    }

    operator fun get(i: Int, j: Int): Number {
        return a[i, j]
    }

    operator fun set(i: Int, j: Int, v: Number) {
        a[i, j] = v
    }

    fun swapRow(r1: Int, r2: Int) {
        val t = a[r2]
        a[r2] = a[r1]
        a[r1] = t
    }

    fun copy(): Matrix {
        val result = Matrix(rows, cols, mode)

        result.a = a.copy()
        return result
    }

    override fun toString(): String {
        var s = ""

        for (i in 0 until rows) {
            for (j in 0 until cols)
                s += a[i, j].toString() + ' '
            s = s.dropLast(1)
            s += '\n'
        }
        s = s.dropLast(1)
        return s
    }

    fun toStringFancy(): String {
        var s = "\n"

        for (i in 0 until rows) {
            s += '|'

            for (j in 0 until cols)
                s += a[i, j].toString() + ' '
            s = s.dropLast(1)

            s += "|\n"
        }
        return s + '\n'
    }

    fun toFractionMatrix(): Matrix {
        if (mode == MatrixMode.mFraction)
            return copy()

        val fm = Matrix(rows, cols, MatrixMode.mFraction)

        for (i in 0 until rows)
            for (j in 0 until cols) {
                val iPart = (a[i, j] as Double).toInt()
                var fPart = a[i, j] as Double - iPart//todo: write own number operator?
                if (fPart == 0.0) {
                    fm.a[i, j] = Fraction(iPart, 1)
                } else {
                    var k = 0
                    while (fPart != fPart.toInt().toDouble()) {
                        fPart *= 10
                        k++
                    }

                    val den: Int = 10.0.pow(k).toInt()
                    val num = fPart.toInt() + den * iPart

                    fm.a[i, j] = Fraction(num, den)
                }
            }
        return fm
    }

    operator fun unaryMinus(): Matrix {
        val result = Matrix(rows, cols, mode)

        for (i in 0 until result.rows) {
            for (j in 0 until result.cols) {
                result.a[i, j] = -a[i, j]
            }
        }
        return result
    }

    operator fun plus(m: Matrix): Matrix {
        require(mode == m.mode) { "Matrix mode mismatch" }
        require(rows == m.rows && cols == m.cols) { "Matrix size mismatch during sum" }

        val result = copy()

        for (i in 0 until rows)
            for (j in 0 until cols) {
                result.a[i, j] += m[i, j]
            }
        return result
    }

    operator fun plus(n: Number): Matrix {
        val result = copy()

        for (i in 0 until rows)
            for (j in 0 until cols) {
                result.a[i, j] += n
            }
        return result
    }

    operator fun minus(m: Matrix): Matrix {
        require(mode == m.mode) { "Matrix mode mismatch" }
        require(rows == m.rows && cols == m.cols) { "Matrix size mismatch during sum" }

        val result = copy()

        for (i in 0 until rows)
            for (j in 0 until cols) {
                result.a[i, j] -= m[i, j]
            }
        return result
    }

    operator fun minus(n: Number): Matrix {
        val result = copy()

        for (i in 0 until rows)
            for (j in 0 until cols) {
                result.a[i, j] -= n
            }
        return result
    }

    operator fun times(m: Matrix): Matrix {
        require(mode == m.mode) { "Matrix mode mismatch" }
        require(cols == m.rows) { "Matrix dimension mismatch" }

        val result = Matrix(rows, m.cols, mode)

        for (i in 0 until result.rows) {
            for (j in 0 until result.cols) {
                result[i, j] = initNumber()
                for (k in 0 until cols) {
                    result[i, j] += a[i, k] * m[k, j]
                }
            }
        }

        return result
    }

    operator fun times(n: Number): Matrix {
        val result = copy()

        for (i in 0 until rows)
            for (j in 0 until cols)
                result.a[i, j] *= n

        return result
    }

    fun pow(n: Int): Matrix {
        require(cols == rows) { "Square matrix required, instead:\n ${this}" }

        if (n < 0)
            return inv().pow(-n.toLong())

        return pow(n.toLong())
    }

    //exponentiation by squaring takes between log2(e) and 2 * log2(e) multiplications instead of e - 1.
    //The result starts as a copy instead of the identity, so that -0.0 stays -0.0
    private fun pow(e: Long): Matrix {
        if (e == 0L)
            return identity(rows, mode)

        var base = copy()
        var result = base
        var exponent = e - 1

        while (exponent > 0) {
            if (exponent % 2 == 1L) {
                result = result * base
            }

            exponent /= 2

            if (exponent > 0) {
                base = base * base
            }
        }

        return result
    }

    fun initNumber(v: Int = 0): Number {
        return when (mode) {
            MatrixMode.mDouble -> {
                v.toDouble() //as Double - no cast needed
            }
            MatrixMode.mFraction -> {
                Fraction(v, 1)
            }
        }
    }

    fun decomposeLUP(): Triple<Matrix, Matrix, Matrix> { //todo: turns out, it's really inefficient to represent this as three matrices - can combine L and U into one, modify p into list
        require(cols == rows) { "Square matrix required, instead:\n ${this}" }

        val L = identity(rows, mode)

        var A = copy()

        var P = identity(rows, mode)

        for (n in 0 until rows) {
            //the row holding the pivot
            var pivot = n

            if (mode == MatrixMode.mDouble) {
                //floating point elimination leaves rounding residue instead of zeros,
                //so the largest element in the column is the reliable pivot
                for (i in n + 1 until rows) {
                    if (abs(A[i, n] as Double) > abs(A[pivot, n] as Double)) {
                        pivot = i
                    }
                }
            } else {
                while (pivot < rows && A[pivot, n].isZero()) {
                    pivot++
                }
            }

            if (pivot == rows || A[pivot, n].isZero()) {
                throw LinearDependence("Matrix cannot be decomposed:${this.toStringFancy()}")
            }

            if (pivot != n) {
                P.swapRow(n, pivot)
                A.swapRow(n, pivot)

                //the multipliers found in the previous columns must follow their rows
                for (k in 0 until n) {
                    val t = L[n, k]
                    L[n, k] = L[pivot, k]
                    L[pivot, k] = t
                }
            }

            val Ln = identity(rows, mode)

            for (i in n+1 until rows) {
                val l = A[i, n] / A[n, n]

                Ln[i, n] = - l

                L[i, n] = l
            }
            A = Ln * A
        }

        val U = A

        return Triple(L, U, P)
    }

    fun det(): Number {
        check(cols == rows) { "Square matrix required" }

        var result = try {
            val (_, u, p) = decomposeLUP()

            var r = initNumber(1)
            for (i in 0 until cols) {
                r *= u[i, i]
            }

            if (!isEvenPermutation(p)) { //number of row swaps is odd
                r *= (-1)
            }

            r
        } catch (e: LinearDependence) {
            println(e.message)

            initNumber()
        }

        return if (mode == MatrixMode.mDouble) {
            if (result == -0.0) //apparently -0.0 != +0.0 but only sometimes
                result = 0.0

            (result as Double).round(precision)
        } else
            result as Fraction
    }

    fun inv(): Matrix {
        val N = rows
        val IA = Matrix(rows, cols, mode)

        val A = this
        val (L, U, P) = decomposeLUP()

        for (j in 0 until N) {
            for (i in 0 until N) {
                IA[i, j] = P[i, j]

                for (k in 0 until i)
                    IA[i, j] -= L[i, k] * IA[k, j]
            }
            for (i in N - 1 downTo 0) {
                for (k in i + 1 until N)
                    IA[i, j] -= U[i, k] * IA[k, j]

                IA[i, j] /= U[i, i]
            }
        }

        return IA
    }

    fun pinv() {

    }

    fun transpose(): Matrix {
        val result = Matrix(cols, rows, mode)

        for (i in 0 until result.rows) {
            for (j in 0 until result.cols) {
                result.a[i, j] = a[j, i]
            }
        }
        return result
    }

    fun sum(): Number {
        var sum = initNumber()
        for (i in 0 until rows) {
            for (j in 0 until cols) {
                sum += this[i, j]
            }
        }

        return sum
    }

    fun mean(): Number {
        return sum() / (rows * cols)
    }

    fun roundToPrecision(): Matrix {
        if (mode == MatrixMode.mFraction) {
            return this
        }

        for (i in 0 until rows) {
            for (j in 0 until cols) {
                this[i, j] = (this[i, j] as Double).round(precision)
                if (this[i, j] == -0.0) {
                    this[i, j] = 0.0
                }
            }
        }

        return this
    }
}

fun identity(size: Int, mode: MatrixMode): Matrix {
    val m = Matrix(size, size, mode)

    for (i in 0 until size) {
        m[i, i] = m.initNumber(1)
    }
    return m
}

//a permutation of n elements with c cycles is n - c swaps
private fun isEvenPermutation(p: Matrix): Boolean {
    val seen = BooleanArray(p.rows)
    var cycles = 0
    for (i in 0 until p.rows) {
        if (seen[i]) {
            continue
        }

        cycles++
        var row = i
        while (!seen[row]) {
            seen[row] = true
            row = (0 until p.cols).first { col -> !p[row, col].isZero() }
        }
    }

    return (p.rows - cycles) % 2 == 0
}

fun forwardSubstitution(LT: Matrix, b: Matrix): Matrix {
    //todo: require(LT is lower triangular)
    val x = Matrix(b.rows, 1, b.mode)

    x[0, 0] = b[0, 0] / LT[0, 0]

    for (i in 1 until b.rows) {
        var s = LT.initNumber()
        for (j in 0 until i) {
            s += LT[i, j] * x[j, 0]
        }

        x[i, 0] = (b[i, 0] - s) / LT[i, i]
    }

    return x
}

fun backwardSubstitution(UT: Matrix, b: Matrix): Matrix {
    //todo: require(UT is upper triangular)
    val x = Matrix(b.rows, 1, b.mode)

    val m = b.rows - 1

    x[m, 0] = b[m, 0] / UT[m, m]

    for (i in m - 1 downTo 0) {
        var s = UT.initNumber()
        for (j in i until UT.cols) {
            s += UT[i, j] * x[j, 0]
        }

        x[i, 0] = (b[i, 0] - s) / UT[i, i]
    }

    return x
}

fun linSolve(A: Matrix, b: Matrix): Matrix {
    require(A.mode == b.mode) { "Matrix mode mismatch" }
    require(A.rows == b.rows) { "Matrix size mismatch" }
    require(A.rows == A.cols) { "Matrix size mismatch" }

    println("decompose")
    val (L, U, P) = A.decomposeLUP()
    println("decompose done")

    val y = forwardSubstitution(L, P * b)
    val x = backwardSubstitution(U, y)

    return x
}

fun printMatrices(vararg matrices: Matrix): String {
    var result = "\n"
    var maxRow = 0
    for (m in matrices) {
        if (m.rows > maxRow) {
            maxRow = m.rows
        }
    }

    for (i in 0 until maxRow) {
        for (m in matrices) {
            if (i < m.rows) {
                var s = ""
                for (j in 0 until m.cols) {
                    s += m[i, j].toString() + " "
                }
                result += s + "\t"
            } else {
                result += "    ".repeat(m.cols) + "\t"
            }
        }
        result += "\n"
    }
    return result + "\n"
}
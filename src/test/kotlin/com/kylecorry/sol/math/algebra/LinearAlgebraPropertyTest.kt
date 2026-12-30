package com.kylecorry.sol.math.algebra

import com.kylecorry.lynx.checkProperty
import com.kylecorry.lynx.edgeFloat
import com.kylecorry.sol.math.Vector
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

class LinearAlgebraPropertyTest {

    // The dominant diagonal keeps the matrix well conditioned
    private fun Random.matrix(size: Int): Array<FloatArray> {
        return Array(size) { row ->
            FloatArray(size) { column ->
                val value = edgeFloat(-5f, 5f)
                if (row == column) value + 30 else value
            }
        }
    }

    @Test
    fun linearSystemsAreSolved() {
        checkProperty(100, seed = 1, generate = {
            val size = nextInt(1, 6)
            // Shuffled rows require pivoting
            val a = matrix(size).toList().shuffled(this).toTypedArray()
            a to FloatArray(size) { edgeFloat(-10f, 10f) }
        }) { (a, x) ->
            val b = FloatArray(x.size) { row -> x.indices.map { a[row][it] * x[it] }.sum() }
            val solved = LinearAlgebra.solveLinear(Matrix.create(a), Vector(b))
            x.indices.all { abs(solved[it] - x[it]) < 1e-2f }
        }
    }

    @Test
    fun inverseTimesTheMatrixIsIdentity() {
        checkProperty(50, seed = 1, generate = { matrix(nextInt(1, 6)) }) { a ->
            val matrix = Matrix.create(a)
            val product = LinearAlgebra.dot(matrix, LinearAlgebra.inverse(matrix))
            a.indices.all { row ->
                a.indices.all { column -> abs(product[row, column] - if (row == column) 1f else 0f) < 1e-3f }
            }
        }
    }

    @Test
    fun symmetricMatricesAreDecomposed() {
        checkProperty(100, seed = 1, generate = {
            val size = nextInt(1, 7)
            // Small integers produce repeated and zero eigenvalues
            val half = Array(size) { DoubleArray(size) { nextInt(-3, 4).toDouble() } }
            Array(size) { row -> DoubleArray(size) { half[row][it] + half[it][row] } }
        }) { matrix ->
            val (values, vectors) = SymmetricEigen.decompose(matrix)
            val indices = matrix.indices
            indices.all { i ->
                val isEigenvector = indices.all { row ->
                    abs(indices.sumOf { matrix[row][it] * vectors[i][it] } - values[i] * vectors[i][row]) < 1e-8
                }
                val isOrthonormal = indices.all { j ->
                    abs(indices.sumOf { vectors[i][it] * vectors[j][it] } - if (i == j) 1.0 else 0.0) < 1e-8
                }
                isEigenvector && isOrthonormal
            }
        }
    }
}

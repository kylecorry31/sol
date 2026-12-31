package com.kylecorry.sol.math.algebra

import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyList
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import com.kylecorry.sol.math.Vector
import com.kylecorry.sol.tests.anyShuffled
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * Solving, inverting, and decomposing matrices.
 * Generated: well conditioned square matrices up to 5 wide, and symmetric matrices of small integers up to 6 wide.
 */
class LinearAlgebraPropertyTest {

    private data class LinearSystem(val a: List<List<Float>>, val x: List<Float>) {
        val matrix get() = Matrix.create(a.map { it.toFloatArray() }.toTypedArray())
        val b get() = a.map { row -> x.indices.map { row[it] * x[it] }.sum() }
    }

    // The dominant diagonal keeps the matrix well conditioned
    private fun anyMatrix(size: Int) = anyValue {
        List(size) { row ->
            List(size) { column ->
                val value = anyFloat(-5f, 5f).value
                if (row == column) value + 30 else value
            }
        }
    }

    private fun anySquareMatrix() = anyValue { anyMatrix(anyInt(1, 5).value).value }

    // The rows are shuffled so that solving requires pivoting
    private fun anyLinearSystem() = anyValue {
        val size = anyInt(1, 5).value
        LinearSystem(anyShuffled(anyMatrix(size).value).value, anyList(anyFloat(-10f, 10f), size..size).value)
    }

    // Small integers produce repeated and zero eigenvalues
    private fun anySymmetricMatrix() = anyValue {
        val size = anyInt(1, 6).value
        val half = List(size) { List(size) { anyInt(-3, 3).value.toDouble() } }
        List(size) { row -> List(size) { half[row][it] + half[it][row] } }
    }

    private fun decompose(matrix: List<List<Double>>) =
        SymmetricEigen.decompose(matrix.map { it.toDoubleArray() }.toTypedArray())

    @Test
    fun `the solution of a linear system is the values it was made from`() {
        checkThat(anyLinearSystem()).satisfies { system ->
            val solved = LinearAlgebra.solveLinear(system.matrix, Vector(system.b.toFloatArray()))
            system.x.indices.all { abs(solved[it] - system.x[it]) < 1e-2f }
        }
    }

    @Test
    fun `a matrix times its inverse is the identity`() {
        checkThat(anySquareMatrix()).satisfies { a ->
            val matrix = Matrix.create(a.map { it.toFloatArray() }.toTypedArray())
            val product = LinearAlgebra.dot(matrix, LinearAlgebra.inverse(matrix))
            a.indices.all { row ->
                a.indices.all { column -> abs(product[row, column] - if (row == column) 1f else 0f) < 1e-3f }
            }
        }
    }

    @Test
    fun `decomposing a symmetric matrix gives its eigenvectors`() {
        checkThat(anySymmetricMatrix()).satisfies { matrix ->
            val (values, vectors) = decompose(matrix)
            matrix.indices.all { i ->
                matrix.indices.all { row ->
                    val product = matrix.indices.sumOf { matrix[row][it] * vectors[i][it] }
                    abs(product - values[i] * vectors[i][row]) < 1e-8
                }
            }
        }
    }

    @Test
    fun `the eigenvectors of a symmetric matrix are orthonormal`() {
        checkThat(anySymmetricMatrix()).satisfies { matrix ->
            val vectors = decompose(matrix).second
            matrix.indices.all { i ->
                matrix.indices.all { j ->
                    val product = matrix.indices.sumOf { vectors[i][it] * vectors[j][it] }
                    abs(product - if (i == j) 1.0 else 0.0) < 1e-8
                }
            }
        }
    }
}

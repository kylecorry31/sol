package com.kylecorry.sol.math.algebra

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseFloat
import com.kylecorry.lynx.everySample
import com.kylecorry.sol.math.Vector
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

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
    private fun Random.matrix(size: Int): List<List<Float>> {
        return List(size) { row ->
            List(size) { column ->
                val value = edgeCaseFloat(-5f, 5f)
                if (row == column) value + 30 else value
            }
        }
    }

    // The rows are shuffled so that solving requires pivoting
    private fun Random.system(): LinearSystem {
        val size = nextInt(1, 6)
        return LinearSystem(matrix(size).shuffled(this), List(size) { edgeCaseFloat(-10f, 10f) })
    }

    // Small integers produce repeated and zero eigenvalues
    private fun Random.symmetricMatrix(): List<List<Double>> {
        val size = nextInt(1, 7)
        val half = List(size) { List(size) { nextInt(-3, 4).toDouble() } }
        return List(size) { row -> List(size) { half[row][it] + half[it][row] } }
    }

    private fun decompose(matrix: List<List<Double>>) =
        SymmetricEigen.decompose(matrix.map { it.toDoubleArray() }.toTypedArray())

    @Test
    fun `the solution of a linear system is the values it was made from`() {
        checkThat(everySample(100) { system() }).satisfies { system ->
            val solved = LinearAlgebra.solveLinear(system.matrix, Vector(system.b.toFloatArray()))
            system.x.indices.all { abs(solved[it] - system.x[it]) < 1e-2f }
        }
    }

    @Test
    fun `a matrix times its inverse is the identity`() {
        checkThat(everySample(50) { matrix(nextInt(1, 6)) }).satisfies { a ->
            val matrix = Matrix.create(a.map { it.toFloatArray() }.toTypedArray())
            val product = LinearAlgebra.dot(matrix, LinearAlgebra.inverse(matrix))
            a.indices.all { row ->
                a.indices.all { column -> abs(product[row, column] - if (row == column) 1f else 0f) < 1e-3f }
            }
        }
    }

    @Test
    fun `decomposing a symmetric matrix gives its eigenvectors`() {
        checkThat(everySample(100) { symmetricMatrix() }).satisfies { matrix ->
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
        checkThat(everySample(100) { symmetricMatrix() }).satisfies { matrix ->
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

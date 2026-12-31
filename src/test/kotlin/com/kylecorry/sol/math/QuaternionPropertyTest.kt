package com.kylecorry.sol.math

import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.edgeCaseFloat
import com.kylecorry.lynx.everySample
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * Rotating vectors with quaternions.
 * Generated: rotations from Euler angles, often in steps of 45 degrees, and vectors up to 10 long on each axis.
 */
class QuaternionPropertyTest {

    // A fifth of the rotations point straight up or down, where Euler angles are degenerate
    private fun Random.quaternion(): Quaternion {
        val pitch = if (nextInt(5) == 0) listOf(-90f, 90f).random(this) else angle(90)
        return Quaternion.from(Euler(angle(180), pitch, angle(180)))
    }

    private fun Random.angle(limit: Int): Float {
        return if (nextBoolean()) (nextInt(-limit / 45, limit / 45 + 1) * 45).toFloat()
        else edgeCaseFloat(-limit.toFloat(), limit.toFloat())
    }

    private fun Random.vector() = Vector3(edgeCaseFloat(-10f, 10f), edgeCaseFloat(-10f, 10f), edgeCaseFloat(-10f, 10f))

    private fun isNear(a: Vector3, b: Vector3, tolerance: Float = 1e-2f) = (a - b).magnitude() < tolerance

    private val interpolators = listOf<(Quaternion, Quaternion, Float) -> Quaternion>(
        { a, b, t -> a.slerp(b, t) },
        { a, b, t -> a.lerp(b, t) }
    )

    @Test
    fun `rotation does not change the length of a vector`() {
        checkThat(everySample(500) { quaternion() to vector() }).satisfies { (q, v) ->
            abs(q.rotate(v).magnitude() - v.magnitude()) < 1e-3f
        }
    }

    @Test
    fun `the inverse undoes a rotation`() {
        checkThat(everySample(500) { quaternion() to vector() }).satisfies { (q, v) ->
            isNear(q.inverse().rotate(q.rotate(v)), v)
        }
    }

    @Test
    fun `multiplying quaternions composes their rotations`() {
        checkThat(everySample(500) { Triple(quaternion(), quaternion(), vector()) }).satisfies { (a, b, v) ->
            isNear((a * b).rotate(v), a.rotate(b.rotate(v)))
        }
    }

    @Test
    fun `subtracting no rotation changes nothing`() {
        checkThat(everySample(500) { quaternion() to vector() }).satisfies { (q, v) ->
            isNear(q.rotate(v), q.subtractRotation(Quaternion.zero).rotate(v))
        }
    }

    // Euler angles lose precision near straight up and down
    @Test
    fun `Euler angles describe the same rotation`() {
        checkThat(everySample(500) { quaternion() to vector() }).satisfies { (q, v) ->
            isNear(Quaternion.from(q.toEuler()).rotate(v), q.rotate(v), 5e-2f)
        }
    }

    @Test
    fun `interpolation starts and ends on the inputs`() {
        checkThat(everySample(500) { Triple(quaternion(), quaternion(), vector()) }).satisfies { (a, b, v) ->
            interpolators.all { interpolate ->
                isNear(interpolate(a, b, 0f).rotate(v), a.rotate(v)) &&
                    isNear(interpolate(a, b, 1f).rotate(v), b.rotate(v))
            }
        }
    }

    @Test
    fun `halfway between two rotations is a rotation`() {
        checkThat(everySample(500) { quaternion() to quaternion() }).satisfies { (a, b) ->
            interpolators.all { abs(it(a, b, 0.5f).magnitude() - 1) < 1e-3f }
        }
    }
}

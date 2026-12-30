package com.kylecorry.sol.math

import com.kylecorry.lynx.checkProperty
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

class QuaternionPropertyTest {

    private fun Random.quaternion(): Quaternion {
        // Includes straight up and down, where Euler angles are degenerate
        return Quaternion.from(
            Euler(angle(180), if (nextInt(5) == 0) listOf(-90f, 90f).random(this) else angle(90), angle(180))
        )
    }

    private fun Random.angle(limit: Int): Float {
        return if (nextBoolean()) (nextInt(-limit / 45, limit / 45 + 1) * 45).toFloat()
        else nextDouble(-limit.toDouble(), limit.toDouble()).toFloat()
    }

    private fun Random.vector() = Vector3(
        nextDouble(-10.0, 10.0).toFloat(),
        nextDouble(-10.0, 10.0).toFloat(),
        nextDouble(-10.0, 10.0).toFloat()
    )

    private fun isNear(a: Vector3, b: Vector3, tolerance: Float = 1e-2f) = (a - b).magnitude() < tolerance

    @Test
    fun rotationPreservesLengthAndCanBeInverted() {
        checkProperty(5000, seed = 1, generate = { quaternion() to vector() }) { (q, v) ->
            val rotated = q.rotate(v)
            abs(rotated.magnitude() - v.magnitude()) < 1e-3f && isNear(q.inverse().rotate(rotated), v)
        }
    }

    @Test
    fun multiplicationComposesRotations() {
        checkProperty(5000, seed = 1, generate = { Triple(quaternion(), quaternion(), vector()) }) { (a, b, v) ->
            isNear((a * b).rotate(v), a.rotate(b.rotate(v))) && isNear(b.rotate(v), b.subtractRotation(Quaternion.zero).rotate(v))
        }
    }

    @Test
    fun eulerAnglesRoundTrip() {
        checkProperty(5000, seed = 1, generate = { quaternion() to vector() }) { (q, v) ->
            isNear(Quaternion.from(q.toEuler()).rotate(v), q.rotate(v), 5e-2f)
        }
    }

    @Test
    fun interpolationStartsAndEndsOnTheInputs() {
        checkProperty(5000, seed = 1, generate = { Triple(quaternion(), quaternion(), vector()) }) { (a, b, v) ->
            listOf(
                { t: Float -> a.slerp(b, t) },
                { t: Float -> a.lerp(b, t) }
            ).all { interpolate ->
                isNear(interpolate(0f).rotate(v), a.rotate(v)) && isNear(interpolate(1f).rotate(v), b.rotate(v)) &&
                    abs(interpolate(0.5f).magnitude() - 1) < 1e-3f
            }
        }
    }
}

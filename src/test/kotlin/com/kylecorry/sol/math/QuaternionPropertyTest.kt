package com.kylecorry.sol.math

import com.kylecorry.lynx.anyBoolean
import com.kylecorry.lynx.anyFloat
import com.kylecorry.lynx.anyInt
import com.kylecorry.lynx.anyOf
import com.kylecorry.lynx.anyPair
import com.kylecorry.lynx.anyTriple
import com.kylecorry.lynx.anyValue
import com.kylecorry.lynx.anyWeighted
import com.kylecorry.lynx.checkThat
import com.kylecorry.lynx.value
import org.junit.jupiter.api.Test
import kotlin.math.abs

/**
 * Rotating vectors with quaternions.
 * Generated: rotations from Euler angles, often in steps of 45 degrees, and vectors up to 10 long on each axis.
 */
class QuaternionPropertyTest {

    // A fifth of the rotations point straight up or down, where Euler angles are degenerate
    private fun anyQuaternion() = anyValue {
        val pitch = anyWeighted(4 to anyAngle(90), 1 to anyOf(-90f, 90f)).value
        Quaternion.from(Euler(anyAngle(180).value, pitch, anyAngle(180).value))
    }

    private fun anyAngle(limit: Int) = anyValue {
        if (anyBoolean().value) (anyInt(-limit / 45, limit / 45).value * 45).toFloat()
        else anyFloat(-limit.toFloat(), limit.toFloat()).value
    }

    private fun anyVector() = anyValue {
        val component = anyFloat(-10f, 10f)
        Vector3(component.value, component.value, component.value)
    }

    private fun isNear(a: Vector3, b: Vector3, tolerance: Float = 1e-2f) = (a - b).magnitude() < tolerance

    private val interpolators = listOf<(Quaternion, Quaternion, Float) -> Quaternion>(
        { a, b, t -> a.slerp(b, t) },
        { a, b, t -> a.lerp(b, t) }
    )

    @Test
    fun `rotation does not change the length of a vector`() {
        checkThat(anyPair(anyQuaternion(), anyVector())).satisfies { q, v ->
            abs(q.rotate(v).magnitude() - v.magnitude()) < 1e-3f
        }
    }

    @Test
    fun `the inverse undoes a rotation`() {
        checkThat(anyPair(anyQuaternion(), anyVector())).satisfies { q, v ->
            isNear(q.inverse().rotate(q.rotate(v)), v)
        }
    }

    @Test
    fun `multiplying quaternions composes their rotations`() {
        checkThat(anyTriple(anyQuaternion(), anyQuaternion(), anyVector())).satisfies { a, b, v ->
            isNear((a * b).rotate(v), a.rotate(b.rotate(v)))
        }
    }

    @Test
    fun `subtracting no rotation changes nothing`() {
        checkThat(anyPair(anyQuaternion(), anyVector())).satisfies { q, v ->
            isNear(q.rotate(v), q.subtractRotation(Quaternion.zero).rotate(v))
        }
    }

    // Euler angles lose precision near straight up and down
    @Test
    fun `Euler angles describe the same rotation`() {
        checkThat(anyPair(anyQuaternion(), anyVector())).satisfies { q, v ->
            isNear(Quaternion.from(q.toEuler()).rotate(v), q.rotate(v), 5e-2f)
        }
    }

    @Test
    fun `interpolation starts and ends on the inputs`() {
        checkThat(anyTriple(anyQuaternion(), anyQuaternion(), anyVector())).satisfies { a, b, v ->
            interpolators.all { interpolate ->
                isNear(interpolate(a, b, 0f).rotate(v), a.rotate(v)) &&
                    isNear(interpolate(a, b, 1f).rotate(v), b.rotate(v))
            }
        }
    }

    @Test
    fun `halfway between two rotations is a rotation`() {
        checkThat(anyPair(anyQuaternion(), anyQuaternion())).satisfies { a, b ->
            interpolators.all { abs(it(a, b, 0.5f).magnitude() - 1) < 1e-3f }
        }
    }
}

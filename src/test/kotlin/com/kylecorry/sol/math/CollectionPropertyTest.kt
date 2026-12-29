package com.kylecorry.sol.math

import com.kylecorry.lynx.checkStateMachine
import com.kylecorry.lynx.verifyForAll
import org.junit.jupiter.api.Test

class CollectionPropertyTest {

    @Test
    fun ringBufferKeepsTheMostRecentValues() {
        verifyForAll(0..5) { capacity ->
            checkStateMachine(
                iterations = 50,
                seed = 1,
                model = { ArrayDeque<Int>() },
                system = { RingBuffer<Int>(capacity) },
                generate = { if (nextInt(10) == 0) null else nextInt(100) }
            ) { model, buffer, value ->
                if (value == null) {
                    model.clear()
                    buffer.clear()
                } else {
                    buffer.add(value)
                    model.addLast(value)
                    while (model.size > capacity) model.removeFirst()
                }
                buffer.toList() == model.toList() && buffer.size == model.size &&
                    buffer.isFull() == (model.size == capacity)
            }
            true
        }
    }
}

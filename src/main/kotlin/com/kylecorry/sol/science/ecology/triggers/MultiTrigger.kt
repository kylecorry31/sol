package com.kylecorry.sol.science.ecology.triggers

import com.kylecorry.sol.science.ecology.LifecycleEventFactors

class MultiTrigger(
    private vararg val triggers: LifecycleEventTrigger,
    private val any: Boolean = false
) : LifecycleEventTrigger {
    override fun isTriggered(factors: LifecycleEventFactors): Boolean {
        // Triggers can accumulate, so all of them need to be evaluated
        val results = triggers.map { it.isTriggered(factors) }
        return if (any) {
            results.any { it }
        } else {
            results.all { it }
        }
    }

    override fun reset() {
        triggers.forEach { it.reset() }
    }
}

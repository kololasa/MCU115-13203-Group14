package com.example.accountingprogram

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local thread-safe feature flags controlling gradual XML-to-Compose rollout.
 * Defaults to false so legacy XML remains active until explicitly enabled.
 */
object ComposeMigrationFlags {
    private val mainActivityComposeEnabled = AtomicBoolean(false)

    fun isMainActivityComposeEnabled(): Boolean = mainActivityComposeEnabled.get()

    fun setMainActivityComposeEnabled(enabled: Boolean) {
        mainActivityComposeEnabled.set(enabled)
    }

    fun reset() {
        mainActivityComposeEnabled.set(false)
    }
}

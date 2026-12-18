package com.krafton.killcam.core.store

import com.krafton.killcam.core.model.Trigger
import com.krafton.killcam.core.model.TriggerSetting
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * How a tester opens Killcam. The host app supplies a [default]; a choice made from the Killcam menu is stored in
 * the data directory, outlives a restart, and overrides the default.
 */
public class TriggerPreference internal constructor(private val file: JsonFile<TriggerSetting>) {
    private val lock = SynchronizedObject()
    private var stored: Trigger? = file.read()?.trigger
    private var listeners: List<(Trigger) -> Unit> = emptyList()

    /** What applies until the tester chooses: shake. */
    public var default: Trigger = Trigger.Shake
        set(value) {
            val before = current
            field = value
            if (current != before) notify(current)
        }

    public val current: Trigger get() = synchronized(lock) { stored ?: default }

    public fun choose(trigger: Trigger) {
        val before = current
        synchronized(lock) { stored = trigger }
        file.write(TriggerSetting(trigger))
        if (trigger != before) notify(trigger)
    }

    /** Called with the new trigger whenever it changes, on the thread that changed it. */
    public fun onChange(listener: (Trigger) -> Unit) {
        synchronized(lock) { listeners = listeners + listener }
    }

    private fun notify(trigger: Trigger) {
        val snapshot = synchronized(lock) { listeners }
        snapshot.forEach { runCatching { it(trigger) } }
    }
}

package com.krafton.killcam.core.util

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlin.time.Clock

/** Wall-clock milliseconds since the epoch: the default clock everywhere the core takes one. */
public fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

/** A map whose every operation takes one lock; the core's replacement for `ConcurrentHashMap`. */
internal class SyncMap<K, V> private constructor(private val map: MutableMap<K, V>) : MutableMap<K, V> by map {
    constructor() : this(HashMap())

    private val lock = SynchronizedObject()

    override fun put(key: K, value: V): V? = synchronized(lock) { map.put(key, value) }
    override fun remove(key: K): V? = synchronized(lock) { map.remove(key) }
    override fun get(key: K): V? = synchronized(lock) { map[key] }
    override fun containsKey(key: K): Boolean = synchronized(lock) { map.containsKey(key) }
    override val size: Int get() = synchronized(lock) { map.size }
    override fun isEmpty(): Boolean = synchronized(lock) { map.isEmpty() }
    override fun clear() = synchronized(lock) { map.clear() }
    override val keys: MutableSet<K> get() = synchronized(lock) { LinkedHashSet(map.keys) }
    override val values: MutableCollection<V> get() = synchronized(lock) { ArrayList(map.values) }
    override val entries: MutableSet<MutableMap.MutableEntry<K, V>>
        get() = synchronized(lock) { LinkedHashSet(map.entries.map { snapshotEntry(it.key, it.value) }) }

    fun getOrPut(key: K, make: () -> V): V = synchronized(lock) { map.getOrPut(key, make) }

    private fun snapshotEntry(key: K, value: V): MutableMap.MutableEntry<K, V> = object : MutableMap.MutableEntry<K, V> {
        override val key: K = key
        override val value: V = value
        override fun setValue(newValue: V): V = throw UnsupportedOperationException("a snapshot entry")
    }
}

/** A list read as a snapshot and written under one lock; the replacement for `CopyOnWriteArrayList`. */
internal class SyncList<T> : Iterable<T> {
    private val lock = SynchronizedObject()
    private val items = ArrayList<T>()

    fun add(item: T): Boolean = synchronized(lock) { items.add(item) }
    fun remove(item: T): Boolean = synchronized(lock) { items.remove(item) }
    fun addIfAbsent(item: T): Boolean = synchronized(lock) { if (item in items) false else items.add(item) }
    fun snapshot(): List<T> = synchronized(lock) { ArrayList(items) }
    fun isEmpty(): Boolean = synchronized(lock) { items.isEmpty() }
    fun isNotEmpty(): Boolean = !isEmpty()
    override fun iterator(): Iterator<T> = snapshot().iterator()
}

/** Random bytes from the platform's secure source: ids that reach URLs, the Wi-Fi PIN and session tokens. */
internal expect fun secureRandomBytes(count: Int): ByteArray

/** A uniform number in `0 until bound` from the secure source, without modulo bias. */
internal fun secureRandomInt(bound: Int): Int {
    require(bound in 1..256) { "bound must be 1..256" }
    val limit = 256 - 256 % bound
    while (true) {
        val b = secureRandomBytes(1)[0].toInt() and 0xff
        if (b < limit) return b % bound
    }
}

/** Where blocking I/O runs: `Dispatchers.IO`, which common code cannot name. */
internal expect val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher

/** The calling thread's name, for crash records; "main" on a platform that has none to give. */
internal expect fun currentThreadName(): String

/** A class's simple name for error text, where the platform has one. */
internal fun Throwable.simpleName(): String = this::class.simpleName ?: "Throwable"

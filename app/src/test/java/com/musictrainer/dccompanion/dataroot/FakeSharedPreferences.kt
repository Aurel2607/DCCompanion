package com.musictrainer.dccompanion.dataroot

import android.content.SharedPreferences

/**
 * In-memory SharedPreferences, faithful to the Android behaviour of commit(): the edit is always applied to the memory
 * first, then the whole memory is written to the "disk"; when that write fails, commit() returns false, the disk keeps
 * its previous content and the memory is NOT rolled back.
 *
 * [failingDiskWriteCount]: number of next disk writes that fail. [simulateRestart]: the memory is read from the disk.
 */
class FakeSharedPreferences : SharedPreferences {
    val memoryValues: MutableMap<String, Any?> = mutableMapOf()
    val diskValues: MutableMap<String, Any?> = mutableMapOf()
    var failingDiskWriteCount = 0
    var commitCount = 0

    /** A value as if written by another version (any type, memory and disk). */
    fun storeValue(key: String, value: Any?) {
        memoryValues[key] = value
        diskValues[key] = value
    }

    fun simulateRestart() {
        memoryValues.clear()
        memoryValues.putAll(diskValues)
    }

    override fun getAll(): MutableMap<String, *> = memoryValues.toMutableMap()

    // Same behaviour as Android: a value of another type throws ClassCastException.
    override fun getString(key: String?, defValue: String?): String? =
        if (memoryValues.containsKey(key)) memoryValues[key] as String? else defValue

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = unused()
    override fun getInt(key: String?, defValue: Int): Int = unused()
    override fun getLong(key: String?, defValue: Long): Long = unused()
    override fun getFloat(key: String?, defValue: Float): Float = unused()
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = unused()
    override fun contains(key: String?): Boolean = memoryValues.containsKey(key)
    override fun edit(): SharedPreferences.Editor = FakeEditor()
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = unused()
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = unused()

    private fun unused(): Nothing = throw UnsupportedOperationException("Not used by the tests")

    private fun commitEdit(pending: Map<String, Any?>, removed: Set<String>): Boolean {
        removed.forEach { memoryValues.remove(it) }
        memoryValues.putAll(pending)
        commitCount++
        if (failingDiskWriteCount > 0) {
            failingDiskWriteCount--
            return false
        }
        diskValues.clear()
        diskValues.putAll(memoryValues)
        return true
    }

    private inner class FakeEditor : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private val removed = mutableSetOf<String>()

        override fun putString(key: String?, value: String?): SharedPreferences.Editor {
            if (key != null) pending[key] = value
            return this
        }

        override fun remove(key: String?): SharedPreferences.Editor {
            if (key != null) removed += key
            return this
        }

        override fun commit() = commitEdit(pending, removed)
        override fun apply() { commit() }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = unused()
        override fun putInt(key: String?, value: Int) = unused()
        override fun putLong(key: String?, value: Long) = unused()
        override fun putFloat(key: String?, value: Float) = unused()
        override fun putBoolean(key: String?, value: Boolean) = unused()
        override fun clear() = unused()
    }
}

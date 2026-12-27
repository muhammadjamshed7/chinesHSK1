package com.example.data

import android.content.Context
import com.example.util.AccountStorage
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Account-only local working copy and durable sync journal, excluded by existing backup allow-lists. */
class CloudLocalStore(context: Context, private val uid: String) {
    private val prefs = context.applicationContext.getSharedPreferences(
        AccountStorage.scopedName("jimi_cloud_journal", uid), Context.MODE_PRIVATE)

    data class Pending(val id: String, val target: CloudProgressSnapshot)

    val deviceId: String
        get() = prefs.getString("deviceId", null) ?: UUID.randomUUID().toString().also {
            check(prefs.edit().putString("deviceId", it).commit()) { "Unable to initialize sync journal." }
        }

    fun local(): CloudProgressSnapshot? = read("local")
    fun baseline(): CloudProgressSnapshot? = read("baseline")
    fun pending(): Pending? {
        val id = prefs.getString("pendingId", null) ?: return null
        return Pending(id, checkNotNull(read("pending")) { "Incomplete sync journal." })
    }

    fun saveLocal(snapshot: CloudProgressSnapshot) {
        check(snapshot.userId == uid)
        prefs.edit().putString("local", encode(snapshot)).apply()
    }

    fun begin(target: CloudProgressSnapshot): Pending {
        check(target.userId == uid)
        val pending = Pending(UUID.randomUUID().toString(), target.contentOnly())
        check(prefs.edit().putString("pendingId", pending.id)
            .putString("pending", encode(pending.target)).commit()) { "Unable to persist sync operation." }
        return pending
    }

    /** Atomically stores both the acknowledged server baseline and rebased working copy. */
    fun acknowledge(server: CloudProgressSnapshot, working: CloudProgressSnapshot) {
        check(server.userId == uid && working.userId == uid)
        check(prefs.edit()
            .putString("baseline", encode(server.contentOnly()))
            .putString("local", encode(working.contentOnly()))
            .remove("pendingId").remove("pending").commit()) { "Unable to acknowledge sync operation." }
    }

    fun deletionPending(): Boolean = prefs.getBoolean("deletionPending", false)
    fun markDeletionPending() { check(prefs.edit().putBoolean("deletionPending", true).commit()) }
    fun clear() { check(prefs.edit().clear().commit()) }

    private fun encode(snapshot: CloudProgressSnapshot): String = JSONObject(snapshot.toLocalMap()).toString()

    private fun read(key: String): CloudProgressSnapshot? {
        val raw = prefs.getString(key, null) ?: return null
        val snapshot = CloudProgressSnapshot.fromMap(JSONObject(raw).asMap())
        check(snapshot.userId == uid) { "Sync journal belongs to another account." }
        return snapshot
    }

    private fun JSONObject.asMap(): Map<String, Any?> =
        keys().asSequence().associateWith { unwrap(get(it)) }

    private fun unwrap(value: Any?): Any? = when (value) {
        is JSONObject -> value.asMap()
        is JSONArray -> (0 until value.length()).map { unwrap(value.get(it)) }
        JSONObject.NULL -> null
        else -> value
    }
}

package com.example.util

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.security.MessageDigest

/** Legacy preferences remain the guest profile; authenticated users get separate stores. */
object AccountStorage {
    private const val SESSION = "jimi_active_account"
    private const val ACTIVE = "uid"

    fun firebaseUid(): String? = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

    fun scopedName(base: String, uid: String?): String {
        if (uid == null) return base
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return "${base}_${digest}"
    }

    fun activeUid(context: Context): String? =
        context.getSharedPreferences(SESSION, Context.MODE_PRIVATE).getString(ACTIVE, null)

    fun clearAccount(context: Context, uid: String) {
        listOf("jimi_hsk1_storage", "jimi_grammar_progress", "jimi_bookmarks_and_mistakes",
            "jimi_hanzi_writing_progress", "jimi_cloud_journal").forEach { name ->
            check(context.getSharedPreferences(scopedName(name, uid), Context.MODE_PRIVATE).edit().clear().commit())
        }
        if (activeUid(context) == uid) setActiveUid(context, null)
    }

    fun setActiveUid(context: Context, uid: String?) {
        context.getSharedPreferences(SESSION, Context.MODE_PRIVATE).edit().putString(ACTIVE, uid).commit()
    }
}

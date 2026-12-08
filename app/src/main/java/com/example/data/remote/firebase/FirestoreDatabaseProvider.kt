package com.example.data.remote.firebase

import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Resolves the provisioned Cloud Firestore database identified by `R.string.firestore_database_id`
 * rather than parameterless `(default)` lookups, returning null cleanly in unit-test harnesses
 * where [FirebaseApp] is not initialized.
 */
object FirestoreDatabaseProvider {

    fun resolveConfiguredDatabaseIdOrNull(): String? = try {
        val app = FirebaseApp.getInstance()
        app.applicationContext.getString(R.string.firestore_database_id).trim().takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
        null
    }

    fun getInstanceOrNull(): FirebaseFirestore? = try {
        val app = FirebaseApp.getInstance()
        val databaseId = resolveConfiguredDatabaseIdOrNull()
        if (databaseId.isNullOrBlank()) {
            null
        } else {
            FirebaseFirestore.getInstance(app, databaseId)
        }
    } catch (_: Throwable) {
        null
    }
}

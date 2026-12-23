package com.example.data.repo

import com.example.data.OperationType
import com.example.data.SUPER_ADMIN_EMAIL
import com.example.data.handleFirestoreError
import com.example.data.local.SevenLayerEngine
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

/**
 * Shared context and cross-cutting helpers for domain repository delegates.
 */
internal class RepoContext(
    val db: FirebaseFirestore,
    val auth: FirebaseAuth,
    val localEngine: SevenLayerEngine?
) {
    fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan akun Google terlebih dahulu.")
    }

    fun currentEditorLabel(): String {
        val user = auth.currentUser
        return (user?.email?.lowercase() ?: user?.uid ?: "unknown").take(120)
    }

    fun isCurrentUserSuperAdmin(email: String?): Boolean {
        return email?.trim()?.lowercase() == SUPER_ADMIN_EMAIL
    }

    suspend fun <T> runJournaledMutation(
        collectionName: String,
        documentId: String,
        operation: String,
        summary: String,
        block: suspend () -> T
    ): T {
        val journalId = localEngine?.beginJournalEntry(collectionName, documentId, operation, summary) ?: 0L
        return try {
            val result = block()
            localEngine?.completeJournalEntry(journalId)
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            localEngine?.failJournalEntry(journalId, e.localizedMessage ?: e.javaClass.simpleName)
            throw e
        }
    }

    /**
     * Handles Firestore snapshot Flow errors uniformly without losing CancellationException semantics.
     * Returns true if the caller should rethrow the error (e.g., no local cache was emitted).
     */
    fun logStreamErrorIfActive(
        error: Throwable,
        userUid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == userUid) {
            handleFirestoreError(firestoreError ?: error, operationType, path)
        }
    }
}

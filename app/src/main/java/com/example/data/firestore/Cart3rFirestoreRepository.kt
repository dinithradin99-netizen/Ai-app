package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CompleteTradePlan
import com.example.data.model.JournalEntryDoc
import com.example.data.model.PriceAlertDoc
import com.example.data.model.SavedAnalysisDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class Cart3rFirestoreRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your trading records.")

    private fun <T> safeSnapshotFlow(
        uid: String,
        path: String,
        upstream: Flow<T>
    ): Flow<T> = upstream.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- ANALYSES ---

    fun observeAnalyses(): Flow<List<SavedAnalysisDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/analyses"
        val query = db.collection("users").document(uid).collection("analyses")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
        emitAll(
            safeSnapshotFlow(
                uid = uid,
                path = path,
                upstream = query.snapshots().map { snapshot ->
                    snapshot.toObjects(
                        SavedAnalysisDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            )
        )
    }

    suspend fun saveAnalysis(plan: CompleteTradePlan): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/analyses"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("analyses").document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "sourceType" to if (plan.sourceType == "IMAGE") "IMAGE" else "LIVE",
                "exchange" to plan.exchange.take(32).ifBlank { "BINANCE" },
                "symbol" to plan.symbol.take(24).ifBlank { "UNKNOWN" },
                "timeframe" to plan.timeframe.take(12).ifBlank { "15m" },
                "signal" to plan.signal.name,
                "confidence" to plan.confidenceScore.coerceIn(0, 100),
                "currentPrice" to plan.currentPrice?.takeIf { it >= 0.0 },
                "entryLow" to plan.entryLow?.takeIf { it >= 0.0 },
                "entryHigh" to plan.entryHigh?.takeIf { it >= 0.0 },
                "stopLoss" to plan.stopLoss?.takeIf { it >= 0.0 },
                "tp1" to plan.tp1?.takeIf { it >= 0.0 },
                "tp2" to plan.tp2?.takeIf { it >= 0.0 },
                "tp3" to plan.tp3?.takeIf { it >= 0.0 },
                "riskReward" to plan.riskRewardRatio.take(24),
                "htfBias" to plan.higherTimeframeBias.take(32),
                "summary" to plan.marketDirection.take(1000),
                "reasons" to plan.supportingReasons.take(15).map { it.take(280) },
                "tradePlan" to plan.formatFullPlanText().take(4000),
                "invalidation" to plan.tradeInvalidation.take(500),
                "alternativeScenario" to plan.alternativeScenario.take(1000),
                "strategyTags" to plan.strategyTags.take(16).map { it.take(40) },
                "uncertaintyNote" to plan.uncertaintyNote.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnalysis(analysisId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/analyses/$analysisId"
        return try {
            val uid = requireUserId()
            require(analysisId.isNotBlank()) { "Analysis ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("analyses").document(analysisId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- TRADING JOURNAL ---

    fun observeJournal(): Flow<List<JournalEntryDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/journal"
        val query = db.collection("users").document(uid).collection("journal")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
        emitAll(
            safeSnapshotFlow(
                uid = uid,
                path = path,
                upstream = query.snapshots().map { snapshot ->
                    snapshot.toObjects(
                        JournalEntryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            )
        )
    }

    suspend fun saveJournalEntry(entry: JournalEntryDoc): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/journal"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("journal").document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "symbol" to entry.symbol.trim().uppercase().take(24).ifBlank { "BTCUSDT" },
                "exchange" to entry.exchange.trim().uppercase().take(32).ifBlank { "BINANCE" },
                "timeframe" to entry.timeframe.trim().take(12).ifBlank { "15m" },
                "direction" to if (entry.direction == "SHORT") "SHORT" else "LONG",
                "status" to (entry.status.takeIf {
                    it in setOf("PLANNED", "OPEN", "WIN", "LOSS", "BREAKEVEN", "CANCELLED")
                } ?: "PLANNED"),
                "entryPrice" to entry.entryPrice.coerceAtLeast(0.0),
                "stopLoss" to entry.stopLoss.coerceAtLeast(0.0),
                "takeProfit" to entry.takeProfit.coerceAtLeast(0.0),
                "exitPrice" to entry.exitPrice?.takeIf { it >= 0.0 },
                "positionSizeUsd" to entry.positionSizeUsd.coerceAtLeast(0.0),
                "pnlUsd" to entry.pnlUsd,
                "rMultiple" to entry.rMultiple,
                "setupTags" to entry.setupTags.take(12).map { it.take(32) },
                "notes" to entry.notes.take(2000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateJournalOutcome(
        entryId: String,
        status: String,
        exitPrice: Double?,
        pnlUsd: Double?,
        rMultiple: Double?,
        notes: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/journal/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "Journal ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("journal").document(entryId)
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "status" to status,
                "exitPrice" to exitPrice?.takeIf { it >= 0.0 },
                "pnlUsd" to pnlUsd,
                "rMultiple" to rMultiple,
                "notes" to notes.take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteJournalEntry(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/journal/$entryId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("journal").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- PRICE ALERTS ---

    fun observeAlerts(): Flow<List<PriceAlertDoc>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/alerts"
        val query = db.collection("users").document(uid).collection("alerts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
        emitAll(
            safeSnapshotFlow(
                uid = uid,
                path = path,
                upstream = query.snapshots().map { snapshot ->
                    snapshot.toObjects(
                        PriceAlertDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
            )
        )
    }

    suspend fun saveAlert(alert: PriceAlertDoc): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/alerts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("alerts").document()
            docPath = docRef.path
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "symbol" to alert.symbol.trim().uppercase().take(24).ifBlank { "BTCUSDT" },
                "exchange" to alert.exchange.trim().uppercase().take(32).ifBlank { "BINANCE" },
                "timeframe" to alert.timeframe.trim().take(12).ifBlank { "15m" },
                "conditionType" to alert.conditionType.trim().take(40).ifBlank { "LIQUIDITY_SWEEP" },
                "targetPrice" to alert.targetPrice?.takeIf { it >= 0.0 },
                "note" to alert.note.take(300),
                "active" to alert.active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleAlert(alertId: String, active: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("alerts").document(alertId)
            docPath = docRef.path
            docRef.update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAlert(alertId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("alerts").document(alertId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

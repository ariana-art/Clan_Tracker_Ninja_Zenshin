package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class ZenshinRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    private fun requireMatchingUser(userId: String): String {
        val uid = requireUserId()
        check(uid == userId) { "Akun aktif berubah; operasi dibatalkan demi keamanan." }
        return uid
    }

    fun observeClanConfig(userId: String): Flow<ClanConfig?> = flow {
        val uid = requireMatchingUser(userId)
        val path = "users/$uid/clan_config/$CONFIG_DOC_ID"
        emitAll(
            db.collection("users").document(uid)
                .collection("clan_config").document(CONFIG_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        ClanConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observeHourlyLogs(userId: String): Flow<List<HourlyLog>> = flow {
        val uid = requireMatchingUser(userId)
        val path = "users/$uid/hourly_logs"
        emitAll(
            db.collection("users").document(uid)
                .collection("hourly_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HourlyLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.sortKey }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMembers(userId: String): Flow<List<ClanMember>> = flow {
        val uid = requireMatchingUser(userId)
        val path = "users/$uid/members"
        emitAll(
            db.collection("users").document(uid)
                .collection("members")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ClanMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<ClanMember> { it.active }.thenByDescending { it.lastReputation })
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMemberSnapshots(userId: String): Flow<List<MemberSnapshot>> = flow {
        val uid = requireMatchingUser(userId)
        val path = "users/$uid/member_snapshots"
        emitAll(
            db.collection("users").document(uid)
                .collection("member_snapshots")
                .orderBy("capturedAtMs", Query.Direction.DESCENDING)
                .limit(320)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        val data = doc.data ?: return@mapNotNull null
                        val rawMembers = (data["members"] as? List<*>)
                            ?.mapNotNull { entry ->
                                @Suppress("UNCHECKED_CAST")
                                entry as? Map<String, Any>
                            }.orEmpty()
                        MemberSnapshot(
                            id = doc.id,
                            clanId = data["clanId"] as? String ?: "",
                            clanName = data["clanName"] as? String ?: "",
                            capturedAtMs = (data["capturedAtMs"] as? Number)?.toLong() ?: 0L,
                            totalRep = (data["totalRep"] as? Number)?.toLong() ?: 0L,
                            todayRep = (data["todayRep"] as? Number)?.toLong() ?: 0L,
                            members = rawMembers,
                            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        )
                    }.sortedBy { it.capturedAtMs }
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveMemberSnapshot(
        userId: String,
        detail: LiveClanDetail
    ): Result<Unit> {
        val cleanClanId = detail.clanId.trim().filter(Char::isDigit).take(20)
        val tsMs = detail.fetchedAtMillis.coerceAtLeast(1L)
        val docId = "${cleanClanId}_${tsMs}"
        var docPath = "users/$userId/member_snapshots/$docId"
        return try {
            val uid = requireMatchingUser(userId)
            require(cleanClanId.isNotEmpty()) { "ID clan tidak valid." }
            val cleanClanName = detail.name.trim().take(50).ifEmpty { ClanConfig.DEFAULT_CLAN_NAME }
            val boundedMembers = detail.members.take(60).map { m ->
                mapOf<String, Any>(
                    "name" to m.name.take(80),
                    "level" to m.level.toLong(),
                    "rep" to m.rep.coerceIn(0L, 999_999_999L),
                    "todayRep" to m.todayRep.coerceIn(0L, 999_999_999L),
                    "todayWins" to m.todayWins.toLong().coerceIn(0L, 99_999L)
                )
            }
            val docRef = db.collection("users").document(uid)
                .collection("member_snapshots").document(docId)
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "clanId" to cleanClanId,
                "clanName" to cleanClanName,
                "capturedAtMs" to tsMs,
                "totalRep" to detail.reputation.coerceIn(0L, 999_999_999L),
                "todayRep" to detail.todayRep.coerceIn(0L, 999_999_999L),
                "members" to boundedMembers,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveClanConfig(
        userId: String,
        clanName: String,
        clanTag: String,
        seasonName: String,
        hourlyTarget: Long,
        dailyTarget: Long,
        rankLabel: String,
        trackedClanId: String = ClanConfig.DEFAULT_CLAN_ID,
        timeZoneId: String = AppTimeZone.INDONESIA.id
    ): Result<Unit> {
        var docPath = "users/$userId/clan_config/$CONFIG_DOC_ID"
        return try {
            val uid = requireMatchingUser(userId)
            val cleanName = clanName.trim()
            val cleanTag = clanTag.trim().uppercase()
            val cleanSeason = seasonName.trim()
            val cleanRank = rankLabel.trim()
            val cleanTrackedId = trackedClanId.trim().filter(Char::isDigit).take(20)
            val cleanTz = AppTimeZone.fromId(timeZoneId).id

            require(cleanName.length in 1..50) { "Nama clan harus 1-50 karakter." }
            require(cleanTag.length in 1..12) { "Tag clan harus 1-12 karakter." }
            require(cleanSeason.length in 1..40) { "Nama season harus 1-40 karakter." }
            require(hourlyTarget in 0L..10_000_000L) { "Target per jam tidak valid (0 - 10.000.000)." }
            require(dailyTarget in 0L..100_000_000L) { "Target harian tidak valid (0 - 100.000.000)." }
            require(cleanRank.length <= 40) { "Label rank maksimal 40 karakter." }

            val docRef = db.collection("users").document(uid)
                .collection("clan_config").document(CONFIG_DOC_ID)
            docPath = docRef.path
            val exists = docRef.get().await().exists()

            if (exists) {
                val updatePayload = mapOf<String, Any>(
                    "clanName" to cleanName,
                    "clanTag" to cleanTag,
                    "seasonName" to cleanSeason,
                    "hourlyTarget" to hourlyTarget,
                    "dailyTarget" to dailyTarget,
                    "rankLabel" to cleanRank,
                    "trackedClanId" to cleanTrackedId,
                    "timeZoneId" to cleanTz,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf<String, Any?>(
                    "clanName" to cleanName,
                    "clanTag" to cleanTag,
                    "seasonName" to cleanSeason,
                    "hourlyTarget" to hourlyTarget,
                    "dailyTarget" to dailyTarget,
                    "rankLabel" to cleanRank.ifEmpty { null },
                    "trackedClanId" to cleanTrackedId.ifEmpty { null },
                    "timeZoneId" to cleanTz,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertHourlyLog(
        userId: String,
        dateKey: String,
        hourSlot: Int,
        reputation: Long,
        delta: Long,
        activeMembers: Long,
        eventTag: EventTag,
        note: String,
        nextLogUpdate: Pair<String, Long>? = null
    ): Result<Unit> {
        val docId = ZenshinFormatters.makeLogDocId(dateKey, hourSlot)
        var docPath = "users/$userId/hourly_logs/$docId"
        return try {
            val uid = requireMatchingUser(userId)
            val cleanNote = note.trim()

            require(dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Format tanggal harus yyyy-MM-dd." }
            require(hourSlot in 0..23) { "Jam harus di antara 00 dan 23." }
            require(reputation in 0L..999_999_999L) { "Reputasi harus 0 - 999.999.999." }
            require(delta in -999_999_999L..999_999_999L) { "Delta di luar batas valid." }
            require(activeMembers in 0L..500L) { "Anggota aktif harus 0 - 500." }
            require(cleanNote.length <= 240) { "Catatan maksimal 240 karakter." }

            val colRef = db.collection("users").document(uid).collection("hourly_logs")
            val docRef = colRef.document(docId)
            docPath = docRef.path
            val exists = docRef.get().await().exists()

            val batch = db.batch()
            if (exists) {
                val updatePayload = mapOf<String, Any>(
                    "reputation" to reputation,
                    "delta" to delta,
                    "activeMembers" to activeMembers,
                    "eventTag" to eventTag.name,
                    "note" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(docRef, updatePayload)
            } else {
                val createPayload = mapOf<String, Any?>(
                    "dateKey" to dateKey,
                    "hourSlot" to hourSlot.toLong(),
                    "reputation" to reputation,
                    "delta" to delta,
                    "activeMembers" to activeMembers,
                    "eventTag" to eventTag.name,
                    "note" to cleanNote.ifEmpty { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                batch.set(docRef, createPayload)
            }

            if (nextLogUpdate != null && nextLogUpdate.first.isNotBlank() && nextLogUpdate.first != docId) {
                val clampedNextDelta = nextLogUpdate.second.coerceIn(-999_999_999L, 999_999_999L)
                batch.update(
                    colRef.document(nextLogUpdate.first),
                    mapOf(
                        "delta" to clampedNextDelta,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHourlyLog(
        userId: String,
        logId: String,
        nextLogUpdate: Pair<String, Long>? = null
    ): Result<Unit> {
        var docPath = "users/$userId/hourly_logs/$logId"
        return try {
            val uid = requireMatchingUser(userId)
            require(logId.isNotBlank()) { "ID log tidak valid." }
            val colRef = db.collection("users").document(uid).collection("hourly_logs")
            val docRef = colRef.document(logId)
            docPath = docRef.path

            val batch = db.batch()
            batch.delete(docRef)
            if (nextLogUpdate != null && nextLogUpdate.first.isNotBlank() && nextLogUpdate.first != logId) {
                val clampedNextDelta = nextLogUpdate.second.coerceIn(-999_999_999L, 999_999_999L)
                batch.update(
                    colRef.document(nextLogUpdate.first),
                    mapOf(
                        "delta" to clampedNextDelta,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveMember(
        userId: String,
        memberId: String?,
        nickname: String,
        role: MemberRole,
        lastReputation: Long,
        hourlyGain: Long,
        active: Boolean
    ): Result<Unit> {
        var docPath = "users/$userId/members/${memberId ?: "new"}"
        return try {
            val uid = requireMatchingUser(userId)
            val cleanNick = nickname.trim()
            require(cleanNick.length in 1..40) { "Nickname harus 1-40 karakter." }
            require(lastReputation in 0L..999_999_999L) { "Reputasi anggota harus 0 - 999.999.999." }
            require(hourlyGain in -999_999_999L..999_999_999L) { "Gain per jam di luar batas valid." }

            val colRef = db.collection("users").document(uid).collection("members")
            if (memberId.isNullOrBlank()) {
                val docRef = colRef.document()
                docPath = docRef.path
                val payload = mapOf<String, Any>(
                    "nickname" to cleanNick,
                    "role" to role.name,
                    "lastReputation" to lastReputation,
                    "hourlyGain" to hourlyGain,
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(memberId)
                docPath = docRef.path
                val payload = mapOf<String, Any>(
                    "nickname" to cleanNick,
                    "role" to role.name,
                    "lastReputation" to lastReputation,
                    "hourlyGain" to hourlyGain,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(userId: String, memberId: String): Result<Unit> {
        var docPath = "users/$userId/members/$memberId"
        return try {
            val uid = requireMatchingUser(userId)
            require(memberId.isNotBlank()) { "ID anggota tidak valid." }
            val docRef = db.collection("users").document(uid)
                .collection("members").document(memberId)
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

    private fun logStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        const val CONFIG_DOC_ID = "main"
    }
}

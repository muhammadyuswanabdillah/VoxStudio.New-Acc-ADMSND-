package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.VoiceProfile
import com.example.data.model.VoiceSourceType
import com.example.data.model.VoiceoverTake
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

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus login dengan Google sebelum mengakses Firestore.")
    }

    fun observeVoiceProfiles(userId: String): Flow<List<VoiceProfile>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/voiceProfiles"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("voiceProfiles")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VoiceProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeVoiceoverTakes(userId: String): Flow<List<VoiceoverTake>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/voiceoverTakes"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("voiceoverTakes")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VoiceoverTake::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveVoiceProfile(profile: VoiceProfile): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voiceProfiles"
        return try {
            val uid = requireUserId()
            val cleanName = profile.name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Nama profil suara tidak boleh kosong." }
            val sourceType = if (profile.sourceType == VoiceSourceType.TEMPLATE.name) {
                VoiceSourceType.TEMPLATE.name
            } else {
                VoiceSourceType.CLONED.name
            }
            val baseVoiceId = profile.baseVoiceId.trim().ifEmpty { "Kore" }.take(30)
            val docRef = db.collection("users").document(uid).collection("voiceProfiles").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "sourceType" to sourceType,
                "baseVoiceId" to baseVoiceId,
                "vocalCharacter" to profile.vocalCharacter.trim().take(240),
                "accentStyle" to profile.accentStyle.trim().take(120),
                "directionPrompt" to profile.directionPrompt.trim().take(600),
                "sampleFileName" to profile.sampleFileName.trim().take(120),
                "pitch" to profile.pitch.coerceIn(0.7, 1.4),
                "speed" to profile.speed.coerceIn(0.7, 1.5),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVoiceProfile(
        profileId: String,
        name: String,
        pitch: Double,
        speed: Double
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voiceProfiles/$profileId"
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank()) { "profileId tidak boleh kosong." }
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Nama profil suara tidak boleh kosong." }
            val docRef = db.collection("users").document(uid)
                .collection("voiceProfiles").document(profileId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "pitch" to pitch.coerceIn(0.7, 1.4),
                    "speed" to speed.coerceIn(0.7, 1.5),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceProfile(profileId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voiceProfiles/$profileId"
        return try {
            val uid = requireUserId()
            require(profileId.isNotBlank()) { "profileId tidak boleh kosong." }
            val docRef = db.collection("users").document(uid)
                .collection("voiceProfiles").document(profileId)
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

    suspend fun saveVoiceoverTake(take: VoiceoverTake): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voiceoverTakes"
        return try {
            val uid = requireUserId()
            val cleanTitle = take.title.trim().ifEmpty { "Voiceover Take" }.take(100)
            val cleanScript = take.scriptText.trim().take(3000)
            require(cleanScript.isNotEmpty()) { "Naskah tidak boleh kosong." }
            val sourceType = if (take.voiceSourceType == VoiceSourceType.CLONED.name) {
                VoiceSourceType.CLONED.name
            } else {
                VoiceSourceType.TEMPLATE.name
            }

            val docRef = db.collection("users").document(uid).collection("voiceoverTakes").document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "scriptText" to cleanScript,
                "voiceName" to take.voiceName.trim().ifEmpty { "Nadia" }.take(60),
                "voiceSourceType" to sourceType,
                "baseVoiceId" to take.baseVoiceId.trim().ifEmpty { "Kore" }.take(30),
                "emotionPreset" to take.emotionPreset.trim().ifEmpty { "Natural" }.take(40),
                "pitch" to take.pitch.coerceIn(0.7, 1.4),
                "speed" to take.speed.coerceIn(0.7, 1.5),
                "durationMs" to take.durationMs.coerceIn(0L, 3_600_000L),
                "audioFileName" to take.audioFileName.trim().take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTakePlayback(
        takeId: String,
        title: String,
        pitch: Double,
        speed: Double
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voiceoverTakes/$takeId"
        return try {
            val uid = requireUserId()
            require(takeId.isNotBlank()) { "takeId tidak boleh kosong." }
            val docRef = db.collection("users").document(uid)
                .collection("voiceoverTakes").document(takeId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to title.trim().ifEmpty { "Voiceover Take" }.take(100),
                    "pitch" to pitch.coerceIn(0.7, 1.4),
                    "speed" to speed.coerceIn(0.7, 1.5),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceoverTake(takeId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voiceoverTakes/$takeId"
        return try {
            val uid = requireUserId()
            require(takeId.isNotBlank()) { "takeId tidak boleh kosong." }
            val docRef = db.collection("users").document(uid)
                .collection("voiceoverTakes").document(takeId)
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

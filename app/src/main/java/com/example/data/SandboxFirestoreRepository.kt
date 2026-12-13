package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.BlueprintConfig
import com.example.domain.ProbeLog
import com.example.domain.ProbeResult
import com.example.domain.SavedBlueprint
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

class SandboxFirestoreRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun observeProbeLogs(userId: String): Flow<List<ProbeLog>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid/probe_logs"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("probe_logs")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(25)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ProbeLog::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun recordProbeLog(userId: String, result: ProbeResult): Result<Unit> {
    var docPath = "users/$userId/probe_logs"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      val urlClean = result.url.trim().take(512)
      require(urlClean.isNotEmpty()) { "Probe URL must not be empty" }

      val docRef = db.collection("users").document(uid).collection("probe_logs").document()
      docPath = docRef.path

      val leafCert = result.certificates.firstOrNull()
      val rawPayload: Map<String, Any?> =
        mapOf(
          "userId" to uid,
          "url" to urlClean,
          "method" to result.method.name,
          "statusCode" to result.statusCode.coerceIn(0, 999).toLong(),
          "statusMessage" to result.statusMessage.take(120),
          "httpProtocol" to result.httpProtocol.take(32),
          "latencyMs" to result.latencyMs.coerceIn(0L, 600_000L),
          "tlsVersion" to result.tlsVersion?.take(32),
          "cipherSuite" to result.cipherSuite?.take(128),
          "certSubject" to leafCert?.subjectDn?.take(512),
          "certIssuer" to leafCert?.issuerDn?.take(512),
          "certSha256" to leafCert?.sha256Fingerprint?.take(128),
          "selfSignedBypass" to result.usedSelfSignedBypass,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      @Suppress("UNCHECKED_CAST")
      val cleanPayload = rawPayload.filterValues { it != null } as Map<String, Any>
      docRef.set(cleanPayload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteProbeLog(userId: String, probeId: String): Result<Unit> {
    var docPath = "users/$userId/probe_logs/$probeId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      require(probeId.isNotBlank()) { "Probe ID must not be blank" }
      val docRef = db.collection("users").document(uid).collection("probe_logs").document(probeId)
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

  fun observeBlueprints(userId: String): Flow<List<SavedBlueprint>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user mismatch" }
    val path = "users/$uid/blueprints"
    emitAll(
      db.collection("users")
        .document(uid)
        .collection("blueprints")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            SavedBlueprint::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun saveBlueprint(
    userId: String,
    name: String,
    config: BlueprintConfig,
  ): Result<Unit> {
    var docPath = "users/$userId/blueprints"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      val cleanName = name.trim().take(80)
      require(cleanName.isNotEmpty()) { "Blueprint name cannot be empty" }
      val cleanCn = config.commonName.trim().ifBlank { "localhost" }.take(128)
      val cleanTemplate = config.templateId.trim().ifBlank { "base" }.take(64)
      val safePort = config.port.coerceIn(1, 65535).toLong()
      val safeDays = config.validityDays.coerceIn(1, 365).toLong()
      val safeRsa = if (config.rsaBits == 4096) 4096L else 2048L

      val docRef = db.collection("users").document(uid).collection("blueprints").document()
      docPath = docRef.path

      val payload =
        mapOf(
          "userId" to uid,
          "name" to cleanName,
          "port" to safePort,
          "commonName" to cleanCn,
          "validityDays" to safeDays,
          "rsaBits" to safeRsa,
          "templateId" to cleanTemplate,
          "handlerMode" to config.handlerMode.name,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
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

  suspend fun deleteBlueprint(userId: String, blueprintId: String): Result<Unit> {
    var docPath = "users/$userId/blueprints/$blueprintId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch" }
      require(blueprintId.isNotBlank()) { "Blueprint ID must not be blank" }
      val docRef = db.collection("users").document(uid).collection("blueprints").document(blueprintId)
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

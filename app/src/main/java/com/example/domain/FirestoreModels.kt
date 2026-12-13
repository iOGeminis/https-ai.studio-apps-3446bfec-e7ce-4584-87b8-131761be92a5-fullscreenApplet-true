package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ProbeLog(
  @DocumentId val id: String = "",
  val userId: String = "",
  val url: String = "",
  val method: String = "GET",
  val statusCode: Long = 0L,
  val statusMessage: String = "",
  val httpProtocol: String = "",
  val latencyMs: Long = 0L,
  val tlsVersion: String? = null,
  val cipherSuite: String? = null,
  val certSubject: String? = null,
  val certIssuer: String? = null,
  val certSha256: String? = null,
  val selfSignedBypass: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedBlueprint(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val port: Long = 8443L,
  val commonName: String = "localhost",
  val validityDays: Long = 1L,
  val rsaBits: Long = 2048L,
  val templateId: String = "base",
  val handlerMode: String = ServerHandlerMode.SIMPLE_HTTP.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toBlueprintConfig(): BlueprintConfig =
    BlueprintConfig(
      port = port.toInt().coerceIn(1, 65535),
      commonName = commonName.ifBlank { "localhost" },
      validityDays = validityDays.toInt().coerceIn(1, 365),
      rsaBits = if (rsaBits == 4096L) 4096 else 2048,
      templateId = templateId.ifBlank { "base" },
      handlerMode =
        enumValues<ServerHandlerMode>().firstOrNull { it.name == handlerMode }
          ?: ServerHandlerMode.SIMPLE_HTTP,
    )
}

sealed interface CloudSyncState<out T> {
  data object Loading : CloudSyncState<Nothing>

  data class Success<T>(val data: T) : CloudSyncState<T>

  data class Error(val message: String) : CloudSyncState<Nothing>
}

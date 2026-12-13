package com.example.data

import com.example.BuildConfig
import com.example.domain.ActiveSandbox
import com.example.domain.BlueprintConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class CreateSandboxRequest(
  val templateID: String,
  val timeout: Int = 300,
)

@JsonClass(generateAdapter = true)
data class CreateSandboxResponse(
  val sandboxID: String,
  val clientID: String? = null,
  val domain: String? = null,
  val envdAccessToken: String? = null,
)

@JsonClass(generateAdapter = true)
data class EnvdStartRequest(
  val process: EnvdProcessSpec,
)

@JsonClass(generateAdapter = true)
data class EnvdProcessSpec(
  val cmd: String,
  val args: List<String>,
  val cwd: String = "/home/user",
)

class E2bSandboxClient {

  private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  private val createReqAdapter = moshi.adapter(CreateSandboxRequest::class.java)
  private val createRespAdapter = moshi.adapter(CreateSandboxResponse::class.java)
  private val envdStartAdapter = moshi.adapter(EnvdStartRequest::class.java)

  private val controlClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(45, TimeUnit.SECONDS)
      .writeTimeout(30, TimeUnit.SECONDS)
      .build()

  fun isApiKeyConfigured(): Boolean {
    val key = BuildConfig.E2B_API_KEY.trim()
    return key.isNotEmpty() && key != "MY_E2B_API_KEY"
  }

  suspend fun createSandbox(config: BlueprintConfig): Result<ActiveSandbox> =
    withContext(Dispatchers.IO) {
      if (!isApiKeyConfigured()) {
        return@withContext Result.failure(
          IllegalStateException("E2B_API_KEY is not configured in Secrets.")
        )
      }
      try {
        val payload = createReqAdapter.toJson(CreateSandboxRequest(templateID = config.templateId))
        val request =
          Request.Builder()
            .url("https://api.e2b.app/sandboxes")
            .header("X-API-Key", BuildConfig.E2B_API_KEY.trim())
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        controlClient.newCall(request).execute().use { response ->
          val body = response.body?.string().orEmpty()
          if (!response.isSuccessful) {
            return@withContext Result.failure(
              IOException("E2B API ${response.code}: ${body.take(220)}")
            )
          }
          val parsed =
            createRespAdapter.fromJson(body)
              ?: return@withContext Result.failure(IOException("Malformed sandbox response."))
          val domain = parsed.domain?.takeIf { it.isNotBlank() } ?: "e2b.app"
          val publicUrl = "https://${config.port}-${parsed.sandboxID}.$domain"
          Result.success(
            ActiveSandbox(
              sandboxId = parsed.sandboxID,
              domain = domain,
              port = config.port,
              publicUrl = publicUrl,
              envdAccessToken = parsed.envdAccessToken,
              createdAtMs = System.currentTimeMillis(),
            )
          )
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun runCommand(
    sandbox: ActiveSandbox,
    shellCommand: String,
    background: Boolean = false,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val effectiveCommand =
          if (background) {
            "nohup $shellCommand > /tmp/server.log 2>&1 < /dev/null &"
          } else {
            shellCommand
          }
        val jsonPayload =
          envdStartAdapter.toJson(
            EnvdStartRequest(
              process =
                EnvdProcessSpec(
                  cmd = "/bin/bash",
                  args = listOf("-l", "-c", effectiveCommand),
                )
            )
          )

        val framedBody = frameConnectMessage(jsonPayload.toByteArray(Charsets.UTF_8))
        val url = "https://49983-${sandbox.sandboxId}.${sandbox.domain}/process.Process/Start"
        val builder =
          Request.Builder()
            .url(url)
            .header("Content-Type", "application/connect+json")
            .post(framedBody.toRequestBody("application/connect+json".toMediaType()))

        sandbox.envdAccessToken?.takeIf { it.isNotBlank() }?.let { token ->
          builder.header("X-Access-Token", token)
        }

        controlClient.newCall(builder.build()).execute().use { response ->
          val bytes = response.body?.bytes() ?: ByteArray(0)
          if (!response.isSuccessful) {
            return@withContext Result.failure(
              IOException("envd command failed (${response.code}): ${bytes.decodeToString().take(200)}")
            )
          }
          Result.success(decodeConnectFrames(bytes))
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun writeFile(
    sandbox: ActiveSandbox,
    remotePath: String,
    content: String,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        val url = "https://49983-${sandbox.sandboxId}.${sandbox.domain}/files?path=$remotePath"
        val multipartBody =
          MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
              "file",
              remotePath.substringAfterLast('/'),
              content.toRequestBody("text/plain; charset=utf-8".toMediaType()),
            )
            .build()

        val builder = Request.Builder().url(url).post(multipartBody)
        sandbox.envdAccessToken?.takeIf { it.isNotBlank() }?.let { token ->
          builder.header("X-Access-Token", token)
        }

        controlClient.newCall(builder.build()).execute().use { response ->
          if (!response.isSuccessful) {
            val err = response.body?.string().orEmpty().take(200)
            return@withContext Result.failure(
              IOException("envd file write failed (${response.code}): $err")
            )
          }
          Result.success(Unit)
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun deleteSandbox(sandbox: ActiveSandbox): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isApiKeyConfigured()) return@withContext Result.success(Unit)
      try {
        val request =
          Request.Builder()
            .url("https://api.e2b.app/sandboxes/${sandbox.sandboxId}")
            .header("X-API-Key", BuildConfig.E2B_API_KEY.trim())
            .delete()
            .build()

        controlClient.newCall(request).execute().use { response ->
          if (!response.isSuccessful && response.code != 404) {
            return@withContext Result.failure(
              IOException("Failed to terminate sandbox (${response.code})")
            )
          }
          Result.success(Unit)
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  private fun frameConnectMessage(payload: ByteArray): ByteArray {
    val buffer = ByteBuffer.allocate(5 + payload.size)
    buffer.put(0.toByte()) // flags: uncompressed data frame
    buffer.putInt(payload.size)
    buffer.put(payload)
    return buffer.array()
  }

  private fun decodeConnectFrames(bytes: ByteArray): String {
    if (bytes.size < 5) return bytes.decodeToString()
    val out = ByteArrayOutputStream()
    var offset = 0
    while (offset + 5 <= bytes.size) {
      val len = ByteBuffer.wrap(bytes, offset + 1, 4).int
      offset += 5
      if (len < 0 || offset + len > bytes.size) break
      out.write(bytes, offset, len)
      out.write('\n'.code)
      offset += len
    }
    val decoded = out.toString(Charsets.UTF_8.name()).trim()
    return decoded.ifBlank { "Command executed" }
  }
}

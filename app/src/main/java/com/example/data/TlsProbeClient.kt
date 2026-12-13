package com.example.data

import com.example.domain.CertificateInfo
import com.example.domain.HttpProbeMethod
import com.example.domain.ProbeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

class TlsProbeClient {

  private val strictClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()

  suspend fun probe(
    rawUrl: String,
    method: HttpProbeMethod,
    allowSelfSigned: Boolean,
  ): Result<ProbeResult> =
    withContext(Dispatchers.IO) {
      val normalizedUrl =
        if (rawUrl.startsWith("http://", ignoreCase = true) ||
          rawUrl.startsWith("https://", ignoreCase = true)
        ) {
          rawUrl.trim()
        } else {
          "https://${rawUrl.trim()}"
        }

      try {
        val client = if (allowSelfSigned) buildDiagnosticSelfSignedClient() else strictClient
        val requestBuilder =
          Request.Builder()
            .url(normalizedUrl)
            .header("User-Agent", "SandboxTLS-Android/1.0")
            .header("Accept", "*/*")

        when (method) {
          HttpProbeMethod.GET -> requestBuilder.get()
          HttpProbeMethod.HEAD -> requestBuilder.head()
        }

        val startNanos = System.nanoTime()
        client.newCall(requestBuilder.build()).execute().use { response ->
          val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
          val handshake = response.handshake
          val certs =
            handshake?.peerCertificates?.filterIsInstance<X509Certificate>()?.map { cert ->
              cert.toCertificateInfo()
            } ?: emptyList()

          val headers =
            response.headers.names().flatMap { name ->
              response.headers.values(name).map { value -> name to value }
            }

          val bodyPreview =
            if (method == HttpProbeMethod.HEAD) {
              "(HEAD request — response body omitted)"
            } else {
              val rawBody = response.body?.string().orEmpty()
              if (rawBody.length > 16_384) {
                rawBody.take(16_384) + "\n\n… (truncated at 16 KB)"
              } else {
                rawBody.ifBlank { "(empty response body)" }
              }
            }

          Result.success(
            ProbeResult(
              url = response.request.url.toString(),
              method = method,
              statusCode = response.code,
              statusMessage = response.message.ifBlank { httpReasonPhrase(response.code) },
              httpProtocol = response.protocol.toString(),
              latencyMs = elapsedMs,
              tlsVersion = handshake?.tlsVersion?.javaName,
              cipherSuite = handshake?.cipherSuite?.javaName,
              certificates = certs,
              headers = headers,
              bodyPreview = bodyPreview,
              usedSelfSignedBypass = allowSelfSigned,
            )
          )
        }
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  fun isTlsVerificationFailure(throwable: Throwable): Boolean {
    var current: Throwable? = throwable
    while (current != null) {
      if (current is SSLHandshakeException ||
        current is SSLPeerUnverifiedException ||
        current is SSLException
      ) {
        return true
      }
      current = current.cause
    }
    return false
  }

  private fun buildDiagnosticSelfSignedClient(): OkHttpClient {
    val diagnosticTrustManager =
      object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
      }

    val sslContext =
      SSLContext.getInstance("TLS").apply {
        init(null, arrayOf<TrustManager>(diagnosticTrustManager), SecureRandom())
      }

    val diagnosticHostnameVerifier = HostnameVerifier { _, _ -> true }

    return OkHttpClient.Builder()
      .sslSocketFactory(sslContext.socketFactory, diagnosticTrustManager)
      .hostnameVerifier(diagnosticHostnameVerifier)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()
  }

  private fun X509Certificate.toCertificateInfo(): CertificateInfo {
    val dateFormat =
      SimpleDateFormat("yyyy-MM-dd HH:mm 'UTC'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
    val digest = MessageDigest.getInstance("SHA-256").digest(encoded)
    val sha256 = digest.joinToString(":") { byte -> "%02X".format(byte) }
    val sanList =
      runCatching {
        subjectAlternativeNames
          ?.mapNotNull { entry -> entry.getOrNull(1)?.toString() }
          ?: emptyList()
      }.getOrDefault(emptyList())

    return CertificateInfo(
      subjectDn = subjectX500Principal.name,
      issuerDn = issuerX500Principal.name,
      serialHex = serialNumber.toString(16).uppercase(Locale.US),
      validFrom = dateFormat.format(notBefore),
      validUntil = dateFormat.format(notAfter),
      sha256Fingerprint = sha256,
      signatureAlgorithm = sigAlgName,
      subjectAltNames = sanList,
      isSelfSigned = subjectX500Principal == issuerX500Principal,
    )
  }

  private fun httpReasonPhrase(code: Int): String =
    when (code) {
      200 -> "OK"
      201 -> "Created"
      204 -> "No Content"
      301 -> "Moved Permanently"
      302 -> "Found"
      400 -> "Bad Request"
      401 -> "Unauthorized"
      403 -> "Forbidden"
      404 -> "Not Found"
      500 -> "Internal Server Error"
      502 -> "Bad Gateway"
      503 -> "Service Unavailable"
      else -> "HTTP $code"
    }
}

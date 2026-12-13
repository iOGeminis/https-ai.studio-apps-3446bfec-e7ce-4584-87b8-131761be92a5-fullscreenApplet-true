package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.BlueprintConfig
import com.example.domain.ServerHandlerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sandboxDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "sandbox_tls_prefs")

data class StoredPreferences(
  val lastProbeUrl: String = "https://api.e2b.app/health",
  val allowSelfSigned: Boolean = false,
  val blueprintConfig: BlueprintConfig = BlueprintConfig(),
  val recentUrls: List<String> =
    listOf(
      "https://api.e2b.app/health",
      "https://e2b.dev",
      "https://8443-example.e2b.app",
    ),
)

class SandboxPreferencesRepository(private val context: Context) {

  private object Keys {
    val LAST_PROBE_URL = stringPreferencesKey("last_probe_url")
    val ALLOW_SELF_SIGNED = booleanPreferencesKey("allow_self_signed")
    val PORT = intPreferencesKey("blueprint_port")
    val COMMON_NAME = stringPreferencesKey("blueprint_cn")
    val VALIDITY_DAYS = intPreferencesKey("blueprint_days")
    val RSA_BITS = intPreferencesKey("blueprint_rsa_bits")
    val TEMPLATE_ID = stringPreferencesKey("blueprint_template")
    val HANDLER_MODE = stringPreferencesKey("blueprint_handler_mode")
    val RECENT_URLS = stringPreferencesKey("recent_urls")
  }

  val preferencesFlow: Flow<StoredPreferences> =
    context.sandboxDataStore.data.map { prefs ->
      val modeName = prefs[Keys.HANDLER_MODE] ?: ServerHandlerMode.SIMPLE_HTTP.name
      val handlerMode =
        runCatching { ServerHandlerMode.valueOf(modeName) }.getOrDefault(ServerHandlerMode.SIMPLE_HTTP)
      val recent =
        prefs[Keys.RECENT_URLS]
          ?.split("|")
          ?.map { it.trim() }
          ?.filter { it.isNotEmpty() }
          ?: StoredPreferences().recentUrls

      StoredPreferences(
        lastProbeUrl = prefs[Keys.LAST_PROBE_URL] ?: "https://api.e2b.app/health",
        allowSelfSigned = prefs[Keys.ALLOW_SELF_SIGNED] ?: false,
        blueprintConfig =
          BlueprintConfig(
            port = prefs[Keys.PORT] ?: 8443,
            commonName = prefs[Keys.COMMON_NAME] ?: "localhost",
            validityDays = prefs[Keys.VALIDITY_DAYS] ?: 1,
            rsaBits = prefs[Keys.RSA_BITS] ?: 2048,
            templateId = prefs[Keys.TEMPLATE_ID] ?: "base",
            handlerMode = handlerMode,
          ),
        recentUrls = recent,
      )
    }

  suspend fun saveProbeSettings(url: String, allowSelfSigned: Boolean) {
    context.sandboxDataStore.edit { prefs ->
      val trimmed = url.trim()
      if (trimmed.isNotEmpty()) {
        prefs[Keys.LAST_PROBE_URL] = trimmed
        val existing =
          prefs[Keys.RECENT_URLS]
            ?.split("|")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: StoredPreferences().recentUrls
        val updated = (listOf(trimmed) + existing.filterNot { it == trimmed }).take(5)
        prefs[Keys.RECENT_URLS] = updated.joinToString("|")
      }
      prefs[Keys.ALLOW_SELF_SIGNED] = allowSelfSigned
    }
  }

  suspend fun saveBlueprintConfig(config: BlueprintConfig) {
    context.sandboxDataStore.edit { prefs ->
      prefs[Keys.PORT] = config.port
      prefs[Keys.COMMON_NAME] = config.commonName
      prefs[Keys.VALIDITY_DAYS] = config.validityDays
      prefs[Keys.RSA_BITS] = config.rsaBits
      prefs[Keys.TEMPLATE_ID] = config.templateId
      prefs[Keys.HANDLER_MODE] = config.handlerMode.name
    }
  }
}

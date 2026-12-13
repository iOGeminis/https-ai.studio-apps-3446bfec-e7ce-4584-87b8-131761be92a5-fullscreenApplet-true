package com.example

import com.example.data.BlueprintGenerator
import com.example.domain.BlueprintConfig
import com.example.domain.ServerHandlerMode
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun `blueprint generator formats openssl and server py accurately`() {
    val config =
      BlueprintConfig(
        port = 8443,
        commonName = "sandbox.local",
        validityDays = 7,
        rsaBits = 4096,
        handlerMode = ServerHandlerMode.JSON_HEALTH,
      )
    val sslCmd = BlueprintGenerator.openSslCommand(config)
    val pyServer = BlueprintGenerator.pythonServerSource(config)
    val tsCode = BlueprintGenerator.fullTypeScriptSnippet(config)

    assertTrue(sslCmd.contains("rsa:4096"))
    assertTrue(sslCmd.contains("/CN=sandbox.local"))
    assertTrue(pyServer.contains("('0.0.0.0', 8443)"))
    assertTrue(pyServer.contains("HealthHandler"))
    assertTrue(tsCode.contains("httpsPorts: [8443]"))
  }
}

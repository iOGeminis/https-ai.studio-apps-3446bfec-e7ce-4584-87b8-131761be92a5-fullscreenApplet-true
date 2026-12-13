package com.example.data

import com.example.domain.BlueprintConfig
import com.example.domain.ServerHandlerMode

object BlueprintGenerator {

  fun openSslCommand(config: BlueprintConfig): String =
    "openssl req -x509 -newkey rsa:${config.rsaBits} " +
      "-keyout key.pem -out cert.pem -days ${config.validityDays} " +
      "-nodes -subj \"/CN=${config.commonName}\""

  fun pythonServerSource(config: BlueprintConfig): String =
    when (config.handlerMode) {
      ServerHandlerMode.SIMPLE_HTTP ->
        """
        import http.server, ssl

        server = http.server.HTTPServer(('0.0.0.0', ${config.port}), http.server.SimpleHTTPRequestHandler)
        context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        context.load_cert_chain('cert.pem', 'key.pem')
        server.socket = context.wrap_socket(server.socket, server_side=True)
        server.serve_forever()
        """.trimIndent()

      ServerHandlerMode.JSON_HEALTH ->
        """
        import http.server, json, ssl, time

        START = time.time()

        class HealthHandler(http.server.BaseHTTPRequestHandler):
            def do_GET(self):
                payload = json.dumps({
                    "status": "ok",
                    "tls": True,
                    "port": ${config.port},
                    "cn": "${config.commonName}",
                    "uptime_sec": round(time.time() - START, 2),
                }).encode("utf-8")
                self.send_response(200)
                self.send_header("Content-Type", "application/json")
                self.send_header("Content-Length", str(len(payload)))
                self.end_headers()
                self.wfile.write(payload)

        server = http.server.HTTPServer(('0.0.0.0', ${config.port}), HealthHandler)
        context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
        context.load_cert_chain('cert.pem', 'key.pem')
        server.socket = context.wrap_socket(server.socket, server_side=True)
        server.serve_forever()
        """.trimIndent()
    }

  fun fullTypeScriptSnippet(config: BlueprintConfig): String {
    val pyCode = pythonServerSource(config).replace("`", "\\`")
    return """
      import { Sandbox } from 'e2b'

      // Port ${config.port} serves HTTPS inside the sandbox
      const sandbox = await Sandbox.create('${config.templateId}', {
        network: {
          httpsPorts: [${config.port}]
        }
      })

      // Generate a self-signed certificate and start an HTTPS server on port ${config.port}
      await sandbox.commands.run(
        '${openSslCommand(config)}'
      )

      await sandbox.files.write('server.py', `$pyCode`)

      await sandbox.commands.run('python3 server.py', { background: true })

      // The public URL now proxies to the HTTPS server on port ${config.port}
      const url = `https://${'$'}{sandbox.getHost(${config.port})}`
      const response = await fetch(url)
      console.log('Response from server inside sandbox:', await response.text())
    """.trimIndent()
  }
}

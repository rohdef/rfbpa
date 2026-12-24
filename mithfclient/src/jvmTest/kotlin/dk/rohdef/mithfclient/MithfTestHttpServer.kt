package dk.rohdef.mithfclient

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress

class MithfTestHttpServer(
    private val response: String,
    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0),
) : AutoCloseable {
    init {
        server.createContext("/") { exchange ->
            exchange.requestBody.readBytes()
            val bytes = response.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
    }

    val address = server.address

    override fun close() {
        server.stop(0)
    }
}
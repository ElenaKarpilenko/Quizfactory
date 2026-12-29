package com.example.quizfactory

import com.example.quizfactory.data.*
import com.example.quizfactory.domain.Outcome
import com.sun.net.httpserver.HttpServer
import io.ktor.client.engine.cio.CIO
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class NetworkTest {
    @Test fun rankingContract() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/play") { exchange ->
            val request = exchange.requestBody.bufferedReader().use { it.readText() }
            val valid = exchange.requestMethod == "POST" &&
                json.decodeFromString<com.example.quizfactory.data.dto.PlayRequest>(request).action == "rank"
            val body = """{"ranking":["Игрок 1"],"extra":1}""".encodeToByteArray()
            exchange.sendResponseHeaders(if (valid) 200 else 400, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        val engine = CIO.create()
        val http = client(engine)
        try {
            val api = KtorOnline(http, "http://127.0.0.1:${server.address.port}")
            val result = api.play("rank", "test", "Игрок", "", null, -1, emptyList())
            assertEquals(Outcome.Ranking(listOf("Игрок 1")), result)
        } finally {
            http.close()
            engine.close()
            server.stop(0)
        }
    }
}

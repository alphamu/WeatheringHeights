package com.alimuzaffar.weatherapp.data

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test

class OpenWeatherApiTest {
    private val server = MockWebServer()
    private lateinit var api: OpenWeatherApi

    @Before
    fun start() {
        server.start()
        api = api("key")
    }

    @After
    fun stop() = server.close()

    private fun api(key: String) = OpenWeatherApi(
        key,
        "en",
        server.url("/"),
        OkHttpClient.Builder().callTimeout(500, TimeUnit.MILLISECONDS).build(),
    )

    private fun answer(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).body(body).build())

    private fun problem(api: OpenWeatherApi = this.api): Problem =
        assertThrows(WeatherException::class.java) { runBlocking { api.current(1.0, 2.0) } }.problem

    @Test
    fun `asks for the weather by coordinates, in celsius`() = runBlocking {
        answer(CURRENT)
        api.current(-33.5, 151.0)
        val url = server.takeRequest().url
        assertEquals("/data/2.5/weather", url.encodedPath)
        assertEquals("-33.5", url.queryParameter("lat"))
        assertEquals("151.0", url.queryParameter("lon"))
        assertEquals("metric", url.queryParameter("units"))
        assertEquals("key", url.queryParameter("appid"))
    }

    @Test
    fun `reads the weather and ignores what it does not know`() = runBlocking {
        answer(CURRENT)
        val entry = api.current(1.0, 2.0)
        assertEquals(1700000000L, entry.time)
        assertEquals(20.5, entry.main.celsius, 0.0)
        assertEquals(Condition(500, "light rain", "10d"), entry.conditions.single())
    }

    @Test
    fun `reads the forecast, also without a time zone`() = runBlocking {
        answer("""{"cod":"200","list":[$CURRENT],"city":{"id":1,"timezone":-3600}}""")
        assertEquals(-3600, api.forecast(1.0, 2.0).city.utcOffsetSeconds)
        answer("""{"cod":200,"list":[$CURRENT]}""")
        assertEquals(0, api.forecast(1.0, 2.0).city.utcOffsetSeconds)
    }

    @Test
    fun `reads places with and without optional fields`() = runBlocking {
        answer(
            """[{"name":"Munich","local_names":{"de":"München"},"lat":48.1,"lon":11.5,
                "country":"DE","state":"Bavaria"},{"name":"X","lat":1,"lon":2,"state":null}]""",
        )
        val (munich, x) = api.findByName("Mün chen,DE")
        assertEquals("München", munich.localNames["de"])
        assertEquals("Bavaria", munich.state)
        assertEquals(GeoPlace("X", 1.0, 2.0), x)
        val url = server.takeRequest().url
        assertEquals("/geo/1.0/direct", url.encodedPath)
        assertEquals("Mün chen,DE", url.queryParameter("q"))
        assertEquals("5", url.queryParameter("limit"))
    }

    @Test
    fun `each status has its problem`() {
        val expected = mapOf(
            401 to Problem.INVALID_KEY,
            400 to Problem.UNKNOWN_PLACE,
            404 to Problem.UNKNOWN_PLACE,
            429 to Problem.TOO_MANY_REQUESTS,
            500 to Problem.SERVER,
            503 to Problem.SERVER,
        )
        for ((code, problem) in expected) {
            answer("""{"cod":$code}""", code)
            assertEquals("$code", problem, problem())
        }
    }

    @Test
    fun `malformed and empty answers`() {
        for (body in listOf("", "<html>", "{}", "[]", """{"dt":1,"main":{}}""")) {
            answer(body)
            assertEquals(body, Problem.BAD_ANSWER, problem())
        }
    }

    @Test
    fun `no answer in time`() {
        server.enqueue(MockResponse.Builder().headersDelay(3, TimeUnit.SECONDS).build())
        assertEquals(Problem.TIMEOUT, problem())
    }

    @Test
    fun `no connection`() {
        server.enqueue(
            MockResponse.Builder().onRequestStart(SocketEffect.CloseSocket()).build(),
        )
        assertEquals(Problem.OFFLINE, problem())
        server.close()
        assertEquals(Problem.OFFLINE, problem())
    }

    @Test
    fun `without a key nothing is sent`() {
        assertEquals(Problem.NO_KEY, problem(api("")))
        assertEquals(0, server.requestCount)
    }

    private companion object {
        const val CURRENT = """{"coord":{"lon":2,"lat":1},"weather":[{"id":500,"main":"Rain",
            "description":"light rain","icon":"10d"}],"main":{"temp":20.5,"humidity":60},
            "dt":1700000000,"timezone":3600,"cod":200}"""
    }
}

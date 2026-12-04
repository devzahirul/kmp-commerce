package io.github.devzahirul.commerce.core.network

import io.github.devzahirul.commerce.core.common.AppError
import io.github.devzahirul.commerce.core.common.AppResult
import io.github.devzahirul.commerce.core.common.errorOrNull
import io.github.devzahirul.commerce.core.common.getOrNull
import io.github.devzahirul.commerce.core.network.dto.AddressDto
import io.github.devzahirul.commerce.core.network.dto.CreateOrderRequestDto
import io.github.devzahirul.commerce.core.network.dto.OrderLineRequestDto
import io.github.devzahirul.commerce.core.network.dto.toDomain
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CommerceApiTest {
    private val requests = mutableListOf<HttpRequestData>()
    private var token: String? = null

    private fun api(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): CommerceApi {
        val engine =
            MockEngine { request ->
                requests += request
                handler(request)
            }
        val client = createHttpClient(engine, NetworkConfig(baseUrl = "https://api.test/v1/", maxRetries = 0)) { token }
        return CommerceApi(client)
    }

    private fun MockRequestHandleScope.json(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private val productJson =
        """
        {"id":"p1","title":"Mug","description":"d","priceMinor":1299,"currency":"USD","imageUrl":"u",
         "category":{"id":"home","name":"Home"},"rating":4.5,"ratingCount":3,"stock":7,"newServerField":true}
        """.trimIndent()

    @Test
    fun `products request carries paging, search, category and sort`() =
        runTest {
            val result =
                api { json("""{"items":[$productJson],"page":0,"pageSize":20,"total":1}""") }
                    .products(page = 0, pageSize = 20, search = "mug", categoryId = "home", sort = "PRICE_LOW_TO_HIGH")

            val url = requests.single().url
            assertEquals("/v1/products", url.encodedPath)
            assertEquals("0", url.parameters["page"])
            assertEquals("mug", url.parameters["q"])
            assertEquals("home", url.parameters["category"])
            assertEquals("PRICE_LOW_TO_HIGH", url.parameters["sort"])
            assertEquals(
                "Mug",
                result
                    .getOrNull()!!
                    .items
                    .single()
                    .toDomain()
                    .title,
            )
        }

    @Test
    fun `blank search is omitted from the query`() =
        runTest {
            api { json("""{"items":[],"page":0,"pageSize":20,"total":0}""") }.products(0, 20, "  ", null, null)
            assertNull(requests.single().url.parameters["q"])
            assertNull(requests.single().url.parameters["category"])
        }

    @Test
    fun `unknown json fields are ignored for forward compatibility`() =
        runTest {
            val result = api { json(productJson) }.product("p1")
            assertEquals(7, result.getOrNull()?.stock)
        }

    @Test
    fun `bearer token is attached when signed in and absent otherwise`() =
        runTest {
            val api = api { json("[]") }
            api.orders()
            token = "abc"
            api.orders()
            assertNull(requests[0].headers[HttpHeaders.Authorization])
            assertEquals("Bearer abc", requests[1].headers[HttpHeaders.Authorization])
        }

    @Test
    fun `create order sends idempotency key and json body`() =
        runTest {
            val api = api { json("""{"code":"x","message":"y"}""", HttpStatusCode.Conflict) }
            val request =
                CreateOrderRequestDto(
                    lines = listOf(OrderLineRequestDto("p1", 2)),
                    shippingAddress = AddressDto("A", "L1", "", "C", "12345", "US"),
                    shippingMethod = "STANDARD",
                    paymentMethod = "CARD",
                )
            api.createOrder(request, "idem-123")

            val sent = requests.single()
            assertEquals(HttpMethod.Post, sent.method)
            assertEquals("idem-123", sent.headers[CommerceApi.IDEMPOTENCY_KEY_HEADER])
            assertTrue((sent.body as TextContent).text.contains(""""productId":"p1""""))
        }

    @Test
    fun `http status codes map to typed errors`() =
        runTest {
            val cases =
                mapOf(
                    HttpStatusCode.Unauthorized to AppError.Unauthorized,
                    HttpStatusCode.NotFound to AppError.NotFound,
                    HttpStatusCode.Conflict to AppError.Conflict("Out of stock"),
                    HttpStatusCode.ServiceUnavailable to AppError.Server(503),
                )
            cases.forEach { (status, expected) ->
                val error = api { json("""{"code":"E","message":"Out of stock"}""", status) }.product("p1").errorOrNull()
                assertEquals(expected, error, "for $status")
            }
        }

    @Test
    fun `validation errors carry field errors from the body`() =
        runTest {
            val error =
                api {
                    json(
                        """{"code":"VALIDATION","message":"Bad input","fieldErrors":{"email":"taken"}}""",
                        HttpStatusCode.UnprocessableEntity,
                    )
                }.register("A", "a@b.co", "password1").errorOrNull()

            assertEquals(AppError.Validation("Bad input", mapOf("email" to "taken")), error)
        }

    @Test
    fun `non-json error body still maps by status`() =
        runTest {
            val error = api { respond("<html>oops</html>", HttpStatusCode.BadRequest) }.product("p1").errorOrNull()
            assertIs<AppError.Validation>(error)
        }

    @Test
    fun `io failures map to Network`() =
        runTest {
            val error = api { throw IOException("socket closed") }.categories().errorOrNull()
            assertEquals(AppError.Network, error)
        }

    @Test
    fun `malformed success body maps to Unknown, not a crash`() =
        runTest {
            val result = api { json("""{"not":"a product"}""") }.product("p1")
            assertIs<AppResult.Failure>(result)
            assertIs<AppError.Unknown>(result.error)
        }

    @Test
    fun `path segments are url encoded`() =
        runTest {
            api { json(productJson) }.product("a/b c")
            assertEquals("/v1/products/a%2Fb%20c", requests.single().url.encodedPath)
        }
}

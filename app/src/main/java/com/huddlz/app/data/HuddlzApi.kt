package com.huddlz.app.data

import java.io.IOException
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.coroutines.executeAsync

/** What went wrong, in words a person can be shown. */
sealed class ApiException(message: String) : IOException(message) {
    class Unauthorized : ApiException("Please sign in again.")
    class NotFound : ApiException("This huddl is no longer available.")
    class Refused(message: String) : ApiException(message)
    class Unavailable : ApiException("huddlz couldn’t load right now. Check your connection and try again.")
}

/** huddlz.com's public API: JSON:API for huddlz, plain JSON for signing in. */
class HuddlzApi(private val baseUrl: HttpUrl) {
    private val http = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        // A session token must never follow a redirect to somewhere else.
        .followRedirects(false)
        .build()

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        ignoreUnknownKeys = true
        namingStrategy = JsonNamingStrategy.SnakeCase
    }

    suspend fun signIn(email: String, password: String): SavedSession {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
        }
        return send(Request.Builder().url(url("api/auth/sign_in")).post(body.toString().toRequestBody(JSON)))
    }

    suspend fun signOut(token: String) {
        execute(Request.Builder().url(url("api/auth/sign_out")).delete(), token)
    }

    suspend fun search(search: Search, token: String?): HuddlPage {
        val url = url("api/json/huddlz") {
            addQueryParameter("date_filter", search.dates.value)
            addQueryParameter("search_time_zone", ZoneId.systemDefault().id)
            addQueryParameter("page[limit]", "20")
            if (search.text.isNotBlank()) addQueryParameter("query", search.text.trim())
            search.type?.let { addQueryParameter("event_type", typeName(it)) }
            huddlFields()
        }
        return page(url, token)
    }

    /** Takes only the query of the API's own link, so the token can't be sent anywhere else. */
    suspend fun nextPage(next: String, token: String?): HuddlPage =
        page(url("api/json/huddlz") { encodedQuery(next) }, token)

    suspend fun huddl(id: String, token: String?): Huddl {
        val url = url("api/json/huddlz") {
            addPathSegment(id)
            huddlFields()
        }
        return send<HuddlDocument>(Request.Builder().url(url), token).toHuddl()
    }

    suspend fun agenda(token: String): List<Huddl> {
        val url = url("api/json/huddlz/upcoming") {
            addQueryParameter("filter[attendance_state][in][]", "confirmed")
            addQueryParameter("filter[attendance_state][in][]", "waitlisted")
            huddlFields()
        }
        return send<HuddlListDocument>(Request.Builder().url(url), token).toHuddlz().sortedBy { it.startsAt }
    }

    suspend fun changeRsvp(id: String, action: RsvpAction, token: String): Huddl {
        val url = url("api/json/huddlz") {
            addPathSegment(id)
            addPathSegment(action.path)
            huddlFields()
        }
        val body = buildJsonObject {
            putJsonObject("data") {
                put("type", "huddl")
                put("id", id)
                putJsonObject("attributes") {}
            }
        }
        val request = Request.Builder().url(url).patch(jsonApiBody(body))
        return send<HuddlDocument>(request, token).toHuddl()
    }

    /** Sent as bytes: given text, OkHttp adds a charset to the content type, which JSON:API forbids. */
    private fun jsonApiBody(body: JsonObject) = body.toString().encodeToByteArray().toRequestBody(JSON_API)

    private suspend fun page(url: HttpUrl, token: String?): HuddlPage {
        val document = send<HuddlListDocument>(Request.Builder().url(url), token)
        return HuddlPage(document.toHuddlz(), document.links.next?.toHttpUrlOrNull()?.encodedQuery)
    }

    private fun url(path: String, build: HttpUrl.Builder.() -> Unit = {}) =
        baseUrl.newBuilder().addPathSegments(path).apply(build).build()

    private fun typeName(type: HuddlType) = json.encodeToString(HuddlType.serializer(), type).trim('"')

    private suspend inline fun <reified T> send(request: Request.Builder, token: String? = null): T {
        val body = execute(request, token)
        return try {
            json.decodeFromString<T>(body)
        } catch (_: SerializationException) {
            throw ApiException.Unavailable()
        }
    }

    private suspend fun execute(request: Request.Builder, token: String?): String {
        request.header("Accept", if (isJsonApi(request)) "application/vnd.api+json" else "application/json")
        token?.let { request.header("Authorization", "Bearer $it") }
        return try {
            withContext(Dispatchers.IO) {
                http.newCall(request.build()).executeAsync().use { response ->
                    val body = response.body.string()
                    if (response.isSuccessful) body else throw failure(response.code, body)
                }
            }
        } catch (e: ApiException) {
            throw e
        } catch (_: IOException) {
            // A request dropped because its screen moved on is not a lost connection.
            currentCoroutineContext().ensureActive()
            throw ApiException.Unavailable()
        }
    }

    private fun isJsonApi(request: Request.Builder) = request.build().url.encodedPath.startsWith("/api/json")

    private fun failure(code: Int, body: String): ApiException = when (code) {
        401 -> ApiException.Unauthorized()
        403 -> ApiException.Refused(
            accountError(body) ?: "That didn’t work. If you haven’t confirmed your email address yet, confirm it and try again.",
        )
        404 -> ApiException.NotFound()
        400, 422 -> ApiException.Refused(readableError(body) ?: "That didn’t work. Please try again.")
        429 -> ApiException.Refused("Too many attempts. Please wait a moment and try again.")
        else -> ApiException.Unavailable()
    }

    /** The server's own reason, unless it reads like an internal error. */
    private fun readableError(body: String): String? {
        val problems = runCatching { json.decodeFromString<Problems>(body).errors }.getOrDefault(emptyList())
        return problems.firstNotNullOfOrNull { it.detail ?: it.message }
            ?.trim()
            ?.takeIf { text -> text.isNotEmpty() && text.length <= 240 && text.none(Char::isISOControl) }
    }

    /** Why signing in was turned away, such as "This account is suspended". */
    private fun accountError(body: String): String? = runCatching { json.decodeFromString<AccountProblem>(body).error }.getOrNull()

    @Serializable
    private data class AccountProblem(val error: String)

    @Serializable
    private data class Problems(val errors: List<Problem> = emptyList())

    @Serializable
    private data class Problem(val detail: String? = null, val message: String? = null)

    private companion object {
        val JSON = "application/json".toMediaType()
        val JSON_API = "application/vnd.api+json".toMediaType()

        val HUDDL_FIELDS = listOf(
            "title", "description", "starts_at", "ends_at", "time_zone", "event_type", "physical_location",
            "image_url", "status", "cancellation_reason", "attendance_state", "visible_virtual_link",
        ).joinToString(",")

        fun HttpUrl.Builder.huddlFields() {
            addQueryParameter("include", "group")
            addQueryParameter("fields[group]", "name,slug")
            addQueryParameter("fields[huddl]", HUDDL_FIELDS)
        }
    }
}

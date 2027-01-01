package com.huddlz.app.data

import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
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
    class NotFound : ApiException("It may have been removed, or only members can see it.")
    class Refused(message: String) : ApiException(message)
    class Unavailable : ApiException("Couldn’t reach huddlz. Check your connection and try again.")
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
        coerceInputValues = true
        namingStrategy = JsonNamingStrategy.SnakeCase
    }

    suspend fun signIn(email: String, password: String): SavedSession {
        val body = buildJsonObject {
            put("email", email)
            put("password", password)
        }
        return send(Request.Builder().url(url("api/auth/sign_in")).post(body.toString().toRequestBody(JSON)))
    }

    suspend fun signUp(name: String, email: String, password: String): SavedSession {
        val body = buildJsonObject {
            put("display_name", name)
            put("email", email)
            put("password", password)
            put("password_confirmation", password)
            put("legal_acceptance", true)
        }
        return send(Request.Builder().url(url("api/auth/register")).post(body.toString().toRequestBody(JSON)), explain = ::registrationError)
    }

    /** The server's own words are for developers and can repeat the password, so only its field names are used. */
    private fun registrationError(body: String): String? {
        val problems = problems(body)
        val fields = problems.map { it.field }
        return when {
            "display_name" in fields -> "Choose a display name of up to 70 characters."
            "email" in fields && problems.any { "already been taken" in it.message.orEmpty() } -> "That email already has an account. Sign in instead."
            "email" in fields -> "Check your email address and try again."
            "password" in fields -> "Use a password of at least 8 characters."
            else -> null
        }
    }

    suspend fun resetPassword(email: String) {
        val body = buildJsonObject { put("email", email) }
        execute(Request.Builder().url(url("api/auth/password_reset")).post(body.toString().toRequestBody(JSON)), null)
    }

    suspend fun deleteAccount(password: String, token: String) {
        val body = buildJsonObject { put("password", password) }
        execute(Request.Builder().url(url("api/auth/account")).delete(body.toString().toRequestBody(JSON)), token)
    }

    /** The one change the JSON API doesn't offer, so it goes through GraphQL. */
    suspend fun saveDisplayName(userId: String, name: String, token: String) {
        val body = buildJsonObject {
            put("query", "mutation(\$id: ID!, \$input: UpdateDisplayNameInput!) { updateDisplayName(id: \$id, input: \$input) { errors { message } } }")
            putJsonObject("variables") {
                put("id", userId)
                putJsonObject("input") { put("displayName", name) }
            }
        }
        val answer = send<NameSaved>(Request.Builder().url(url("gql")).post(body.toString().toRequestBody(JSON)), token)
        val saved = answer.data?.values?.singleOrNull() ?: throw ApiException.Unavailable()
        if (saved.errors.isNotEmpty()) throw ApiException.Refused("Choose a display name of up to 70 characters.")
    }

    /** The search the signed-in person's profile starts from: near home, if they've said where that is. */
    suspend fun startingSearch(token: String): Search {
        val defaults = send<Profile>(Request.Builder().url(url("api/json/profile")), token).searchDefaults
        return Search(place = defaults.homeLocation?.let { Place(it.label ?: "Home", it.latitude, it.longitude) }, miles = defaults.distanceMiles)
    }

    suspend fun signOut(token: String) {
        execute(Request.Builder().url(url("api/auth/sign_out")).delete(), token)
    }

    suspend fun search(search: Search, token: String?): Page<Huddl> {
        val url = url("api/json/huddlz") {
            addQueryParameter("date_filter", search.dates.value)
            addQueryParameter("search_time_zone", ZoneId.systemDefault().id)
            addQueryParameter("page[limit]", "20")
            if (search.text.isNotBlank()) addQueryParameter("query", search.text.trim())
            search.type?.let { addQueryParameter("event_type", typeName(it)) }
            search.place?.let {
                addQueryParameter("search_latitude", it.latitude.toString())
                addQueryParameter("search_longitude", it.longitude.toString())
                addQueryParameter("distance_miles", search.miles.toString())
            }
            huddlFields()
        }
        return page(url, token)
    }

    /** Takes only the query of the API's own link, so the token can't be sent anywhere else. */
    suspend fun nextPage(next: String, token: String?): Page<Huddl> = page(url("api/json/huddlz") { encodedQuery(next) }, token)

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

    suspend fun attendees(huddlId: String, token: String): List<Attendee> {
        val url = url("api/json/huddl_attendees/by_huddl") { addQueryParameter("huddl_id", huddlId) }
        return send<ListDocument<AttendeeAttributes>>(Request.Builder().url(url), token).data.map {
            Attendee(it.id, it.attributes.displayName ?: "Someone", it.attributes.pictureUrl, it.attributes.waitlistedAt != null)
        }
    }

    suspend fun updates(huddlId: String, token: String): List<HuddlUpdate> {
        val url = url("api/json/huddl_updates/by_huddl") { addQueryParameter("huddl_id", huddlId) }
        return send<ListDocument<UpdateAttributes>>(Request.Builder().url(url), token).data.map {
            HuddlUpdate(it.id, it.attributes.authorName ?: "An organizer", it.attributes.body, Instant.parse(it.attributes.sentAt))
        }
    }

    suspend fun groups(text: String): Page<Group> = groupPage(
        url("api/json/groups/search") {
            addQueryParameter("page[limit]", "20")
            if (text.isNotBlank()) addQueryParameter("search", text.trim())
        },
        token = null,
    )

    suspend fun nextGroups(next: String): Page<Group> = groupPage(url("api/json/groups/search") { encodedQuery(next) }, token = null)

    suspend fun myGroups(token: String): List<Group> {
        val groups = mutableListOf<Group>()
        var next: String? = "page[limit]=50"
        while (next != null) {
            val query = next
            val page = groupPage(url("api/json/groups/mine") { encodedQuery(query) }, token)
            groups += page.items
            next = page.next?.takeIf { it != query && page.items.isNotEmpty() }
        }
        return groups
    }

    suspend fun group(id: String, token: String?): Group {
        val url = url("api/json/groups") {
            addPathSegment(id)
            addQueryParameter("fields[group]", "name,slug,description,location,image_url,owned_by_me")
        }
        return send<GroupDocument>(Request.Builder().url(url), token).data.toGroup()
    }

    suspend fun groupHuddlz(id: String, token: String?): Page<Huddl> = page(
        url("api/json/huddlz/by_group") {
            addQueryParameter("group_id", id)
            addQueryParameter("page[limit]", "20")
            huddlFields()
        },
        token,
    )

    suspend fun nextGroupHuddlz(next: String, token: String?): Page<Huddl> =
        page(url("api/json/huddlz/by_group") { encodedQuery(next) }, token)

    suspend fun isMember(groupId: String, token: String): Boolean {
        val url = url("api/json/groups/mine") { addQueryParameter("filter[id][eq]", groupId) }
        return send<GroupListDocument>(Request.Builder().url(url), token).data.any { it.id == groupId }
    }

    suspend fun joinGroup(groupId: String, token: String) {
        val body = resource("group_member") { put("group_id", groupId) }
        execute(Request.Builder().url(url("api/json/group_members/join")).post(jsonApiBody(body)), token)
    }

    /** Memberships don't say whose or which group's they are, but only one is both mine and this group's. */
    suspend fun leaveGroup(groupId: String, token: String) {
        suspend fun ids(url: HttpUrl) = send<ListDocument<NoAttributes>>(Request.Builder().url(url), token).data.map { it.id }.toSet()
        val mine = ids(url("api/json/group_members/mine"))
        val membership = ids(url("api/json/group_members/by_group") { addQueryParameter("group_id", groupId) }).intersect(mine).singleOrNull()
            ?: throw ApiException.Unavailable()
        val request = Request.Builder().url(url("api/json/group_members") { addPathSegment(membership) }).delete()
        execute(request, token)
    }

    suspend fun report(subject: Subject, reason: ReportReason, details: String, token: String) {
        // This route takes its inputs directly under "data".
        val body = buildJsonObject {
            putJsonObject("data") {
                put(subject.key, subject.id)
                put("reason", reason.value)
                if (details.isNotBlank()) put("details", details.trim())
            }
        }
        execute(Request.Builder().url(url("api/json/account_reports/${subject.route}")).post(jsonApiBody(body)), token)
    }

    suspend fun block(subject: Subject, token: String) {
        val body = resource("user_block") { put(subject.key, subject.id) }
        execute(Request.Builder().url(url("api/json/blocks/${subject.route}")).post(jsonApiBody(body)), token)
    }

    suspend fun blocked(token: String): List<BlockedPerson> =
        send<ListDocument<BlockAttributes>>(Request.Builder().url(url("api/json/blocks")), token).data
            .map { BlockedPerson(it.id, it.attributes.blockedUserName ?: "Someone you blocked") }

    suspend fun unblock(id: String, token: String) {
        execute(Request.Builder().url(url("api/json/blocks") { addPathSegment(id) }).delete(), token)
    }

    private val Subject.route get() = if (this is Subject.Organizer) "organizer" else "group"
    private val Subject.key get() = if (this is Subject.Organizer) "huddl_id" else "group_id"

    private suspend fun page(url: HttpUrl, token: String?): Page<Huddl> {
        val document = send<HuddlListDocument>(Request.Builder().url(url), token)
        return Page(document.toHuddlz(), document.links.query())
    }

    private suspend fun groupPage(url: HttpUrl, token: String?): Page<Group> {
        val document = send<GroupListDocument>(Request.Builder().url(url), token)
        return Page(document.data.map { it.toGroup() }, document.links.query())
    }

    private fun Links.query() = next?.toHttpUrlOrNull()?.encodedQuery

    private fun resource(type: String, attributes: JsonObjectBuilder.() -> Unit) = buildJsonObject {
        putJsonObject("data") {
            put("type", type)
            putJsonObject("attributes", attributes)
        }
    }

    private fun url(path: String, build: HttpUrl.Builder.() -> Unit = {}) =
        baseUrl.newBuilder().addPathSegments(path).apply(build).build()

    private fun typeName(type: HuddlType) = json.encodeToString(HuddlType.serializer(), type).trim('"')

    private suspend inline fun <reified T> send(
        request: Request.Builder,
        token: String? = null,
        noinline explain: (String) -> String? = ::readableError,
    ): T {
        val body = execute(request, token, explain)
        return try {
            json.decodeFromString<T>(body)
        } catch (_: SerializationException) {
            throw ApiException.Unavailable()
        }
    }

    /** `explain` finds the words for people in an answer that turns the request down. */
    private suspend fun execute(request: Request.Builder, token: String?, explain: (String) -> String? = ::readableError): String {
        request.header("Accept", if (isJsonApi(request)) "application/vnd.api+json" else "application/json")
        token?.let { request.header("Authorization", "Bearer $it") }
        return try {
            withContext(Dispatchers.IO) {
                http.newCall(request.build()).executeAsync().use { response ->
                    val body = response.body.string()
                    if (response.isSuccessful) body else throw failure(response.code, body, explain)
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

    private fun failure(code: Int, body: String, explain: (String) -> String?): ApiException = when (code) {
        401 -> ApiException.Unauthorized()
        403 -> ApiException.Refused(
            accountError(body) ?: "That didn’t work. If you haven’t confirmed your email address yet, confirm it and try again.",
        )
        404 -> ApiException.NotFound()
        400, 422 -> ApiException.Refused(explain(body) ?: "That didn’t work. Please try again.")
        429 -> ApiException.Refused("Too many attempts. Please wait a moment and try again.")
        else -> ApiException.Unavailable()
    }

    /** The server's own reason, unless it reads like an internal error. */
    private fun readableError(body: String): String? = problems(body)
        .firstNotNullOfOrNull { it.detail ?: it.message }
        ?.trim()
        ?.takeIf { text -> text.isNotEmpty() && text.length <= 240 && text.none(Char::isISOControl) }

    private fun problems(body: String): List<Problem> =
        runCatching { json.decodeFromString<Problems>(body).errors }.getOrDefault(emptyList())

    /** Why signing in was turned away, such as "This account is suspended". */
    private fun accountError(body: String): String? = runCatching { json.decodeFromString<AccountProblem>(body).error }.getOrNull()

    @Serializable
    private data class NameSaved(val data: Map<String, Result?>? = null) {
        @Serializable
        data class Result(val errors: List<Problem> = emptyList())
    }

    @Serializable
    private data class Profile(val searchDefaults: Defaults) {
        @Serializable
        data class Defaults(val distanceMiles: Int, val homeLocation: Home? = null)

        @Serializable
        data class Home(val label: String? = null, val latitude: Double, val longitude: Double)
    }

    @Serializable
    private data class AccountProblem(val error: String)

    @Serializable
    private data class Problems(val errors: List<Problem> = emptyList())

    @Serializable
    private data class Problem(val detail: String? = null, val message: String? = null, val field: String? = null)

    private companion object {
        val JSON = "application/json".toMediaType()
        val JSON_API = "application/vnd.api+json".toMediaType()

        val HUDDL_FIELDS = listOf(
            "title", "description", "starts_at", "ends_at", "time_zone", "event_type", "physical_location",
            "image_url", "status", "cancellation_reason", "attendance_state", "organized_by_me", "visible_virtual_link",
        ).joinToString(",")

        fun HttpUrl.Builder.huddlFields() {
            addQueryParameter("include", "group")
            addQueryParameter("fields[group]", "name,slug")
            addQueryParameter("fields[huddl]", HUDDL_FIELDS)
        }
    }
}

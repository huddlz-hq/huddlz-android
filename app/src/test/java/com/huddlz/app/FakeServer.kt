package com.huddlz.app

import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.HuddlzApi
import com.huddlz.app.data.SavedSession
import com.huddlz.app.data.SessionStore
import com.huddlz.app.data.User
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.rules.ExternalResource

/** Stands in for huddlz.com. Everything on the app's side of the network is real. */
@OptIn(ExperimentalCoroutinesApi::class)
class FakeServer : ExternalResource() {
    private val server = MockWebServer()
    val requests = CopyOnWriteArrayList<RecordedRequest>()
    val saved = MemoryStore()

    /** Answers each request; a test replaces it to change what the server says. */
    @Volatile var answer: (RecordedRequest) -> MockResponse = { list() }

    override fun before() {
        Dispatchers.setMain(Dispatchers.Default.limitedParallelism(1))
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                requests += request
                // The real server turns away a JSON:API body whose content type says anything more.
                val isJsonApi = request.url.encodedPath.startsWith("/api/json")
                val hasBody = (request.body?.size ?: 0) > 0
                if (isJsonApi && hasBody && request.headers["Content-Type"] != "application/vnd.api+json") return json("{}", 415)
                return answer(request)
            }
        }
        server.start()
    }

    override fun after() {
        server.close()
        Dispatchers.resetMain()
    }

    /** The app as it starts: reads whatever sign-in was saved. */
    fun launch(signedIn: Boolean = false): Huddlz {
        if (signedIn) saved.session = SavedSession("token", User("u1", "ada@example.com", "Ada"))
        return Huddlz(HuddlzApi(server.url("/")), saved)
    }

    fun paths() = requests.map { "${it.method} ${it.url.encodedPath}" }
}

class MemoryStore : SessionStore {
    @Volatile var session: SavedSession? = null
    override fun load() = session
    override fun save(session: SavedSession?) {
        this.session = session
    }
}

/** Waits until the screen shows what a person is waiting for. */
fun <T> StateFlow<T>.await(ready: (T) -> Boolean): T = runBlocking {
    try {
        withTimeout(5.seconds) { first(ready) }
    } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
        throw AssertionError("Still showing $value", e)
    }
}

val RecordedRequest.token: String? get() = headers["Authorization"]?.removePrefix("Bearer ")

fun huddl(
    id: String,
    title: String = id,
    starts: String = "2099-01-05T12:00:00Z",
    ends: String = "2099-01-05T13:00:00Z",
    zone: String = "America/New_York",
    attendance: String = "none",
) = """
    {"type":"huddl","id":"$id","links":{},"meta":{},
     "attributes":{"title":"$title","description":"Bring a laptop.","starts_at":"$starts","ends_at":"$ends",
       "time_zone":"$zone","event_type":"in_person","physical_location":"Pour Mike's, Saint Johns, FL",
       "image_url":null,"status":"upcoming","cancellation_reason":null,"attendance_state":"$attendance"},
     "relationships":{"group":{"data":{"type":"group","id":"g1"},"links":{}}}}
"""

private const val GROUP = """[{"type":"group","id":"g1","attributes":{"name":"Code and Coffee","slug":"code-and-coffee"}}]"""

fun list(vararg huddlz: String, next: String? = null) =
    json("""{"data":[${huddlz.joinToString(",")}],"included":$GROUP,"links":{"next":${next?.let { "\"$it\"" }}}}""")

fun one(huddl: String) = json("""{"data":$huddl,"included":$GROUP,"links":{}}""")

fun refusal(code: Int, detail: String) = json("""{"errors":[{"detail":"$detail"}]}""", code)

fun json(body: String, code: Int = 200) = MockResponse(code = code, body = body)

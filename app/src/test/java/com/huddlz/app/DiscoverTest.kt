package com.huddlz.app

import com.huddlz.app.data.Attendance
import com.huddlz.app.data.DateFilter
import com.huddlz.app.data.HuddlType
import com.huddlz.app.data.Place
import com.huddlz.app.data.RsvpAction
import com.huddlz.app.data.Subject
import com.huddlz.app.discover.DiscoverViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DiscoverTest {
    @get:Rule val server = FakeServer()

    @Test fun `a visitor sees upcoming huddlz and who hosts them`() {
        server.answer = { list(huddl("coffee", "Code and Coffee")) }

        val shown = DiscoverViewModel(server.launch()).results.await { !it.loading }.items.single()

        assertEquals("Code and Coffee", shown.title)
        assertEquals("Code and Coffee", shown.group?.name)
        assertEquals("Pour Mike's", shown.venue)
        assertNull(server.requests.single().token)
    }

    @Test fun `typing searches once, for the last thing typed`() {
        server.answer = { list(huddl(it.url.queryParameter("query") ?: "everything")) }
        val discover = DiscoverViewModel(server.launch())
        discover.results.await { !it.loading }

        discover.type("c")
        discover.type("co")
        discover.type("coffee")

        discover.results.await { state -> state.items.any { it.id == "coffee" } }
        assertEquals(listOf(null, "coffee"), server.requests.map { it.url.queryParameter("query") })
    }

    @Test fun `filters narrow the list and clearing brings everything back`() {
        server.answer = { list(huddl(it.url.queryParameter("event_type") ?: "everything")) }
        val discover = DiscoverViewModel(server.launch())
        discover.results.await { !it.loading }

        discover.pick(DateFilter.ThisWeek)
        discover.pick(HuddlType.Online)
        discover.results.await { state -> state.items.any { it.id == "virtual" } }
        assertEquals("this_week", server.requests.last().url.queryParameter("date_filter"))

        discover.clear()
        discover.results.await { state -> state.items.any { it.id == "everything" } }
    }

    @Test fun `a failed search can be tried again`() {
        server.answer = { json("", 500) }
        val discover = DiscoverViewModel(server.launch())
        discover.results.await { it.error != null && !it.loading }

        server.answer = { list(huddl("coffee")) }
        discover.retry()

        assertNull(discover.results.await { it.items.isNotEmpty() && !it.loading }.error)
    }

    @Test fun `scrolling adds the next huddlz and never follows a link elsewhere`() {
        server.answer = {
            if (it.url.queryParameter("page[after]") == null) list(huddl("one"), next = "https://elsewhere.example/steal?page[after]=abc")
            else list(huddl("one"), huddl("two"))
        }
        val discover = DiscoverViewModel(server.launch(signedIn = true))
        discover.results.await { !it.loading }

        discover.loadMore()

        assertEquals(listOf("one", "two"), discover.results.await { it.items.size > 1 }.items.map { it.id })
        assertEquals("GET /api/json/huddlz", server.paths().last())
    }

    @Test fun `huddlz stay on screen when more of them, or newer ones, don't arrive`() {
        server.answer = { list(huddl("one"), next = "https://huddlz.com/api/json/huddlz?page[after]=abc") }
        val discover = DiscoverViewModel(server.launch())
        discover.results.await { !it.loading }
        server.answer = { json("", 503) }

        discover.loadMore()
        assertEquals(1, discover.results.await { it.moreFailed }.items.size)

        discover.refresh()
        assertEquals(1, discover.results.await { it.error != null && !it.refreshing }.items.size)
    }

    @Test fun `someone whose sign-in has ended keeps browsing as a visitor`() {
        server.answer = { if (it.token != null) json("{}", 401) else list(huddl("coffee")) }
        val app = server.launch(signedIn = true)

        val state = DiscoverViewModel(app).results.await { it.items.isNotEmpty() }

        assertNull(state.error)
        assertNull(app.user.value)
        assertTrue(app.sessionExpired.value)
        assertNull(server.saved.session)
    }

    @Test fun `an RSVP made on a huddl's page shows on its card`() {
        server.answer = { if (it.method == "PATCH") one(huddl("coffee", attendance = "confirmed")) else list(huddl("coffee"), huddl("walk")) }
        val app = server.launch(signedIn = true)
        val discover = DiscoverViewModel(app)
        discover.results.await { !it.loading }

        runBlocking { app.changeRsvp("coffee", RsvpAction.Rsvp) }

        val shown = discover.results.await { state -> state.items.any { it.attendance == Attendance.Going } }
        assertEquals(listOf(Attendance.Going, Attendance.None), shown.items.map { it.attendance })
    }

    @Test fun `someone with a home city starts with what's near it, until they look elsewhere`() {
        server.answer = {
            if (it.url.encodedPath.endsWith("/profile")) json(
                """{"id":"u1","search_defaults":{"distance_miles":50,"home_location":{"label":"Saint Augustine, FL","latitude":29.9,"longitude":-81.3,"time_zone":"America/New_York"}}}""",
            )
            else list(huddl(it.url.run { "${queryParameter("search_latitude")} within ${queryParameter("distance_miles")}" }))
        }
        val discover = DiscoverViewModel(server.launch(signedIn = true))
        discover.results.await { state -> state.items.any { it.id == "29.9 within 50" } }
        assertEquals("Saint Augustine, FL", discover.home.value?.name)

        discover.pick(Place("Boston, Massachusetts", 42.3, -71.0), 10)
        discover.results.await { state -> state.items.any { it.id == "42.3 within 10" } }

        discover.pick(null, 10)
        discover.results.await { state -> state.items.any { it.id == "null within null" } }
    }

    @Test fun `blocking an organizer takes their huddlz off the list`() {
        var blocked = false
        server.answer = {
            if (it.method == "POST") json("{}", 201).also { blocked = true }
            else if (blocked) list(huddl("walk")) else list(huddl("coffee"), huddl("walk"))
        }
        val app = server.launch(signedIn = true)
        val discover = DiscoverViewModel(app)
        discover.results.await { it.items.size == 2 }

        runBlocking { app.block(Subject.Organizer("coffee")) }

        discover.results.await { it.items.size == 1 }
        val request = server.requests.first { it.method == "POST" }
        assertEquals("/api/json/blocks/organizer", request.url.encodedPath)
        assertEquals("""{"data":{"type":"user_block","attributes":{"huddl_id":"coffee"}}}""", request.body?.utf8())
    }

    @Test fun `a kind of huddl this version doesn't know doesn't hide the rest`() {
        server.answer = { list(huddl("coffee"), huddl("headset").replace("in_person", "virtual_reality").replace("\"upcoming\"", "\"postponed\"")) }

        assertEquals(2, DiscoverViewModel(server.launch()).results.await { !it.loading }.items.size)
    }
}

package com.huddlz.app

import com.huddlz.app.data.Attendance
import com.huddlz.app.data.DateFilter
import com.huddlz.app.data.HuddlType
import com.huddlz.app.data.RsvpAction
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

        val shown = DiscoverViewModel(server.launch()).state.await { !it.loading }.huddlz.single()

        assertEquals("Code and Coffee", shown.title)
        assertEquals("Code and Coffee", shown.group?.name)
        assertEquals("Pour Mike's", shown.venue)
        assertNull(server.requests.single().token)
    }

    @Test fun `typing searches once, for the last thing typed`() {
        server.answer = { list(huddl(it.url.queryParameter("query") ?: "everything")) }
        val discover = DiscoverViewModel(server.launch())
        discover.state.await { !it.loading }

        discover.type("c")
        discover.type("co")
        discover.type("coffee")

        discover.state.await { state -> state.huddlz.any { it.id == "coffee" } }
        assertEquals(listOf(null, "coffee"), server.requests.map { it.url.queryParameter("query") })
    }

    @Test fun `filters narrow the list and clearing brings everything back`() {
        server.answer = { list(huddl(it.url.queryParameter("event_type") ?: "everything")) }
        val discover = DiscoverViewModel(server.launch())
        discover.state.await { !it.loading }

        discover.pick(DateFilter.ThisWeek)
        discover.pick(HuddlType.Online)
        discover.state.await { state -> state.huddlz.any { it.id == "virtual" } }
        assertEquals("this_week", server.requests.last().url.queryParameter("date_filter"))

        discover.clear()
        discover.state.await { state -> state.huddlz.any { it.id == "everything" } }
    }

    @Test fun `a failed search can be tried again`() {
        server.answer = { json("", 500) }
        val discover = DiscoverViewModel(server.launch())
        discover.state.await { it.error != null && !it.loading }

        server.answer = { list(huddl("coffee")) }
        discover.retry()

        assertNull(discover.state.await { it.huddlz.isNotEmpty() && !it.loading }.error)
    }

    @Test fun `scrolling adds the next huddlz and never follows a link elsewhere`() {
        server.answer = {
            if (it.url.queryParameter("page[after]") == null) list(huddl("one"), next = "https://elsewhere.example/steal?page[after]=abc")
            else list(huddl("one"), huddl("two"))
        }
        val discover = DiscoverViewModel(server.launch(signedIn = true))
        discover.state.await { !it.loading }

        discover.loadMore()

        assertEquals(listOf("one", "two"), discover.state.await { it.huddlz.size > 1 }.huddlz.map { it.id })
        assertEquals("GET /api/json/huddlz", server.paths().last())
    }

    @Test fun `huddlz stay on screen when more of them, or newer ones, don't arrive`() {
        server.answer = { list(huddl("one"), next = "https://huddlz.com/api/json/huddlz?page[after]=abc") }
        val discover = DiscoverViewModel(server.launch())
        discover.state.await { !it.loading }
        server.answer = { json("", 503) }

        discover.loadMore()
        assertEquals(1, discover.state.await { it.moreFailed }.huddlz.size)

        discover.refresh()
        assertEquals(1, discover.state.await { it.error != null && !it.refreshing }.huddlz.size)
    }

    @Test fun `someone whose sign-in has ended keeps browsing as a visitor`() {
        server.answer = { if (it.token != null) json("{}", 401) else list(huddl("coffee")) }
        val app = server.launch(signedIn = true)

        val state = DiscoverViewModel(app).state.await { it.huddlz.isNotEmpty() }

        assertNull(state.error)
        assertNull(app.user.value)
        assertTrue(app.sessionExpired.value)
        assertNull(server.saved.session)
    }

    @Test fun `an RSVP made on a huddl's page shows on its card`() {
        server.answer = { if (it.method == "PATCH") one(huddl("coffee", attendance = "confirmed")) else list(huddl("coffee"), huddl("walk")) }
        val app = server.launch(signedIn = true)
        val discover = DiscoverViewModel(app)
        discover.state.await { !it.loading }

        runBlocking { app.changeRsvp("coffee", RsvpAction.Rsvp) }

        val shown = discover.state.await { state -> state.huddlz.any { it.attendance == Attendance.Going } }
        assertEquals(listOf(Attendance.Going, Attendance.None), shown.huddlz.map { it.attendance })
    }
}

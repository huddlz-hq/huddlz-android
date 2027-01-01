package com.huddlz.app

import com.huddlz.app.data.Attendance
import com.huddlz.app.data.RsvpAction
import com.huddlz.app.huddl.HuddlViewModel
import com.huddlz.app.ui.startDayAndTime
import com.huddlz.app.ui.timeRange
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class HuddlTest {
    @get:Rule val server = FakeServer()

    @Before fun english() = Locale.setDefault(Locale.US)

    private fun open(signedIn: Boolean = true) =
        HuddlViewModel("coffee", server.launch(signedIn)).also { page ->
            page.load()
            page.state.await { it.huddl != null || it.error != null }
        }

    @Test fun `RSVPing and then cancelling`() {
        server.answer = { request ->
            val going = request.url.encodedPath.endsWith("/rsvp")
            one(huddl("coffee", attendance = if (going) "confirmed" else "none"))
        }
        val page = open()

        page.changeRsvp(RsvpAction.Rsvp)
        page.state.await { it.huddl?.attendance == Attendance.Going && !it.savingRsvp }

        page.changeRsvp(RsvpAction.Cancel)
        page.state.await { it.huddl?.attendance == Attendance.None && !it.savingRsvp }
        assertEquals(
            listOf("GET /api/json/huddlz/coffee", "PATCH /api/json/huddlz/coffee/rsvp", "PATCH /api/json/huddlz/coffee/cancel_rsvp"),
            server.paths(),
        )
    }

    @Test fun `a full huddl offers its waitlist`() {
        server.answer = {
            when (it.url.pathSegments.last()) {
                "rsvp" -> refusal(400, "This huddl is full")
                "join_waitlist" -> one(huddl("coffee", attendance = "waitlisted"))
                else -> one(huddl("coffee"))
            }
        }
        val page = open()

        page.changeRsvp(RsvpAction.Rsvp)
        assertNull(page.state.await { it.full && !it.savingRsvp }.rsvpError)

        page.changeRsvp(RsvpAction.JoinWaitlist)
        assertFalse(page.state.await { it.huddl?.attendance == Attendance.Waitlisted }.full)
    }

    @Test fun `a refused RSVP says why and leaves the page alone`() {
        server.answer = { if (it.method == "PATCH") json("{}", 403) else one(huddl("coffee")) }
        val page = open()

        page.changeRsvp(RsvpAction.Rsvp)

        val state = page.state.await { it.rsvpError != null && !it.savingRsvp }
        assertEquals(Attendance.None, state.huddl?.attendance)
    }

    @Test fun `RSVPing after the sign-in has ended asks for it again`() {
        server.answer = { if (it.method == "PATCH") json("{}", 401) else one(huddl("coffee")) }
        val page = open()

        page.changeRsvp(RsvpAction.Rsvp)

        assertNotNull(page.state.await { !it.signedIn && !it.savingRsvp }.huddl)
    }

    @Test fun `a page already open survives a lost connection, but not a removed huddl`() {
        server.answer = { one(huddl("coffee")) }
        val page = open()

        server.answer = { json("", 503) }
        page.load()
        Thread.sleep(200)
        assertNotNull(page.state.value.huddl)

        server.answer = { json("{}", 404) }
        page.load()
        assertEquals("This huddl is no longer available.", page.state.await { it.huddl == null && it.error != null }.error)
    }

    @Test fun `times read in the huddl's own time zone`() {
        server.answer = { one(huddl("coffee", starts = "2099-01-06T03:00:00Z", ends = "2099-01-06T06:30:00Z")) }

        val huddl = open(signedIn = false).state.value.huddl!!

        assertEquals("Mon, Jan 5 · 10:00 PM EST", huddl.startDayAndTime.plain())
        assertEquals("10:00 PM – Tue, Jan 6, 1:30 AM EST", huddl.timeRange.plain())
    }

    /** Some versions of Java put a narrow space before AM and PM. */
    private fun String.plain() = replace('\u202f', ' ')
}

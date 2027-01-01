package com.huddlz.app

import com.huddlz.app.agenda.AgendaViewModel
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AgendaTest {
    @get:Rule val server = FakeServer()

    @Test fun `huddlz are grouped by the day they fall on where they happen`() {
        server.answer = {
            list(
                huddl("late", starts = "2099-01-06T04:00:00Z", attendance = "waitlisted"),
                huddl("morning", starts = "2099-01-05T12:00:00Z", attendance = "confirmed"),
                huddl("berlin", starts = "2099-01-06T04:30:00Z", zone = "Europe/Berlin", attendance = "confirmed"),
            )
        }
        val agenda = AgendaViewModel(server.launch(signedIn = true))

        agenda.load()

        val days = agenda.state.await { it.days != null }.days!!
        assertEquals(listOf(LocalDate.of(2099, 1, 5), LocalDate.of(2099, 1, 6)), days.map { it.date })
        assertEquals(listOf(listOf("morning", "late"), listOf("berlin")), days.map { day -> day.huddlz.map { it.id } })
    }

    @Test fun `a visitor's agenda asks nothing of the server and fills in after signing in`() {
        server.answer = {
            if (it.url.encodedPath == "/api/auth/sign_in") json(SIGNED_IN) else list(huddl("coffee", attendance = "confirmed"))
        }
        val app = server.launch()
        val agenda = AgendaViewModel(app)
        agenda.load()
        assertTrue(server.requests.isEmpty())

        runBlocking { app.signIn("ada@example.com", "correct horse") }

        assertEquals(1, agenda.state.await { it.days != null }.days!!.size)
    }

    @Test fun `signing out takes the agenda away`() {
        server.answer = { if (it.method == "DELETE") json("", 500) else list(huddl("coffee", attendance = "confirmed")) }
        val app = server.launch(signedIn = true)
        val agenda = AgendaViewModel(app)
        agenda.load()
        agenda.state.await { it.days != null }

        runBlocking { app.signOut() }

        assertNull(agenda.state.await { !it.signedIn }.days)
        assertNull(server.saved.session)
    }

    @Test fun `a failed agenda can be loaded again`() {
        server.answer = { json("", 500) }
        val agenda = AgendaViewModel(server.launch(signedIn = true))
        agenda.load()
        agenda.state.await { it.error != null }

        server.answer = { list() }
        agenda.load()

        assertEquals(0, agenda.state.await { it.days != null }.days!!.size)
    }
}

const val SIGNED_IN = """{"token":"fresh","user":{"id":"u1","email":"ada@example.com","display_name":"Ada","avatar_url":null}}"""

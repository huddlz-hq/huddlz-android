package com.huddlz.app

import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.ReportReason
import com.huddlz.app.data.Subject
import com.huddlz.app.moderation.BlockedPeopleViewModel
import com.huddlz.app.ui.Form
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class AccountTest {
    @get:Rule val server = FakeServer()

    /** Submits a form and waits for what it tells the person. */
    private fun problem(work: suspend () -> Unit): String? =
        Form().also { it.submit({}, work) }.state.await { it.error != null }.error

    private suspend fun Huddlz.signUpAsAda() = signUp(" Ada ", " ada@example.com ", "correct horse")

    @Test fun `signing in lasts through closing the app`() {
        server.answer = { json(SIGNED_IN) }
        val app = server.launch()

        runBlocking { app.signIn(" ada@example.com ", "correct horse") }

        assertEquals("Ada", app.user.value?.displayName)
        assertEquals("""{"email":"ada@example.com","password":"correct horse"}""", server.requests.single().body?.utf8())
        assertEquals("Ada", server.launch().user.value?.displayName)
    }

    @Test fun `a wrong password says so`() {
        server.answer = { json("{}", 401) }
        val app = server.launch()

        assertEquals("The email or password is incorrect. Try again.", problem { app.signIn("ada@example.com", "wrong") })
        assertNull(app.user.value)
        assertFalse(app.sessionExpired.value)
    }

    @Test fun `a suspended account is told why`() {
        server.answer = { json("""{"error":"This account is suspended"}""", 403) }

        assertEquals("This account is suspended", problem { server.launch().signIn("ada@example.com", "correct horse") })
    }

    @Test fun `a new account is signed in`() {
        server.answer = { json(SIGNED_IN, 201) }
        val app = server.launch()

        runBlocking { app.signUpAsAda() }

        assertEquals("Ada", app.user.value?.displayName)
        assertEquals(
            """{"display_name":"Ada","email":"ada@example.com","password":"correct horse","password_confirmation":"correct horse","legal_acceptance":true}""",
            server.requests.single().body?.utf8(),
        )
    }

    @Test fun `a refused sign-up explains itself without repeating the password`() {
        fun refuse(field: String, reason: String) {
            val message = "Bread Crumbs:\\n  > Error returned from: User.register\\n\\nInvalid value provided for $field: $reason.\\n\\n\\\"hunter2\\\"\\n"
            server.answer = { json("""{"errors":[{"message":"$message","field":"$field"}]}""", 422) }
        }
        val app = server.launch()

        refuse("email", "has already been taken")
        assertEquals("That email already has an account. Sign in instead.", problem { app.signUpAsAda() })

        refuse("password", "length must be greater than or equal to 8")
        assertEquals("Use a password of at least 8 characters.", problem { app.signUpAsAda() })
    }

    @Test fun `a new display name shows at once and is remembered`() {
        server.answer = { json("""{"data":{"updateDisplayName":{"errors":[]}}}""") }
        val app = server.launch(signedIn = true)

        runBlocking { app.saveDisplayName(" Countess ") }

        assertEquals("Countess", app.user.value?.displayName)
        assertEquals("Countess", server.launch().user.value?.displayName)
    }

    @Test fun `deleting an account needs its password, then signs out`() {
        server.answer = { json("""{"errors":[{"message":"That password isn't right.","field":"password"}]}""", 422) }
        val app = server.launch(signedIn = true)
        assertEquals("That password isn't right.", problem { app.deleteAccount("wrong") })
        assertEquals("Ada", app.user.value?.displayName)

        server.answer = { json("", 204) }
        runBlocking { app.deleteAccount("correct horse") }

        assertEquals("""{"password":"correct horse"}""", server.requests.last().body?.utf8())
        assertNull(app.user.value)
        assertNull(server.launch().user.value)
    }

    @Test fun `a report names the page and says why`() {
        server.answer = { json("""{"success":true}""", 201) }

        runBlocking { server.launch(signedIn = true).report(Subject.GroupOwner("g1"), ReportReason.Spam, " Sells coins. ") }

        assertEquals(listOf("POST /api/json/account_reports/group"), server.paths())
        assertEquals("""{"data":{"group_id":"g1","reason":"spam","details":"Sells coins."}}""", server.requests.single().body?.utf8())
    }

    @Test fun `unblocking someone takes them off the list`() {
        var blocked = true
        server.answer = {
            if (it.method == "DELETE") json("{}").also { blocked = false }
            else json("""{"data":[${if (blocked) """{"type":"user_block","id":"b1","attributes":{"blocked_user_name":"Mallory"}}""" else ""}]}""")
        }
        val page = BlockedPeopleViewModel(server.launch(signedIn = true))
        val person = page.people.await { it.items.isNotEmpty() }.items.single()
        assertEquals("Mallory", person.name)

        page.unblock(person)

        page.people.await { it.items.isEmpty() && !it.refreshing }
        assertEquals("DELETE /api/json/blocks/b1", server.paths().first { it.startsWith("DELETE") })
    }
}

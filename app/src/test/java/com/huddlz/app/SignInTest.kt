package com.huddlz.app

import com.huddlz.app.account.SignInViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class SignInTest {
    @get:Rule val server = FakeServer()

    @Test fun `signing in lasts through closing the app`() {
        server.answer = { json(SIGNED_IN) }
        val app = server.launch()

        SignInViewModel(app).signIn(" ada@example.com ", "correct horse") {}

        assertEquals("Ada", app.user.await { it != null }?.displayName)
        assertEquals("""{"email":"ada@example.com","password":"correct horse"}""", server.requests.single().body?.utf8())
        assertEquals("Ada", server.launch().user.value?.displayName)
    }

    @Test fun `a wrong password says so`() {
        server.answer = { json("{}", 401) }
        val app = server.launch()
        val signIn = SignInViewModel(app)

        signIn.signIn("ada@example.com", "wrong") {}

        assertEquals("The email or password is incorrect. Try again.", signIn.state.await { it.error != null }.error)
        assertNull(app.user.value)
    }

    @Test fun `a suspended account is told why`() {
        server.answer = { json("""{"error":"This account is suspended"}""", 403) }
        val signIn = SignInViewModel(server.launch())

        signIn.signIn("ada@example.com", "correct horse") {}

        assertEquals("This account is suspended", signIn.state.await { it.error != null }.error)
    }
}

package com.huddlz.app.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Everything the screens ask for, as whoever is signed in. */
class Huddlz(private val api: HuddlzApi, private val store: SessionStore) {
    @Volatile private var session = store.load()
    private val _user = MutableStateFlow(session?.user)
    private val _sessionExpired = MutableStateFlow(false)
    private val _rsvps = MutableSharedFlow<Huddl>(extraBufferCapacity = 16)

    /** Null while browsing as a visitor. */
    val user: StateFlow<User?> = _user.asStateFlow()

    /** True from when the server ends a sign-in until the next one. */
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    /** Each huddl whose RSVP was just changed in the app. */
    val rsvps: SharedFlow<Huddl> = _rsvps.asSharedFlow()

    suspend fun signIn(email: String, password: String) {
        val signedIn = try {
            api.signIn(email.trim(), password)
        } catch (_: ApiException.Unauthorized) {
            throw ApiException.Refused("The email or password is incorrect. Try again.")
        } catch (_: ApiException.Unavailable) {
            throw ApiException.Refused("Couldn’t sign in. Check your connection and try again.")
        }
        become(signedIn)
        _sessionExpired.value = false
    }

    /** Signs out here even when the server can't be reached to end the session there. */
    suspend fun signOut() {
        val token = session?.token ?: return
        become(null)
        try {
            api.signOut(token)
        } catch (_: ApiException) {
        }
    }

    suspend fun search(search: Search): HuddlPage = browse { api.search(search, it) }

    suspend fun nextPage(next: String): HuddlPage = browse { api.nextPage(next, it) }

    suspend fun huddl(id: String): Huddl = browse { api.huddl(id, it) }

    suspend fun agenda(): List<Huddl> = asMember { api.agenda(it) }

    suspend fun changeRsvp(id: String, action: RsvpAction): Huddl =
        asMember { api.changeRsvp(id, action, it) }.also { _rsvps.emit(it) }

    /** Someone whose sign-in has ended can still browse, just as a visitor would. */
    private suspend fun <T> browse(request: suspend (String?) -> T): T {
        val token = session?.token ?: return request(null)
        return try {
            request(token)
        } catch (_: ApiException.Unauthorized) {
            expire(token)
            request(null)
        }
    }

    private suspend fun <T> asMember(request: suspend (String) -> T): T {
        val token = session?.token ?: throw ApiException.Unauthorized()
        return try {
            request(token)
        } catch (e: ApiException.Unauthorized) {
            expire(token)
            throw e
        }
    }

    private fun expire(token: String) {
        // A late answer about an old sign-in must not end a newer one.
        if (session?.token != token) return
        become(null)
        _sessionExpired.value = true
    }

    private fun become(next: SavedSession?) {
        store.save(next)
        session = next
        _user.value = next?.user
    }
}

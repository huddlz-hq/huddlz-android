package com.huddlz.app.data

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Something done in one part of the app that other parts show. */
sealed interface Change {
    data class Rsvp(val huddl: Huddl) : Change

    /** Someone joined or left a group, or blocked or unblocked a person, so different huddlz and groups are theirs to see. */
    data object Visibility : Change
}

/** Everything the screens ask for, as whoever is signed in. */
class Huddlz(private val api: HuddlzApi, private val store: SessionStore) {
    @Volatile private var session = store.load()
    private val _user = MutableStateFlow(session?.user)
    private val _sessionExpired = MutableStateFlow(false)
    private val _changes = MutableSharedFlow<Change>(extraBufferCapacity = 16)

    /** Null while browsing as a visitor. */
    val user: StateFlow<User?> = _user.asStateFlow()

    /** True from when the server ends a sign-in until the next one. */
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    val changes: SharedFlow<Change> = _changes.asSharedFlow()

    suspend fun signIn(email: String, password: String) = enter {
        try {
            api.signIn(email.trim(), password)
        } catch (_: ApiException.Unauthorized) {
            throw ApiException.Refused("The email or password is incorrect. Try again.")
        }
    }

    suspend fun signUp(name: String, email: String, password: String) = enter { api.signUp(name.trim(), email.trim(), password) }

    private suspend fun enter(request: suspend () -> SavedSession) {
        become(request())
        _sessionExpired.value = false
    }

    suspend fun resetPassword(email: String) = api.resetPassword(email.trim())

    suspend fun saveDisplayName(name: String) {
        val current = session ?: throw ApiException.Unauthorized()
        asMember { api.saveDisplayName(current.user.id, name.trim(), it) }
        if (session?.token == current.token) become(current.copy(user = current.user.copy(displayName = name.trim())))
    }

    suspend fun deleteAccount(password: String) {
        asMember { api.deleteAccount(password, it) }
        become(null)
    }

    /** Signs out here even when the server can't be reached to end the session there. */
    suspend fun signOut() {
        val token = session?.token ?: return
        become(null)
        // Leaving the page mustn't leave the session open on the server.
        withContext(NonCancellable) {
            try {
                api.signOut(token)
            } catch (_: ApiException) {
            }
        }
    }

    /** A new visit's search. Discover works without it, so nothing here is worth an error. */
    suspend fun startingSearch(): Search = try {
        if (user.value == null) Search() else asMember { api.startingSearch(it) }
    } catch (_: ApiException) {
        Search()
    }

    suspend fun search(search: Search): Page<Huddl> = browse { api.search(search, it) }

    suspend fun nextPage(next: String): Page<Huddl> = browse { api.nextPage(next, it) }

    suspend fun huddl(id: String): Huddl = browse { api.huddl(id, it) }

    suspend fun agenda(): List<Huddl> = asMember { api.agenda(it) }

    suspend fun changeRsvp(id: String, action: RsvpAction): Huddl =
        asMember { api.changeRsvp(id, action, it) }.also { _changes.emit(Change.Rsvp(it)) }

    suspend fun attendees(huddlId: String): List<Attendee> = asMember { api.attendees(huddlId, it) }

    suspend fun updates(huddlId: String): List<HuddlUpdate> = asMember { api.updates(huddlId, it) }

    suspend fun groups(text: String): Page<Group> = api.groups(text)

    suspend fun nextGroups(next: String): Page<Group> = api.nextGroups(next)

    suspend fun myGroups(): List<Group> = asMember { api.myGroups(it) }

    suspend fun group(id: String): Group = browse { api.group(id, it) }

    suspend fun groupHuddlz(id: String): Page<Huddl> = browse { api.groupHuddlz(id, it) }

    suspend fun nextGroupHuddlz(next: String): Page<Huddl> = browse { api.nextGroupHuddlz(next, it) }

    suspend fun isMember(groupId: String): Boolean = asMember { api.isMember(groupId, it) }

    suspend fun joinGroup(groupId: String) = changeVisibility { api.joinGroup(groupId, it) }

    suspend fun leaveGroup(groupId: String) = changeVisibility { api.leaveGroup(groupId, it) }

    suspend fun report(subject: Subject, reason: ReportReason, details: String) = asMember { api.report(subject, reason, details, it) }

    suspend fun block(subject: Subject) = changeVisibility { api.block(subject, it) }

    suspend fun blocked(): List<BlockedPerson> = asMember { api.blocked(it) }

    suspend fun unblock(id: String) = changeVisibility { api.unblock(id, it) }

    private suspend fun changeVisibility(request: suspend (String) -> Unit) {
        asMember(request)
        _changes.emit(Change.Visibility)
    }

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

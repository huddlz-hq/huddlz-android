package com.huddlz.app

import com.huddlz.app.data.Membership
import com.huddlz.app.groups.GroupViewModel
import com.huddlz.app.groups.GroupsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class GroupsTest {
    @get:Rule val server = FakeServer()

    private fun group(id: String, name: String = id, mine: Boolean = false) =
        """{"type":"group","id":"$id","attributes":{"name":"$name","slug":"$id","description":"We meet weekly.","location":"Saint Augustine, FL","image_url":null,"owned_by_me":$mine}}"""

    private fun groups(vararg groups: String, next: String? = null) =
        json("""{"data":[${groups.joinToString(",")}],"links":{"next":${next?.let { "\"$it\"" }}}}""")

    private fun members(vararg ids: String) =
        json("""{"data":[${ids.joinToString(",") { """{"type":"group_member","id":"$it","attributes":{}}""" }}]}""")

    @Test fun `groups load a page at a time and can be searched`() {
        server.answer = {
            val search = it.url.queryParameter("search")
            when {
                search != null -> groups(group(search))
                it.url.queryParameter("page[offset]") == null -> groups(group("one"), next = "https://huddlz.com/api/json/groups/search?page[offset]=20")
                else -> groups(group("two"))
            }
        }
        val page = GroupsViewModel(server.launch())
        page.results.await { !it.loading }

        page.loadMore()
        assertEquals(listOf("one", "two"), page.results.await { it.items.size > 1 }.items.map { it.id })

        page.type("chess")
        assertEquals("chess", page.results.await { state -> state.items.any { it.id == "chess" } }.items.single().id)
    }

    @Test fun `joining a group adds it to your groups, and leaving takes it off`() {
        var joined = false
        server.answer = {
            when (it.method to it.url.encodedPath) {
                "GET" to "/api/json/groups/chess" -> json("""{"data":${group("chess")}}""")
                "GET" to "/api/json/groups/mine" -> if (joined) groups(group("chess")) else groups()
                "GET" to "/api/json/group_members/mine" -> members("m-walks", "m-chess")
                "GET" to "/api/json/group_members/by_group" -> members("m-someone", "m-chess")
                "POST" to "/api/json/group_members/join" -> json("{}", 201).also { joined = true }
                "DELETE" to "/api/json/group_members/m-chess" -> json("{}").also { joined = false }
                else -> list()
            }
        }
        val app = server.launch(signedIn = true)
        val mine = GroupsViewModel(app).also { it.show(mine = true) }
        mine.results.await { !it.loading && it.items.isEmpty() }
        val chess = GroupViewModel("chess", app)
        chess.state.await { it.membership == Membership.None }

        chess.join()
        chess.state.await { it.membership == Membership.Member && !it.saving }
        assertEquals("""{"data":{"type":"group_member","attributes":{"group_id":"chess"}}}""", server.requests.first { it.method == "POST" }.body?.utf8())
        mine.results.await { it.items.size == 1 }

        chess.leave()
        chess.state.await { it.membership == Membership.None && !it.saving }
        mine.results.await { it.items.isEmpty() && !it.refreshing }
    }

    @Test fun `a group page shows what's coming up, and whose group it is`() {
        server.answer = {
            if (it.url.encodedPath.endsWith("/groups/chess")) json("""{"data":${group("chess", "Chess Club", mine = true)}}""")
            else list(huddl("blitz"))
        }
        val page = GroupViewModel("chess", server.launch(signedIn = true))

        assertEquals("Chess Club", page.state.await { it.membership == Membership.Owner }.group?.name)
        assertEquals("blitz", page.upcoming.await { !it.loading }.items.single().id)
    }

    @Test fun `a visitor can read a group but isn't asked about membership`() {
        server.answer = { if (it.url.encodedPath.endsWith("/groups/chess")) json("""{"data":${group("chess")}}""") else list() }
        val page = GroupViewModel("chess", server.launch())

        page.upcoming.await { !it.loading }
        assertNull(page.state.await { it.group != null }.membership)
        assertEquals(setOf("GET /api/json/groups/chess", "GET /api/json/huddlz/by_group"), server.paths().toSet())
    }

    @Test fun `a refused join says why`() {
        server.answer = {
            when {
                it.method == "POST" -> refusal(400, "You can’t join this group")
                it.url.encodedPath.endsWith("/groups/chess") -> json("""{"data":${group("chess")}}""")
                it.url.encodedPath.endsWith("/groups/mine") -> groups()
                else -> list()
            }
        }
        val page = GroupViewModel("chess", server.launch(signedIn = true))
        page.state.await { it.membership == Membership.None }

        page.join()

        assertEquals("You can’t join this group", page.state.await { it.membershipError != null && !it.saving }.membershipError)
    }
}

package com.huddlz.app

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.huddlz.app.account.AccountScreen
import com.huddlz.app.account.DeleteAccountScreen
import com.huddlz.app.account.DisplayNameScreen
import com.huddlz.app.account.ResetPasswordScreen
import com.huddlz.app.account.SignInScreen
import com.huddlz.app.account.SignUpScreen
import com.huddlz.app.agenda.AgendaScreen
import com.huddlz.app.agenda.AgendaViewModel
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.Subject
import com.huddlz.app.discover.DiscoverScreen
import com.huddlz.app.discover.DiscoverViewModel
import com.huddlz.app.groups.GroupScreen
import com.huddlz.app.groups.GroupViewModel
import com.huddlz.app.groups.GroupsScreen
import com.huddlz.app.groups.GroupsViewModel
import com.huddlz.app.huddl.HuddlScreen
import com.huddlz.app.huddl.HuddlViewModel
import com.huddlz.app.moderation.BlockedPeopleScreen
import com.huddlz.app.moderation.BlockedPeopleViewModel
import com.huddlz.app.moderation.ModerationMenu
import com.huddlz.app.ui.Symbol
import com.huddlz.app.ui.isShortScreen
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.Serializable

@Serializable object DiscoverRoute
@Serializable object AgendaRoute
@Serializable object AccountRoute
@Serializable object GroupsRoute
@Serializable object SignInRoute
@Serializable object SignUpRoute
@Serializable object ResetPasswordRoute
@Serializable object DisplayNameRoute
@Serializable object BlockedPeopleRoute
@Serializable object DeleteAccountRoute
@Serializable data class HuddlRoute(val id: String)
@Serializable data class GroupRoute(val id: String)

private enum class Tab(val route: Any, val label: String, @DrawableRes val icon: Int) {
    Discover(DiscoverRoute, "Discover", R.drawable.ic_explore),
    Groups(GroupsRoute, "Groups", R.drawable.ic_groups),
    Agenda(AgendaRoute, "Agenda", R.drawable.ic_calendar_month),
    Account(AccountRoute, "Account", R.drawable.ic_person),
}

@Composable
fun Navigation(huddlz: Huddlz) {
    val controller = rememberNavController()
    val entry by controller.currentBackStackEntryAsState()
    val back = { controller.onSettledPage { popBackStack() } }
    val done: () -> Unit = { controller.popBackStack() }
    val go = { route: Any -> controller.onSettledPage { navigate(route) } }
    val signIn = { go(SignInRoute) }
    val openHuddl = { id: String -> go(HuddlRoute(id)) }
    val openGroup = { id: String -> go(GroupRoute(id)) }
    val tabTaps = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val tab = Tab.entries.find { entry?.destination?.hasRoute(it.route::class) == true }

    val openTab: (Tab) -> Unit = { if (it == tab) tabTaps.tryEmit(Unit) else controller.open(it) }
    val tabsOnSide = isShortScreen()

    Scaffold(
        bottomBar = { if (tab != null && !tabsOnSide) BottomTabs(tab, openTab) },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Row(Modifier.padding(padding).consumeWindowInsets(padding)) {
            if (tab != null && tabsOnSide) SideTabs(tab, openTab)
            NavHost(
                controller,
                startDestination = DiscoverRoute,
                enterTransition = { fadeIn(tween(200)) },
                exitTransition = { fadeOut(tween(200)) },
            ) {
                composable<DiscoverRoute> { DiscoverScreen(viewModel { DiscoverViewModel(huddlz) }, tabTaps, openHuddl) }
                composable<GroupsRoute> { GroupsScreen(viewModel { GroupsViewModel(huddlz) }, tabTaps, openGroup, signIn) }
                composable<AgendaRoute> {
                    AgendaScreen(viewModel { AgendaViewModel(huddlz) }, tabTaps, openHuddl, signIn, explore = { controller.open(Tab.Discover) })
                }
                composable<AccountRoute> {
                    AccountScreen(
                        huddlz,
                        signIn,
                        signUp = { go(SignUpRoute) },
                        editName = { go(DisplayNameRoute) },
                        blockedPeople = { go(BlockedPeopleRoute) },
                        deleteAccount = { go(DeleteAccountRoute) },
                    )
                }
                composable<HuddlRoute> { route ->
                    val id = route.toRoute<HuddlRoute>().id
                    HuddlScreen(viewModel { HuddlViewModel(id, huddlz) }, back, signIn, openGroup) { huddl ->
                        if (!huddl.organizedByMe) ModerationMenu(Subject.Organizer(huddl.id), huddlz, signIn, blocked = done)
                    }
                }
                composable<GroupRoute> { route ->
                    val id = route.toRoute<GroupRoute>().id
                    GroupScreen(viewModel { GroupViewModel(id, huddlz) }, back, signIn, openHuddl) { group ->
                        if (!group.ownedByMe) ModerationMenu(Subject.GroupOwner(group.id), huddlz, signIn, blocked = done)
                    }
                }
                composable<SignInRoute> {
                    SignInScreen(
                        huddlz,
                        back,
                        done = done,
                        resetPassword = { go(ResetPasswordRoute) },
                        signUp = { controller.replace(SignInRoute, SignUpRoute) },
                    )
                }
                composable<SignUpRoute> { SignUpScreen(huddlz, back, done = done, signIn = { controller.replace(SignUpRoute, SignInRoute) }) }
                composable<ResetPasswordRoute> { ResetPasswordScreen(huddlz, back) }
                composable<DisplayNameRoute> { DisplayNameScreen(huddlz, back, done) }
                composable<BlockedPeopleRoute> { BlockedPeopleScreen(viewModel { BlockedPeopleViewModel(huddlz) }, back) }
                composable<DeleteAccountRoute> { DeleteAccountScreen(huddlz, back, done) }
            }
        }
    }
}

private fun NavHostController.open(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Ignores a second tap while the page the first one opened is still arriving. */
private fun NavHostController.onSettledPage(act: NavHostController.() -> Unit) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) act()
}

/** Signing in and signing up lead to each other, and back to the page that asked for either. */
private fun NavHostController.replace(current: Any, next: Any) = navigate(next) { popUpTo(current) { inclusive = true } }

@Composable
private fun BottomTabs(selected: Tab, open: (Tab) -> Unit) = NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
    Tab.entries.forEach { tab ->
        NavigationBarItem(
            selected = tab == selected,
            onClick = { open(tab) },
            icon = { TabIcon(tab, selected) },
            label = { Text(tab.label) },
            colors = NavigationBarItemDefaults.colors(
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
    }
}

@Composable
private fun SideTabs(selected: Tab, open: (Tab) -> Unit) = NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
    Tab.entries.forEach { tab ->
        NavigationRailItem(
            selected = tab == selected,
            onClick = { open(tab) },
            icon = { TabIcon(tab, selected) },
            label = { Text(tab.label) },
            colors = NavigationRailItemDefaults.colors(
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
    }
}

@Composable
private fun TabIcon(tab: Tab, selected: Tab) =
    Symbol(tab.icon, tint = if (tab == selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)

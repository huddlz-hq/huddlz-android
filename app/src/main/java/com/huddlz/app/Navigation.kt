package com.huddlz.app

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.huddlz.app.account.SignInScreen
import com.huddlz.app.account.SignInViewModel
import com.huddlz.app.agenda.AgendaScreen
import com.huddlz.app.agenda.AgendaViewModel
import com.huddlz.app.data.Huddlz
import com.huddlz.app.discover.DiscoverScreen
import com.huddlz.app.discover.DiscoverViewModel
import com.huddlz.app.huddl.HuddlScreen
import com.huddlz.app.huddl.HuddlViewModel
import com.huddlz.app.ui.Symbol
import kotlinx.serialization.Serializable

@Serializable object DiscoverRoute
@Serializable object AgendaRoute
@Serializable object AccountRoute
@Serializable object SignInRoute
@Serializable data class HuddlRoute(val id: String)

private enum class Tab(val route: Any, val label: String, @DrawableRes val icon: Int) {
    Discover(DiscoverRoute, "Discover", R.drawable.ic_explore),
    Agenda(AgendaRoute, "Agenda", R.drawable.ic_calendar_month),
    Account(AccountRoute, "Account", R.drawable.ic_person),
}

@Composable
fun Navigation(huddlz: Huddlz) {
    val controller = rememberNavController()
    val entry by controller.currentBackStackEntryAsState()
    val tab = Tab.entries.find { entry?.destination?.hasRoute(it.route::class) == true }

    Scaffold(
        bottomBar = { if (tab != null) Tabs(tab, controller::open) },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
            NavHost(controller, startDestination = DiscoverRoute) {
                composable<DiscoverRoute> {
                    DiscoverScreen(viewModel { DiscoverViewModel(huddlz) }, openHuddl = { controller.navigate(HuddlRoute(it)) })
                }
                composable<AgendaRoute> {
                    AgendaScreen(
                        viewModel { AgendaViewModel(huddlz) },
                        openHuddl = { controller.navigate(HuddlRoute(it)) },
                        signIn = { controller.navigate(SignInRoute) },
                        explore = { controller.open(Tab.Discover) },
                    )
                }
                composable<AccountRoute> {
                    val user by huddlz.user.collectAsStateWithLifecycle()
                    val expired by huddlz.sessionExpired.collectAsStateWithLifecycle()
                    AccountScreen(user, expired, signIn = { controller.navigate(SignInRoute) }, signOut = huddlz::signOut)
                }
                composable<HuddlRoute> { route ->
                    val id = route.toRoute<HuddlRoute>().id
                    HuddlScreen(
                        viewModel { HuddlViewModel(id, huddlz) },
                        back = { controller.popBackStack() },
                        signIn = { controller.navigate(SignInRoute) },
                    )
                }
                composable<SignInRoute> {
                    SignInScreen(viewModel { SignInViewModel(huddlz) }, done = { controller.popBackStack() })
                }
            }
        }
    }
}

private fun NavHostController.open(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun Tabs(selected: Tab, open: (Tab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { open(tab) },
                icon = { Symbol(tab.icon, tint = if (tab == selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) },
                label = { Text(tab.label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

package dk.au.emilieweiss.mylittlelibrary.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import dk.au.emilieweiss.mylittlelibrary.ui.theme.extendedColors

data class BottomNavItem(val screen: Screen, val label: String, val icon: ImageVector)

val bottomNavItems = listOf(
    BottomNavItem(Screen.Library, "Bibliotek", Icons.Default.Home),
    BottomNavItem(Screen.Scan, "Scan", Icons.Default.Add),
    BottomNavItem(Screen.Friends, "Venner", Icons.Default.Person),
    BottomNavItem(Screen.Requests, "Lån", Icons.Default.Notifications),
)

@Composable
fun BottomBar(navController: NavHostController, pendingRequestCount: Int = 0) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    NavigationBar {
        bottomNavItems.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item.screen.route,
                onClick = {
                    navController.navigate(item.screen.route) {
                        popUpTo(Screen.Library.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = {
                    if (item.screen == Screen.Requests && pendingRequestCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = MaterialTheme.extendedColors.pink,
                                    contentColor = MaterialTheme.extendedColors.onPink
                                ) { Text(pendingRequestCount.toString()) }
                            }
                        ) { Icon(item.icon, contentDescription = item.label) }
                    } else {
                        Icon(item.icon, contentDescription = item.label)
                    }
                },
                label = { Text(item.label) }
            )
        }
    }
}
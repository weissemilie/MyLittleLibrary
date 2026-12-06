package dk.au.emilieweiss.mylittlelibrary.ui.navigation

import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import com.google.firebase.auth.FirebaseAuth
import androidx.navigation.compose.currentBackStackEntryAsState
import dk.au.emilieweiss.mylittlelibrary.ui.theme.extendedColors

data class BottomNavItem(val screen: Screen, val label: String, val icon: ImageVector)

val bottomNavItems = listOf(
    BottomNavItem(Screen.Library, "Bibliotek", Icons.Default.Home),
    BottomNavItem(Screen.Scan, "Scan", Icons.Default.Add),
    BottomNavItem(Screen.Friends, "Venner", Icons.Default.Person),
    BottomNavItem(Screen.Requests, "Anmodninger", Icons.Default.Notifications),
    BottomNavItem(Screen.Loans, "Lån", Icons.Default.DateRange),
)

fun tabFor(entry: NavBackStackEntry?): Screen? = when (entry?.destination?.route) {
    Screen.Library.route, Screen.Profile.route -> Screen.Library
    Screen.BookDetail.route ->
        if (entry.arguments?.getString("ownerId") == FirebaseAuth.getInstance().currentUser?.uid) Screen.Library
        else Screen.Friends
    Screen.Scan.route -> Screen.Scan
    Screen.Friends.route, Screen.FriendSearch.route, Screen.FriendLibrary.route -> Screen.Friends
    Screen.Requests.route -> Screen.Requests
    Screen.Loans.route -> Screen.Loans
    else -> null
}

@Composable
fun BottomBar(navController: NavHostController, pendingRequestCount: Int = 0) {
    val backStackEntry by navController.currentBackStackEntryAsState()

    NavigationBar {
        bottomNavItems.forEach { item ->
            NavigationBarItem(
                selected = tabFor(backStackEntry) == item.screen,
                onClick = {

                    navController.navigate(item.screen.route) {
                        popUpTo(Screen.Library.route)
                        launchSingleTop = true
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
                label = {
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.wrapContentWidth(unbounded = true)
                    )
                }
            )
        }
    }
}

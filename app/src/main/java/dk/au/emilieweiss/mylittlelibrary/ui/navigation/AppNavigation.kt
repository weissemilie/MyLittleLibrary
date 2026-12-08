package dk.au.emilieweiss.mylittlelibrary.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dk.au.emilieweiss.mylittlelibrary.ui.auth.AuthViewModel
import dk.au.emilieweiss.mylittlelibrary.ui.components.AccountNavigation
import dk.au.emilieweiss.mylittlelibrary.ui.components.LocalAccountNavigation
import dk.au.emilieweiss.mylittlelibrary.ui.auth.LoginScreen
import dk.au.emilieweiss.mylittlelibrary.ui.auth.RegisterScreen
import dk.au.emilieweiss.mylittlelibrary.ui.friends.FriendLibraryScreen
import dk.au.emilieweiss.mylittlelibrary.ui.friends.FriendSearchScreen
import dk.au.emilieweiss.mylittlelibrary.ui.friends.FriendsScreen
import dk.au.emilieweiss.mylittlelibrary.ui.library.BookDetailScreen
import dk.au.emilieweiss.mylittlelibrary.ui.library.LibraryScreen
import dk.au.emilieweiss.mylittlelibrary.ui.loans.LoansScreen
import dk.au.emilieweiss.mylittlelibrary.ui.profile.ProfileScreen
import dk.au.emilieweiss.mylittlelibrary.ui.requests.RequestsScreen
import dk.au.emilieweiss.mylittlelibrary.ui.requests.RequestsViewModel
import dk.au.emilieweiss.mylittlelibrary.ui.scan.ScanScreen

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val authViewModel: AuthViewModel = viewModel()
    val authState by authViewModel.uiState.collectAsState()
    val startDestination = remember {
        if (authViewModel.uiState.value.isLoggedIn) Screen.Library.route else Screen.Login.route
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val showBottomBar = tabFor(backStackEntry) != null

    val libraryEntry = remember(backStackEntry) {
        runCatching { navController.getBackStackEntry(Screen.Library.route) }.getOrNull()
    }
    val requestsViewModel: RequestsViewModel? = libraryEntry?.let { viewModel(viewModelStoreOwner = it) }
    val pendingRequestCount = requestsViewModel?.uiState?.collectAsState()?.value?.pendingIncomingCount ?: 0

    val accountNavigation = remember(navController) {
        AccountNavigation(
            onProfileClick = {
                navController.navigate(Screen.Profile.route) { launchSingleTop = true }
            },
            onSignOutClick = {
                authViewModel.signOut()
                navController.navigate(Screen.Login.route) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        )
    }

    CompositionLocalProvider(LocalAccountNavigation provides accountNavigation) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = { if (showBottomBar) BottomBar(navController, pendingRequestCount) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Login.route) {
                LoginScreen(
                    uiState = authState,
                    onSignIn = authViewModel::signIn,
                    onClearError = authViewModel::clearError,
                    onLoggedIn = {
                        navController.navigate(Screen.Library.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                    onRegisterClick = { navController.navigate(Screen.Register.route) }
                )
            }
            composable(Screen.Register.route) {
                RegisterScreen(
                    uiState = authState,
                    onSignUp = authViewModel::signUp,
                    onClearError = authViewModel::clearError,
                    onLoggedIn = {
                        navController.navigate(Screen.Library.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                    onBackClick = { navController.popBackStack() }
                )
            }
            composable(Screen.Library.route) {
                LibraryScreen(
                    onBookClick = { id ->
                        val uid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
                        navController.navigate(Screen.BookDetail.createRoute(uid, id))
                    }
                )
            }
            composable(
                route = Screen.BookDetail.route,
                arguments = listOf(
                    navArgument("ownerId") { type = NavType.StringType },
                    navArgument("bookId") { type = NavType.StringType }
                )
            ) {
                BookDetailScreen(
                    onBackClick = { navController.popBackStack() }
                )
            }
            composable(Screen.Profile.route) {
                ProfileScreen(onBackClick = { navController.popBackStack() })
            }
            composable(Screen.Scan.route) { ScanScreen() }
            composable(Screen.Friends.route) {
                FriendsScreen(
                    onSearchClick = { navController.navigate(Screen.FriendSearch.route) },
                    onFriendClick = { id -> navController.navigate(Screen.FriendLibrary.createRoute(id)) }
                )
            }
            composable(
                route = Screen.FriendLibrary.route,
                arguments = listOf(navArgument("friendId") { type = NavType.StringType })
            ) { entry ->
                val friendId = entry.arguments?.getString("friendId").orEmpty()
                FriendLibraryScreen(
                    onBackClick = { navController.popBackStack() },
                    onBookClick = { bookId ->
                        navController.navigate(Screen.BookDetail.createRoute(friendId, bookId))
                    }
                )
            }
            composable(Screen.FriendSearch.route) {
                FriendSearchScreen(
                    onBackClick = { navController.popBackStack() },
                    onBookClick = { ownerId, bookId ->
                        navController.navigate(Screen.BookDetail.createRoute(ownerId, bookId))
                    }
                )
            }
            composable(Screen.Requests.route) {
                requestsViewModel?.let { RequestsScreen(viewModel = it) }
            }
            composable(Screen.Loans.route) {
                requestsViewModel?.let { LoansScreen(viewModel = it) }
            }
        }
    }
    }
}

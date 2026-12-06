package dk.au.emilieweiss.mylittlelibrary.ui.navigation

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object Library : Screen("library")
    data object Scan : Screen("scan")
    data object Friends : Screen("friends")
    data object FriendSearch : Screen("friend_search")
    data object Requests : Screen("requests")
    data object Loans : Screen("loans")
    data object Profile : Screen("profile")
    data object FriendLibrary : Screen("friend_library/{friendId}") {
        fun createRoute(friendId: String) = "friend_library/$friendId"
    }
    data object BookDetail : Screen("book_detail/{ownerId}/{bookId}") {
        fun createRoute(ownerId: String, bookId: String) = "book_detail/$ownerId/$bookId"
    }
}

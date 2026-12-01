import kotlinx.browser.window

// Hash routing: the part after '#' never goes to the server, so GitHub Pages always
// serves index.html, and we decide here what to show.
//
//   #/                  front page (seasons)
//   #/season-1          chapter list of a season
//   #/season-1/ch2      one chapter

sealed interface Route {
    data object Home : Route

    data class SeasonPage(
        val season: String,
    ) : Route

    data class ChapterPage(
        val season: String,
        val chapter: String,
    ) : Route

    data object NotFound : Route
}

fun parseRoute(hash: String): Route {
    val parts = hash.removePrefix("#").split("/").filter { it.isNotEmpty() }
    return when (parts.size) {
        0 -> Route.Home
        1 -> Route.SeasonPage(parts[0])
        2 -> Route.ChapterPage(parts[0], parts[1])
        else -> Route.NotFound
    }
}

fun currentRoute(): Route = parseRoute(window.location.hash)

fun hrefHome() = "#/"

fun hrefSeason(season: String) = "#/$season"

fun hrefChapter(season: String, chapter: String) = "#/$season/$chapter"
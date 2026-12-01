import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.HTMLElement

// App state. Everything is rendered into <main id="app"> by render().

private var seasons: List<Season>? = null
private var manifestError: String? = null
private val chapterCache = mutableMapOf<String, Chapter>() // key: "season-1/ch2"

private fun app(): HTMLElement = document.getElementById("app") as HTMLElement

private fun show(node: HTMLElement) {
    val root = app()
    root.innerHTML = ""
    root.appendChild(node)
}

private fun render() {
    val route = currentRoute()
    window.scrollTo(0.0, 0.0)

    val err = manifestError
    val all = seasons
    when {
        err != null -> {
            show(errorBox(err))
        }

        all == null -> {
            show(statusBox("Loading..."))
        }

        else -> {
            when (route) {
                Route.Home -> {
                    show(homePage(all))
                }

                is Route.SeasonPage -> {
                    val season = all.find { it.id == route.season }
                    show(if (season == null) notFoundPage() else seasonPage(season))
                }

                is Route.ChapterPage -> {
                    renderChapter(all, route)
                }

                Route.NotFound -> {
                    show(notFoundPage())
                }
            }
        }
    }
}

private fun renderChapter(all: List<Season>, route: Route.ChapterPage) {
    val season = all.find { it.id == route.season }
    val ref = season?.chapters?.find { it.id == route.chapter }
    if (season == null || ref == null) {
        show(notFoundPage())
        return
    }

    val key = "${season.id}/${ref.id}"
    val cached = chapterCache[key]
    if (cached != null) {
        show(chapterPage(season, ref, cached))
        return
    }

    show(statusBox("Loading..."))
    val url = "content/$key/index.json"
    fetchText(
        url,
        onOk = { text ->
            val parsed =
                try {
                    parseChapter(text)
                } catch (_: Throwable) {
                    null
                }
            if (currentRoute() == route) { // ignore answers for a page we already left
                if (parsed == null) {
                    show(errorBox("$url (invalid data)"))
                } else {
                    chapterCache[key] = parsed
                    render()
                }
            }
        },
        onFail = { message -> if (currentRoute() == route) show(errorBox(message)) },
    )
}

fun main() {
    window.addEventListener("hashchange") { render() }
    render()
    fetchText(
        "content/manifest.json",
        onOk = { text ->
            try {
                seasons = parseManifest(text)
            } catch (_: Throwable) {
                manifestError = "content/manifest.json (invalid data)"
            }
            render()
        },
        onFail = { message ->
            manifestError = message
            render()
        },
    )
}
import kotlinx.browser.document
import org.w3c.dom.HTMLElement

// One function per page. Each returns the HTML for the <main> area.

const val SITE = "ZZZ Story Order"

fun homePage(seasons: List<Season>): HTMLElement {
    document.title = SITE
    val box = el("section", "seasons")
    for (s in seasons) {
        val card = link(hrefSeason(s.id), "season-card")
        card.add(img(s.cover, "season-cover"), el("span", "season-name", s.title))
        box.appendChild(card)
    }
    return box
}

fun seasonPage(season: Season): HTMLElement {
    document.title = "${season.title} | $SITE"
    val list = el("ul", "chapters")
    for (c in season.chapters) {
        val row = link(hrefChapter(season.id, c.id), "chapter-link")
        if (c.label != null) {
            row.add(el("span", "chapter-label", c.label))
        }
        row.add(el("span", "chapter-title", c.title))
        if (c.patch != null) {
            row.add(el("span", "patch", "Patch ${c.patch}"))
        }
        list.add(el("li").add(row))
    }
    return el("section").add(
        link(hrefHome(), "back", "← All seasons"),
        el("h2", "page-title", season.title),
        list,
    )
}

fun chapterPage(season: Season, ref: ChapterRef, chapter: Chapter): HTMLElement {
    document.title = "${chapter.title} | ${season.title} | $SITE"
    val page = el("article")
    page.add(link(hrefSeason(season.id), "back", "← ${season.title}"))

    val meta = el("div", "meta")
    if (chapter.label != null) {
        meta.add(el("span", text = chapter.label))
    }
    if (chapter.patch != null) {
        meta.add(el("span", text = "Patch ${chapter.patch}"))
    }
    page.add(meta, el("h2", "page-title", chapter.title))

    val summary = el("div", "summary")
    chapter.summary.forEach { summary.add(markdown(it)) }
    page.add(summary)

    if (chapter.spoilers.isNotEmpty()) {
        val spoilers = el("section", "spoilers")
        spoilers.add(heading("h3", "Spoilers", "img/mascot_spoilers_Soldier_11.png"))
        for (e in chapter.spoilers) {
            val item = el("div", "spoilers-item")
            item.add(el("h4", text = e.title), markdown(e.text))
            if (e.picture != null) {
                item.add(img(e.picture))
            }
            spoilers.add(item)
        }
        page.add(spoilers)
    }

    if (chapter.events.isNotEmpty()) {
        val events = el("section", "events")
        events.add(el("h3", text = "Events"))
        for (e in chapter.events) {
            val item = el("div", "events-item")
            item.add(el("h4", text = e.title), markdown(e.text))
            if (e.picture != null) {
                item.add(img(e.picture))
            }
            events.add(item)
        }
        page.add(events)
    }

    val i = season.chapters.indexOfFirst { it.id == ref.id }
    val prev = season.chapters.getOrNull(i - 1)
    val next = season.chapters.getOrNull(i + 1)
    val pager = el("nav", "pager")
    pager.add(
        if (prev != null) link(hrefChapter(season.id, prev.id), text = "← ${prev.title}") else el("span"),
        if (next != null) link(hrefChapter(season.id, next.id), text = "${next.title} →") else el("span"),
    )
    page.add(pager)
    return page
}

fun statusBox(message: String): HTMLElement = el("p", "status", message)

fun errorBox(what: String): HTMLElement {
    document.title = "Error | $SITE"
    return el("div", "error").add(
        el("strong", text = "Could not load: "),
        el("span", text = what),
        el("p", "hint", "If you opened index.html directly from disk, serve the folder over http instead."),
    )
}

fun notFoundPage(): HTMLElement {
    document.title = "Not found | $SITE"
    return el("section").add(
        el("h2", "page-title", "Page not found"),
        link(hrefHome(), "back", "← Back to the seasons"),
    )
}
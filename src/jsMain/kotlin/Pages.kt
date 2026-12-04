import kotlinx.browser.document
import org.w3c.dom.HTMLElement

// One function per page. Each returns the HTML for the <main> area.

const val SITE = "ZZZ Story Order"

private fun entryView(spec: SectionSpec, e: Entry): HTMLElement {
    val item = el("div", "${spec.key}-item")
    item.add(el("h4", text = e.title))
    if (e.agent != null) {
        val agent = el("p", "agent")
        agent.add(
            img(Picture("img/agents-mini-icons/${e.agent}.png", ""), "agent-icon"),
            el("span", text = e.agent),
        )
        item.add(agent)
    }
    if (e.text != null) item.add(markdown(e.text))
    if (e.links.isNotEmpty()) {
        val row = el("p", "links")
        for (l in e.links) {
            val a = link(l.url, "ext-link")
            a.setAttribute("target", "_blank")
            a.setAttribute("rel", "noopener")
            if (l.icon != null) {
                a.add(img(Picture(l.icon, ""), "link-icon"))
            }
            a.add(el("span", text = l.label))
            row.add(a)
        }
        item.add(row)
    }
    if (e.picture != null) item.add(img(e.picture))
    return item
}

private fun sectionView(section: Section): HTMLElement {
    val spec = section.spec
    val box = el("section", spec.key)
    box.add(
        if (spec.mascot != null) {
            heading("h3", spec.heading, spec.mascot)
        } else {
            el("h3", text = spec.heading)
        },
    )
    section.entries.forEach { box.add(entryView(spec, it)) }
    return box
}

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

    chapter.sections.forEach { page.add(sectionView(it)) }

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
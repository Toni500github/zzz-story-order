package io.github.toni500github.zzzstoryorder

// Data the pages need. Parsed by hand from the JSON that buildSrc/GenerateContent writes.

data class Picture(
    val src: String,
    val alt: String,
)

/** One row of the chapter list (comes from manifest.json). */
data class ChapterRef(
    val id: String,
    val title: String,
    val label: String?,
    val patch: String?,
)

data class Link(
    val label: String,
    val url: String,
    val icon: String? = null,
)

data class Season(
    val id: String,
    val title: String,
    val cover: Picture,
    val chapters: List<ChapterRef>,
)

/** One item in any section. Everything except the title is optional. */
data class Entry(
    val title: String,
    val text: String?,
    val picture: Picture?,
    val agent: String?,
    val links: List<Link>,
)

class SectionSpec(
    val key: String,
    val heading: String,
    val mascot: String? = null,
)

class LinkSource(
    val key: String, // TOML key
    val label: String,
    val icon: String, // path under resources, same style as the other img/ paths
    val url: (String) -> String,
)

/** Order here is the order on the page. Adding a TOML table type = one line. */
val SECTIONS =
    listOf(
        SectionSpec("spoilers", "Spoilers", "img/stickers/spoilers.webp"),
        SectionSpec("events", "Events"),
        SectionSpec("agents-story", "Agents' Story", "img/stickers/agents_story.webp"),
    )

val LINK_SOURCES =
    listOf(
        LinkSource(
            key = "game8-id",
            label = "Game8",
            icon = "img/icons/game8_co.webp",
            url = { "https://game8.co/games/Zenless-Zone-Zero/archives/$it" },
        ),
        LinkSource(
            key = "fandom-wiki",
            label = "Fandom",
            icon = "img/icons/fandom_com.webp",
            url = { "https://zenless-zone-zero.fandom.com/wiki/$it" },
        ),
    )

data class Section(
    val spec: SectionSpec,
    val entries: List<Entry>,
)

data class Chapter(
    val title: String,
    val label: String?,
    val patch: String?,
    val summary: List<String>,
    val sections: List<Section>,
)

private fun items(d: dynamic): List<dynamic> =
    if (d == null) emptyList() else d.unsafeCast<Array<dynamic>>().toList()

private fun picture(d: dynamic) = Picture(d["src"] as String, d["alt"] as String)

fun parseManifest(text: String): List<Season> {
    val data: dynamic = JSON.parse(text)
    return items(data["seasons"]).map { s ->
        Season(
            id = s["id"] as String,
            title = s["title"] as String,
            cover = picture(s["cover"]),
            chapters =
                items(s["chapters"]).map { c ->
                    ChapterRef(
                        id = c["id"] as String,
                        title = c["title"] as String,
                        label = c["label"] as? String,
                        patch = c["patch"] as? String,
                    )
                },
        )
    }
}

fun parseEntry(e: dynamic): Entry {
    val links =
        LINK_SOURCES.mapNotNull { src ->
            (e[src.key] as? String)?.let { Link(src.label, src.url(it), src.icon) }
        }
    val img = e["image"]
    return Entry(
        title = e["title"] as String,
        text = e["text"] as? String,
        picture = if (img == null) null else picture(img),
        agent = e["agent"] as? String,
        links = links,
    )
}

fun parseChapter(text: String): Chapter {
    val d: dynamic = JSON.parse(text)
    return Chapter(
        title = d["title"] as String,
        label = d["label"] as? String,
        patch = d["patch"] as? String,
        summary = items(d["summary"]).map { it as String },
        sections =
            SECTIONS
                .map { spec -> Section(spec, items(d[spec.key]).map { parseEntry(it) }) }
                .filter { it.entries.isNotEmpty() },
    )
}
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

data class Season(
    val id: String,
    val title: String,
    val cover: Picture,
    val chapters: List<ChapterRef>,
)

data class Event(
    val title: String,
    val text: String,
    val picture: Picture?,
)

/** A full chapter (comes from content/<season>/<chapter>/index.json). */
data class Chapter(
    val title: String,
    val label: String?,
    val patch: String?,
    val summary: List<String>,
    val events: List<Event>,
    val spoilers: List<Event>,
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

fun parseChapter(text: String): Chapter {
    val d: dynamic = JSON.parse(text)
    return Chapter(
        title = d["title"] as String,
        label = d["label"] as? String,
        patch = d["patch"] as? String,
        summary = items(d["summary"]).map { it as String },
        events =
            items(d["events"]).map { e ->
                val img = e["image"]
                Event(
                    title = e["title"] as String,
                    text = e["text"] as String,
                    picture = if (img == null) null else picture(img),
                )
            },
        spoilers =
            items(d["spoilers"]).map { e ->
                val img = e["image"]
                Event(
                    title = e["title"] as String,
                    text = e["text"] as String,
                    picture = if (img == null) null else picture(img),
                )
            },
    )
}

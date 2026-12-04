package io.github.toni500github.zzzstoryorder

/**
 * Everything the pages need, parsed from GeneratedContent (written by the generateContentIndex
 * task in build.gradle.kts). The data is compiled into the app, so pages render synchronously
 * and the static export can capture the real text.
 */
object Content {
    val seasons: List<Season> by lazy { parseManifest(GeneratedContent.manifest) }

    private val chapters = mutableMapOf<String, Chapter>()

    fun season(id: String): Season? = seasons.find { it.id == id }

    fun chapter(seasonId: String, chapterId: String): Chapter? {
        val key = "$seasonId/$chapterId"
        chapters[key]?.let { return it }
        val json = GeneratedContent.chapters[key] ?: return null
        return runCatching { parseChapter(json) }.getOrNull()?.also { chapters[key] = it }
    }
}

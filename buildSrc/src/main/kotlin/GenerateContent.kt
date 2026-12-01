import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.tomlj.Toml
import org.tomlj.TomlArray
import org.tomlj.TomlTable
import java.io.File

/**
 * Content compiler. Reads content/ (TOML + images), validates everything, and writes
 * what the browser needs into <outputDir>/content/:
 *
 *   manifest.json                   seasons + chapter list (front page, season pages)
 *   <season>/<chapter>/index.json   one chapter (fetched when you open it)
 *   every non-TOML file             images etc., copied as-is
 *
 * If anything is wrong the build fails and lists every problem with file and key.
 */
abstract class GenerateContent : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val contentDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val root = contentDir.get().asFile
        val ctx = Ctx(root)

        val seasonDirs =
            root
                .listFiles()
                ?.filter { it.isDirectory }
                ?.sortedBy { it.name }
                .orEmpty()
        if (seasonDirs.isEmpty()) {
            ctx.problems += "content/: no season folders found"
        }
        val seasons =
            seasonDirs.mapNotNull { dir ->
                ctx.checkName(dir)
                ctx.readSeason(dir)
            }
        seasons.groupBy { it.number }.filter { it.value.size > 1 }.keys.forEach {
            ctx.problems += "content/: more than one season uses number = $it"
        }

        if (ctx.problems.isNotEmpty()) {
            throw GradleException(
                "Content has ${ctx.problems.size} problem(s):\n" +
                    ctx.problems.joinToString("\n") { " - $it" },
            )
        }

        val out = outputDir.get().asFile.resolve("content")
        out.deleteRecursively()
        out.mkdirs()

        // images and other non-TOML files inside season folders, copied as-is
        root
            .walkTopDown()
            .filter { it.isFile && it.extension != "toml" && it.parentFile != root }
            .forEach {
                val dest = out.resolve(it.relativeTo(root).path)
                dest.parentFile.mkdirs()
                it.copyTo(dest, overwrite = true)
            }

        for (s in seasons) {
            for ((id, chapter) in s.chapters) {
                val f = out.resolve("${s.row["id"]}/$id/index.json")
                f.parentFile.mkdirs()
                f.writeText(toJson(chapter))
            }
        }
        val manifest = mapOf("seasons" to seasons.sortedBy { it.number }.map { it.row })
        out.resolve("manifest.json").writeText(toJson(manifest))
    }
}

private const val MAX_IMAGE_BYTES = 1_000_000
private val NAME = Regex("[a-z0-9][a-z0-9-]*")
private val PATCH = Regex("\\d+\\.\\d+")
private val MANIFEST_CHAPTER_KEYS = setOf("id", "title", "label", "patch")

private class Ctx(
    val root: File,
) {
    val problems = mutableListOf<String>()

    fun problem(file: File, msg: String) {
        problems.plusAssign("${file.relativeTo(root).invariantSeparatorsPath}: $msg")
    }
}

private class SeasonData(
    val number: Long,
    val row: Map<String, Any?>,
    val chapters: Map<String, Map<String, Any?>>,
)

// ---------- reading ----------

private fun Ctx.checkName(dir: File) {
    if (!NAME.matches(dir.name)) {
        problem(dir, "folder names may only use a-z, 0-9 and '-' (they appear in the URL)")
    }
}

private fun Ctx.parse(file: File): TomlTable? {
    if (!file.isFile) {
        problem(file, "file is missing")
        return null
    }
    val result = Toml.parse(file.readText())
    if (result.hasErrors()) {
        result.errors().forEach { problem(file, "${it.message} (${it.position()})") }
        return null
    }
    return result
}

private fun Ctx.onlyKeys(t: TomlTable, allowed: Set<String>, file: File, prefix: String = "") {
    t.keySet().filter { it !in allowed }.forEach {
        problem(file, "unknown key '$prefix$it' (allowed: ${allowed.sorted().joinToString()})")
    }
}

private fun Ctx.str(
    t: TomlTable,
    key: String,
    file: File,
    required: Boolean = true,
    prefix: String = "",
): String? {
    val v =
        try {
            t.getString(key)
        } catch (_: RuntimeException) {
            problem(file, "'$prefix$key' must be a string")
            return null
        }

    if (v == null) {
        if (required) {
            problem(file, "missing required key '$prefix$key'")
        }
        return null
    }
    if (v.isBlank()) {
        problem(file, "'$prefix$key' must not be empty")
        return null
    }

    return v
}

/** An image is written as { src = "img/x.webp", alt = "what it shows" }. src is relative to baseDir. */
private fun Ctx.image(
    t: TomlTable,
    key: String,
    file: File,
    baseDir: File,
    urlBase: String,
    required: Boolean,
    label: String = key,
): Map<String, Any?>? {
    val img =
        try {
            t.getTable(key)
        } catch (_: RuntimeException) {
            problem(file, "'$label' must look like { src = \"...\", alt = \"...\" }")
            return null
        }

    if (img == null) {
        if (required) problem(file, "missing required key '$label'")
        return null
    }
    onlyKeys(img, setOf("src", "alt"), file, "$label.")
    val src = str(img, "src", file, prefix = "$label.")
    val alt = str(img, "alt", file, prefix = "$label.")
    if (src == null || alt == null) {
        return null
    }

    val base = baseDir.normalize()
    val target = base.resolve(src).normalize()
    if (!target.startsWith(base)) {
        problem(file, "'$label.src' must stay inside its folder")
        return null
    }
    if (!target.isFile) {
        problem(file, "'$label.src': file '$src' not found")
        return null
    }
    if (target.length() > MAX_IMAGE_BYTES) {
        problem(file, "'$label.src': '$src' is ${target.length() / 1000} KB, the limit is ${MAX_IMAGE_BYTES / 1000} KB")
    }

    val clean = target.relativeTo(base).invariantSeparatorsPath
    return mapOf("src" to "$urlBase/$clean", "alt" to alt)
}

private fun paragraphs(s: String): List<String> =
    s
        .trim()
        .split(Regex("\\n\\s*\\n"))
        .map { p -> p.lines().joinToString(" ") { it.trim() }.trim() }
        .filter { it.isNotEmpty() }

private fun Ctx.readChapter(seasonId: String, dir: File): Map<String, Any?>? {
    val file = dir.resolve("index.toml")
    val t = parse(file) ?: return null
    val before = problems.size

    onlyKeys(t, setOf("title", "label", "patch", "summary", "events", "spoilers"), file)
    val title = str(t, "title", file)
    val label = str(t, "label", file, required = false)
    val patch = str(t, "patch", file, required = false)
    if (patch != null && !PATCH.matches(patch)) {
        problem(file, "'patch' must be a quoted string like \"1.0\", got \"$patch\"")
    }
    val summary = str(t, "summary", file)

    val urlBase = "content/$seasonId/${dir.name}"
    val events = mutableListOf<Map<String, Any?>>()
    val spoilers = mutableListOf<Map<String, Any?>>()
    val arrEvents: TomlArray? =
        try {
            t.getArray("events")
        } catch (_: RuntimeException) {
            problem(file, "'events' must be written as [[events]] tables")
            null
        }
    val arrSpoilers: TomlArray? =
        try {
            t.getArray("spoilers")
        } catch (_: RuntimeException) {
            problem(file, "'events' must be written as [[spoilers]] tables")
            null
        }

    if (arrEvents != null) {
        for (i in 0 until arrEvents.size()) {
            val where = "events[${i + 1}]"
            val ev =
                try {
                    arrEvents.getTable(i)
                } catch (_: RuntimeException) {
                    problem(file, "$where must be an [[events]] table")
                    continue
                }
            onlyKeys(ev, setOf("title", "text", "image"), file, "$where.")
            val evTitle = str(ev, "title", file, prefix = "$where.")
            val evText = str(ev, "text", file, prefix = "$where.")
            val evImage = image(ev, "image", file, dir, urlBase, required = false, label = "$where.image")
            if (evTitle != null && evText != null) {
                events +=
                    buildMap {
                        put("title", evTitle)
                        put("text", evText)
                        if (evImage != null) put("image", evImage)
                    }
            }
        }
    }

    if (arrSpoilers != null) {
        for (i in 0 until arrSpoilers.size()) {
            val where = "spoilers[${i + 1}]"
            val ev =
                try {
                    arrSpoilers.getTable(i)
                } catch (_: RuntimeException) {
                    problem(file, "$where must be an [[spoilers]] table")
                    continue
                }
            onlyKeys(ev, setOf("title", "text", "image"), file, "$where.")
            val evTitle = str(ev, "title", file, prefix = "$where.")
            val evText = str(ev, "text", file, prefix = "$where.")
            val evImage = image(ev, "image", file, dir, urlBase, required = false, label = "$where.image")
            if (evTitle != null && evText != null) {
                spoilers +=
                    buildMap {
                        put("title", evTitle)
                        put("text", evText)
                        if (evImage != null) put("image", evImage)
                    }
            }
        }
    }

    if (problems.size > before || title == null || summary == null) {
        return null
    }

    return buildMap {
        put("id", dir.name)
        put("title", title)
        if (label != null) put("label", label)
        if (patch != null) put("patch", patch)
        put("summary", paragraphs(summary))
        put("events", events)
        put("spoilers", spoilers)
    }
}

private fun Ctx.readSeason(dir: File): SeasonData? {
    val file = dir.resolve("index.toml")
    val t = parse(file) ?: return null
    val before = problems.size

    onlyKeys(t, setOf("number", "title", "cover", "order"), file)
    var number: Long? = null
    val title = str(t, "title", file)
    val cover = image(t, "cover", file, dir, "content/${dir.name}", required = true)

    try {
        number = t.getLong("number")
        if (number == null) {
            problem(file, "missing required key 'number'")
        }
    } catch (_: RuntimeException) {
        problem(file, "'number' must be an integer")
    }

    val orderArr: TomlArray? =
        try {
            t.getArray("order")
        } catch (_: RuntimeException) {
            null
        }

    val order = mutableListOf<String>()
    if (orderArr == null) {
        problem(file, "'order' is required: a list of chapter folder names, e.g. order = [\"chapter-1\", \"chapter-2\"]")
    } else {
        for (i in 0 until orderArr.size()) {
            try {
                order += orderArr.getString(i)
            } catch (_: RuntimeException) {
                problem(file, "'order' must contain only strings")
            }
        }
    }

    val chapterDirs =
        dir
            .listFiles()
            ?.filter { it.isDirectory }
            ?.map { it.name }
            .orEmpty()
            .toSet()
    order.groupBy { it }.filter { it.value.size > 1 }.keys.forEach {
        problem(file, "'$it' is listed twice in 'order'")
    }
    order.filter { it !in chapterDirs }.forEach {
        problem(file, "'order' lists '$it' but there is no folder ${dir.name}/$it/")
    }
    (chapterDirs - order.toSet()).sorted().forEach {
        problem(file, "folder '$it' is not listed in 'order'")
    }

    val chapters = linkedMapOf<String, Map<String, Any?>>()
    for (id in order) {
        val chapterDir = dir.resolve(id)
        if (!chapterDir.isDirectory) {
            continue
        }
        checkName(chapterDir)
        val chapter = readChapter(dir.name, chapterDir)
        if (chapter != null) {
            chapters[id] = chapter
        }
    }

    if (problems.size > before || number == null || title == null || cover == null) {
        return null
    }
    val row =
        mapOf(
            "id" to dir.name,
            "number" to number,
            "title" to title,
            "cover" to cover,
            "chapters" to chapters.values.map { c -> c.filterKeys { it in MANIFEST_CHAPTER_KEYS } },
        )
    return SeasonData(number, row, chapters)
}

// ---------- tiny JSON writer (no extra dependency) ----------

private fun toJson(v: Any?): String = when (v) {
    null -> "null"
    is String -> quote(v)
    is Number, is Boolean -> v.toString()
    is Map<*, *> -> v.entries.joinToString(",", "{", "}") { quote(it.key.toString()) + ":" + toJson(it.value) }
    is List<*> -> v.joinToString(",", "[", "]") { toJson(it) }
    else -> quote(v.toString())
}

private fun quote(s: String): String = buildString {
    append('"')
    for (c in s) {
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
    }
    append('"')
}
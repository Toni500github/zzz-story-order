import java.io.File

/** Keeps the published site small */
internal const val MAX_IMAGE_BYTES = 1_000_000

/**
 * Where a table's files live on disk, and the URL prefix they are served under.
 *
 * @param dir the folder that relative file paths in the TOML (such as an image `src`) resolve against
 * @param urlBase the URL prefix the generated JSON uses for those files (e.g. `content/season-1/chapter-0`)
 */
internal class AssetBase(
    val dir: File,
    val urlBase: String,
)

/**
 * One key of a table. Declaring fields once keeps the allowed keys and their parsing in sync.
 *
 * @param key The TOML key this field reads
 */
internal sealed class Field(
    val key: String,
) {
    /**
     * Read this field from a row.
     *
     * @param row The table to read from
     * @param assets Where relative file paths resolve to
     * @return The value for the output JSON, or null if absent or invalid. Problems are already recorded on the row's
     * context
     */
    abstract fun read(row: TomlReader, assets: AssetBase): Any?
}

/**
 * A scalar field of any [Kind]. Delegates to [TomlReader.get], so a new type needs only a new [Kind].
 *
 * @param T The Kotlin type of the value
 * @param key The TOML key
 * @param kind The expected type
 * @param required Whether a missing key is a problem
 * @param check An extra validator, see [TomlReader.get]
 */
internal class KindField<T : Any>(
    key: String,
    private val kind: Kind<T>,
    private val required: Boolean = true,
    private val check: ((T) -> String?)? = null,
) : Field(key) {
    override fun read(row: TomlReader, assets: AssetBase): Any? = row.get(key, kind, required, check)
}

/**
 * An image written as `{ src = "img/x.webp", alt = "what it shows" }`, with `src` rewritten to its served URL.
 *
 * @param key The TOML key
 * @param required Whether a missing image is a problem
 */
internal class ImageField(
    key: String,
    private val required: Boolean = false,
) : Field(key) {
    override fun read(row: TomlReader, assets: AssetBase): Any? =
        row.image(key, assets.dir, assets.urlBase, required)
}

/**
 * A `[[name]]` array of tables. Allowed keys come from [fields], so a field both accepts and validates its key.
 *
 * @param name The array's key in the chapter file, also its key in the output JSON
 * @param fields The keys a row may contain, in output order
 */
internal class EventTable(
    val name: String,
    private val fields: List<Field>,
) {
    private val keys = fields.map { it.key }.toSet()

    /**
     * Read every row of this table from a parent table. Unknown keys are reported, and absent fields are left out of a
     * row rather than stored as null.
     *
     * @param parent The table holding the `[[name]]` array
     * @param assets Where relative file paths in the rows resolve to
     * @return The valid rows, ready to be written as JSON
     */
    fun read(parent: TomlReader, assets: AssetBase): List<Map<String, Any?>> =
        parent.tables(name).mapNotNull { row ->
            val before = row.ctx.problems.size
            row.onlyKeys(keys)

            val out = linkedMapOf<String, Any?>()
            for (f in fields) {
                f.read(row, assets)?.let { out[f.key] = it }
            }
            // a row with any problem is dropped; the build fails anyway, this just keeps output consistent
            if (row.ctx.problems.size > before) null else out
        }
}

/**
 * Read an image written as `{ src = "img/x.webp", alt = "..." }`. An oversized file is reported but the image is
 * still returned, since the build fails anyway.
 *
 * @param key The key of the image table in this table
 * @param baseDir The folder `src` is relative to
 * @param urlBase The URL prefix to put in front of `src` in the result
 * @param required Whether a missing image is a problem
 * @return A map with `src` (as a URL) and `alt`, or null if the image is absent or invalid
 */
internal fun TomlReader.image(key: String, baseDir: File, urlBase: String, required: Boolean): Map<String, Any?>? {
    val img = sub(key, required, "a table like { src = \"...\", alt = \"...\" }") ?: return null
    img.onlyKeys(setOf("src", "alt"))
    val src = img.str("src")
    val alt = img.str("alt")
    if (src == null || alt == null) {
        return null
    }

    val base = baseDir.normalize()
    val target = base.resolve(src).normalize()
    if (!target.startsWith(base)) {
        problem("'${path(key)}.src' must stay inside its folder")
        return null
    }
    if (!target.isFile) {
        problem("'${path(key)}.src': file '$src' not found")
        return null
    }
    if (target.length() > MAX_IMAGE_BYTES) {
        problem("'${path(key)}.src': '$src' is ${target.length() / 1000} KB, the limit is ${MAX_IMAGE_BYTES / 1000} KB")
    }
    return mapOf("src" to "$urlBase/${target.relativeTo(base).invariantSeparatorsPath}", "alt" to alt)
}
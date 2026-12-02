import java.io.File

internal const val MAX_IMAGE_BYTES = 1_000_000

/** Where a table's files live: the folder on disk, and the URL prefix they're served under. */
internal class AssetBase(
    val dir: File,
    val urlBase: String,
)

internal sealed class Field(
    val key: String,
) {
    abstract fun read(row: TomlReader, assets: AssetBase): Any?
}

internal class KindField<T : Any>(
    key: String,
    private val kind: Kind<T>,
    private val required: Boolean = true,
    private val check: ((T) -> String?)? = null,
) : Field(key) {
    override fun read(row: TomlReader, assets: AssetBase): Any? = row.get(key, kind, required, check)
}

internal class ImageField(
    key: String,
    private val required: Boolean = false,
) : Field(key) {
    override fun read(row: TomlReader, assets: AssetBase): Any? =
        row.image(key, assets.dir, assets.urlBase, required)
}

// An [[name]] array of tables whose allowed keys and types are given by `fields`.
internal class EventTable(
    val name: String,
    private val fields: List<Field>,
) {
    private val keys = fields.map { it.key }.toSet()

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

// { src = "img/x.webp", alt = "..." }, src relative to baseDir.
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
import org.tomlj.TomlTable
import java.io.File
import java.time.LocalDate

/**
 * State for one content build. Checks record problems here and return null instead of throwing, so one build reports.
 *
 * everything. The caller must fail the build if [problems] is not empty
 * @param root The content directory, used to print file paths relative to it
 */
internal class Ctx(
    val root: File,
) {
    /** Every problem recorded so far, already prefixed with the file it belongs to. */
    val problems = mutableListOf<String>()

    /**
     * Records a problem.
     *
     * @param file the file the problem is in, printed relative to [root]
     * @param msg what is wrong
     */
    fun problem(file: File, msg: String) {
        problems += "${file.relativeTo(root).invariantSeparatorsPath}: $msg"
    }
}

/**
 * A TOML value type. Adding one to [Kinds] is all a new type needs.
 *
 * @param T The Kotlin type the value is converted to
 * @param label The type as it appears in errors, completing "must be ..."
 * @param convert Turn tomlj's raw value into [T], or null if it has the wrong type
 */
internal class Kind<T : Any>(
    val label: String,
    val convert: (Any) -> T?,
)

/** The value types the content format understands. */
internal object Kinds {
    /** Accepts blank strings, unlike [TomlReader.str] */
    val STRING = Kind("a string") { it as? String }

    val INT = Kind("an integer") { it as? Long }

    val BOOL = Kind("true or false") { it as? Boolean }

    val DATE = Kind("a date like 2026-12-02") { it as? LocalDate }

    /** Widens integers so `x = 3` and `x = 3.0` both work */
    val DOUBLE =
        Kind("a number") {
            when (it) {
                is Double -> it
                is Long -> it.toDouble()
                else -> null
            }
        }
}

/**
 * Check for [TomlReader.get] that a string matches a pattern.
 *
 * @param re The pattern the whole string must match
 * @param what The expected format, completing "must be ..."
 * @return A check function: null if the value matches, else the rest of the error message
 */
internal fun matches(re: Regex, what: String): (String) -> String? = {
    if (re.matches(it)) null else "must be $what, got \"$it\""
}

/**
 * Validator for values that must lie in an inclusive range.
 *
 * @param min the smallest accepted value
 * @param max the largest accepted value
 * @return a check function for [TomlReader.get]: null if the value is in range, else the rest of the error message
 */
internal fun <T : Comparable<T>> within(min: T, max: T): (T) -> String? = {
    if (it in min..max) null else "must be between $min and $max, got $it"
}

/**
 * A TOML table with error reporting.
 *
 * Getters never fall back to defaults so that a missing or invalid value is recorded on
 * [ctx] and returns null, so the caller can keep going. Nested readers extend [prefix] (`events[0].image.`) so errors
 * point at the exact key.
 *
 * @param ctx Where problems are recorded
 * @param file The file this table came from1
 * @param table The parsed table to read from
 * @param prefix The dotted path to this table from the top of the file, empty at top level
 */
internal class TomlReader(
    val ctx: Ctx,
    val file: File,
    val table: TomlTable,
    private val prefix: String = "",
) {
    /** Records a problem against this reader's file. */
    fun problem(msg: String) = ctx.problem(file, msg)

    /** The full dotted path of [key] from the top of the file, for error messages. */
    fun path(key: String) = "$prefix$key"

    /**
     * Wraps another table as a reader nested under this one.
     *
     * @param table the nested table
     * @param key the name (or `name[i]` for array rows) the nested table has in this one
     */
    fun child(table: TomlTable, key: String) = TomlReader(ctx, file, table, "$prefix$key.")

    /**
     * Record a problem for every key not in [allowed], to catch typos like `sumary = "..."`
     *
     * @param allowed The keys this table may contain
     */
    fun onlyKeys(allowed: Set<String>) {
        table.keySet().filter { it !in allowed }.forEach {
            problem("unknown key '${path(it)}' (allowed: ${allowed.sorted().joinToString()})")
        }
    }

    // ---------- scalars: one generic core, everything else is a one-liner ----------

    /**
     * Core of the typed getters. Records a problem and returns null if the key is missing (and [required]), has the
     * wrong type, or fails [check].
     *
     * @param key The key in this table
     * @param kind The expected type
     * @param required Whether a missing key is a problem
     * @param check An extra validator: null if the value is fine, else the rest of the error message
     * @return The converted value, or null if absent or invalid
     */
    fun <T : Any> get(
        key: String,
        kind: Kind<T>,
        required: Boolean = true,
        check: ((T) -> String?)? = null,
    ): T? {
        val raw = table.get(key)
        if (raw == null) {
            if (required) problem("missing required key '${path(key)}'")
            return null
        }
        val v = kind.convert(raw)
        if (v == null) {
            problem("'${path(key)}' must be ${kind.label}")
            return null
        }
        val err = check?.invoke(v)
        if (err != null) {
            problem("'${path(key)}' $err")
            return null
        }
        return v
    }

    /**
     * Like [get], but rejects blank strings
     *
     * @param check an extra validator, only run on non-blank strings
     */
    fun str(key: String, required: Boolean = true, check: ((String) -> String?)? = null): String? =
        get(key, Kinds.STRING, required) { if (it.isBlank()) "must not be empty" else check?.invoke(it) }

    /** Reads an integer. See [get] for the parameters. */
    fun long(key: String, required: Boolean = true, check: ((Long) -> String?)? = null) =
        get(key, Kinds.INT, required, check)

    /** Reads a number. Integers are accepted and widened. See [get] for the parameters. */
    fun double(key: String, required: Boolean = true, check: ((Double) -> String?)? = null) =
        get(key, Kinds.DOUBLE, required, check)

    /** [required] defaults to false, unlike the other getters, since an absent flag means off */
    fun bool(key: String, required: Boolean = false) = get(key, Kinds.BOOL, required)

    /** Reads a local date. See [get] for the parameters. */
    fun date(key: String, required: Boolean = true) = get(key, Kinds.DATE, required)

    // ---------- arrays and tables ----------

    /**
     * Read an array whose elements must all be of the given kind. Bad elements are reported as `key[i]` and skipped.
     *
     * @param key The key in this table
     * @param kind The type every element must have
     * @param required Whether a missing array is a problem
     * @return The valid elements, or null if the array is absent or not an array
     */
    fun <T : Any> array(key: String, kind: Kind<T>, required: Boolean = false): List<T>? {
        val arr =
            try {
                table.getArray(key)
            } catch (_: RuntimeException) {
                problem("'${path(key)}' must be an array")
                return null
            }
        if (arr == null) {
            if (required) problem("missing required key '${path(key)}'")
            return null
        }
        val out = mutableListOf<T>()
        for (i in 0 until arr.size()) {
            val v = kind.convert(arr.get(i))
            if (v == null) problem("'${path(key)}[$i]' must be ${kind.label}") else out += v
        }
        return out
    }

    /**
     * Reads a single `[table]` or inline table (`{ a = 1 }`) as its own reader.
     *
     * @param key The key in this table
     * @param required Whether a missing table is a problem
     * @param hint What the key must be if it has the wrong type, completing "must be ..."
     * @return A reader for the nested table, or null if absent or not a table
     */
    fun sub(key: String, required: Boolean = false, hint: String = "a table"): TomlReader? {
        val tbl =
            try {
                table.getTable(key)
            } catch (_: RuntimeException) {
                problem("'${path(key)}' must be $hint")
                return null
            }
        if (tbl == null) {
            if (required) problem("missing required key '${path(key)}'")
            return null
        }
        return child(tbl, key)
    }

    /**
     * Read the rows of an array of tables (`[[key]]`), each as a reader prefixed `key[i].`. Rows that are not tables
     * are reported and skipped.
     *
     * @param key The key in this table
     * @return One reader per valid row, empty if the key is absent or not an array of tables
     */
    fun tables(key: String): List<TomlReader> {
        val arr =
            try {
                table.getArray(key)
            } catch (_: RuntimeException) {
                problem("'${path(key)}' must be written as [[${path(key)}]] tables")
                return emptyList()
            } ?: return emptyList()

        return (0 until arr.size()).mapNotNull { i ->
            try {
                child(arr.getTable(i), "$key[$i]")
            } catch (_: RuntimeException) {
                problem("'${path(key)}[$i]' must be a table")
                null
            }
        }
    }
}
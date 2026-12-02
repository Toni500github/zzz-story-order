import org.tomlj.TomlTable
import java.io.File
import java.time.LocalDate

internal class Ctx(
    val root: File,
) {
    val problems = mutableListOf<String>()

    fun problem(file: File, msg: String) {
        problems += "${file.relativeTo(root).invariantSeparatorsPath}: $msg"
    }
}

/**
 * A TOML value type: how to name it in errors, and how to turn tomlj's raw value into T.
 * convert returns null when the raw value is the wrong type.
 */
internal class Kind<T : Any>(
    val label: String,
    val convert: (Any) -> T?,
)

internal object Kinds {
    val STRING = Kind("a string") { it as? String }
    val INT = Kind("an integer") { it as? Long }
    val BOOL = Kind("true or false") { it as? Boolean }
    val DATE = Kind("a date like 2026-12-02") { it as? LocalDate }

    // accepts `3` where a float is expected, so people don't get bitten by `x = 3` vs `x = 3.0`
    val DOUBLE =
        Kind("a number") {
            when (it) {
                is Double -> it
                is Long -> it.toDouble()
                else -> null
            }
        }
}

// ---------- reusable validators: return null if fine, else the rest of the error message ----------

internal fun matches(re: Regex, what: String): (String) -> String? = {
    if (re.matches(it)) null else "must be $what, got \"$it\""
}

internal fun <T : Comparable<T>> within(min: T, max: T): (T) -> String? = {
    if (it in min..max) null else "must be between $min and $max, got $it"
}

/** A TOML table plus everything needed to report errors about it. Strict: never falls back, only records problems. */
internal class TomlReader(
    val ctx: Ctx,
    val file: File,
    val table: TomlTable,
    private val prefix: String = "",
) {
    fun problem(msg: String) = ctx.problem(file, msg)

    fun path(key: String) = "$prefix$key"

    fun child(table: TomlTable, key: String) = TomlReader(ctx, file, table, "$prefix$key.")

    fun onlyKeys(allowed: Set<String>) {
        table.keySet().filter { it !in allowed }.forEach {
            problem("unknown key '${path(it)}' (allowed: ${allowed.sorted().joinToString()})")
        }
    }

    // ---------- scalars: one generic core, everything else is a one-liner ----------

    /**
     * Read a scalar of the given kind. Records a problem and returns null if it's missing (and
     * required), has the wrong type, or fails `check`. `check` returns an error tail or null.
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

    fun str(key: String, required: Boolean = true, check: ((String) -> String?)? = null): String? =
        get(key, Kinds.STRING, required) { if (it.isBlank()) "must not be empty" else check?.invoke(it) }

    fun long(key: String, required: Boolean = true, check: ((Long) -> String?)? = null) =
        get(key, Kinds.INT, required, check)

    fun double(key: String, required: Boolean = true, check: ((Double) -> String?)? = null) =
        get(key, Kinds.DOUBLE, required, check)

    fun bool(key: String, required: Boolean = false) = get(key, Kinds.BOOL, required)

    fun date(key: String, required: Boolean = true) = get(key, Kinds.DATE, required)

    // ---------- arrays and tables ----------

    /** An array whose elements must all be of `kind`. Bad elements are reported as key[i] and skipped. */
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

    /** A single [table] or inline table, as its own reader. */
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

    /** Rows of an [[array-of-tables]], each its own reader prefixed "key[i].". */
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
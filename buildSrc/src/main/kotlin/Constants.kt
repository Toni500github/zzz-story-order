private val EVENT_COMMON_FIELDS =
    listOf(
        KindField("title", Kinds.STRING),
        KindField("text", Kinds.STRING, required = false),
        ImageField("image"),
    )

internal val TABLES =
    listOf(
        EventTable("events", EVENT_COMMON_FIELDS),
        EventTable(
            "agents-story",
            listOf(
                KindField("title", Kinds.STRING),
                KindField("agent", Kinds.STRING),
                KindField("game8-id", Kinds.STRING, required = false),
                KindField("fandom-wiki", Kinds.STRING, required = false),
                ImageField("image"),
            ),
        ),
        EventTable(
            "spoilers",
            EVENT_COMMON_FIELDS +
                KindField(
                    "suggested-patch",
                    Kinds.STRING,
                    required = false,
                    check = matches(Regex("\\d+\\.\\d+"), "a quoted string like \"1.0\""),
                ),
        ),
    )

internal const val MAX_IMAGE_BYTES = 1_000_000 // Keeps the published site small
internal val VALID_NAME = Regex("[a-z0-9][a-z0-9-]*")
internal val MANIFEST_CHAPTER_KEYS = setOf("id", "title", "label", "patch")
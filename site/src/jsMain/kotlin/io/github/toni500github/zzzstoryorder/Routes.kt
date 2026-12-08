package io.github.toni500github.zzzstoryorder

const val SITE = "ZZZ Story Order"

fun seasonPath(season: String) = "/$season"

fun chapterPath(season: String, chapter: String) = "/$season/$chapter"

/** Paths in the content are written like "img/x.webp"; Kobweb wants them absolute (it adds the base path). */
fun asset(path: String): String =
    if (path.startsWith("/") || path.startsWith("http")) path else "/$path"
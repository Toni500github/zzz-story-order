package io.github.toni500github.zzzstoryorder.pages

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.modifiers.classNames
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.core.rememberPageContext
import io.github.toni500github.zzzstoryorder.Chapter
import io.github.toni500github.zzzstoryorder.ChapterRef
import io.github.toni500github.zzzstoryorder.Content
import io.github.toni500github.zzzstoryorder.SITE
import io.github.toni500github.zzzstoryorder.Season
import io.github.toni500github.zzzstoryorder.chapterPath
import io.github.toni500github.zzzstoryorder.components.Markdown
import io.github.toni500github.zzzstoryorder.components.NotFound
import io.github.toni500github.zzzstoryorder.components.PageTitle
import io.github.toni500github.zzzstoryorder.components.SectionView
import io.github.toni500github.zzzstoryorder.components.SiteLayout
import io.github.toni500github.zzzstoryorder.seasonPath
import org.jetbrains.compose.web.dom.Article
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Nav
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import com.varabyte.kobweb.silk.components.navigation.Link as NavLink

@Page("/{season}/{chapter}")
@Composable
fun ChapterRoute() {
    val params = rememberPageContext().route.dynamicParams
    val season = params["season"]?.let { Content.season(it) }
    val ref = season?.chapters?.find { it.id == params["chapter"] }
    val chapter = if (season != null && ref != null) Content.chapter(season.id, ref.id) else null
    SiteLayout {
        if (season == null || ref == null || chapter == null) {
            NotFound()
        } else {
            ChapterView(season, ref, chapter)
        }
    }
}

@Composable
private fun ChapterView(season: Season, ref: ChapterRef, chapter: Chapter) {
    PageTitle("${chapter.title} | ${season.title} | $SITE")
    Article {
        NavLink(seasonPath(season.id), "← ${season.title}", Modifier.classNames("back"))

        Div({ classes("meta") }) {
            chapter.label?.let { Span { Text(it) } }
            chapter.patch?.let { Span { Text("Patch $it") } }
        }
        H2({ classes("page-title") }) { Text(chapter.title) }

        Div({ classes("summary") }) { chapter.summary.forEach { Markdown(it) } }

        chapter.sections.forEach { SectionView(it) }

        Pager(season, ref)
    }
}

@Composable
private fun Pager(season: Season, ref: ChapterRef) {
    val i = season.chapters.indexOfFirst { it.id == ref.id }
    val prev = season.chapters.getOrNull(i - 1)
    val next = season.chapters.getOrNull(i + 1)
    Nav({ classes("pager") }) {
        if (prev != null) NavLink(chapterPath(season.id, prev.id), "← ${prev.title}") else Span()
        if (next != null) NavLink(chapterPath(season.id, next.id), "${next.title} →") else Span()
    }
}
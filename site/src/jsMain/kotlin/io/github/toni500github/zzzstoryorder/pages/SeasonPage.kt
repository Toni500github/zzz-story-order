package io.github.toni500github.zzzstoryorder.pages

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.modifiers.classNames
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.core.rememberPageContext
import io.github.toni500github.zzzstoryorder.Content
import io.github.toni500github.zzzstoryorder.SITE
import io.github.toni500github.zzzstoryorder.Season
import io.github.toni500github.zzzstoryorder.chapterPath
import io.github.toni500github.zzzstoryorder.components.NotFound
import io.github.toni500github.zzzstoryorder.components.PageTitle
import io.github.toni500github.zzzstoryorder.components.SiteLayout
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul
import com.varabyte.kobweb.silk.components.navigation.Link as NavLink
import org.jetbrains.compose.web.dom.Section as SectionTag

@Page("/{season}")
@Composable
fun SeasonRoute() {
    val id = rememberPageContext().route.dynamicParams["season"]
    val season = id?.let { Content.season(it) }
    SiteLayout {
        if (season == null) NotFound() else SeasonView(season)
    }
}

@Composable
private fun SeasonView(season: Season) {
    PageTitle("${season.title} | $SITE")
    SectionTag {
        NavLink("/", "← All seasons", Modifier.classNames("back"))
        H2({ classes("page-title") }) { Text(season.title) }
        Ul({ classes("chapters") }) {
            for (c in season.chapters) {
                Li {
                    NavLink(chapterPath(season.id, c.id), Modifier.classNames("chapter-link")) {
                        c.label?.let { Span({ classes("chapter-label") }) { Text(it) } }
                        Span({ classes("chapter-title") }) { Text(c.title) }
                        c.patch?.let { Span({ classes("patch") }) { Text("Patch $it") } }
                    }
                }
            }
        }
    }
}
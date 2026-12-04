package io.github.toni500github.zzzstoryorder.pages

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.modifiers.classNames
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.silk.components.graphics.Image
import io.github.toni500github.zzzstoryorder.Content
import io.github.toni500github.zzzstoryorder.SITE
import io.github.toni500github.zzzstoryorder.asset
import io.github.toni500github.zzzstoryorder.components.PageTitle
import io.github.toni500github.zzzstoryorder.components.SiteLayout
import io.github.toni500github.zzzstoryorder.components.lazyLoading
import io.github.toni500github.zzzstoryorder.seasonPath
import org.jetbrains.compose.web.dom.Footer
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import com.varabyte.kobweb.silk.components.navigation.Link as NavLink
import org.jetbrains.compose.web.dom.Section as SectionTag

@Page
@Composable
fun HomePage() {
    PageTitle(SITE)
    SiteLayout {
        SectionTag({ classes("seasons") }) {
            for (s in Content.seasons) {
                NavLink(seasonPath(s.id), Modifier.classNames("season-card")) {
                    Image(asset(s.cover.src), s.cover.alt, Modifier.classNames("season-cover").lazyLoading())
                    Span({ classes("season-name") }) { Text(s.title) }
                }
            }
        }
    }
}
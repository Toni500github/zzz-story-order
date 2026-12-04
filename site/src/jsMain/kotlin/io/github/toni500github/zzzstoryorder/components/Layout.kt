package io.github.toni500github.zzzstoryorder.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.attrsModifier
import com.varabyte.kobweb.compose.ui.modifiers.classNames
import io.github.toni500github.zzzstoryorder.SITE
import kotlinx.browser.document
import org.jetbrains.compose.web.dom.Footer
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Header
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import com.varabyte.kobweb.silk.components.navigation.Link as NavLink
import org.jetbrains.compose.web.dom.Section as SectionTag // the data class Section lives in Model.kt

@Composable
fun PageTitle(title: String) {
    LaunchedEffect(title) { document.title = title }
}

fun Modifier.lazyLoading(): Modifier = attrsModifier { attr("loading", "lazy") }

@Composable
fun NotFound() {
    PageTitle("Not found | $SITE")
    SectionTag {
        H2({ classes("page-title") }) { Text("Page not found") }
        NavLink("/", "← Back to the seasons", Modifier.classNames("back"))
    }
}

@Composable
fun SiteLayout(content: @Composable () -> Unit) {
    Header {
        H1 { NavLink("/", "ZZZ Story Order") }
        P({ classes("sub") }) { Text("Story summaries, season by season.") }
    }
    content()
    Footer { Text("Unofficial fan project, not affiliated with HoYoverse.") }
}
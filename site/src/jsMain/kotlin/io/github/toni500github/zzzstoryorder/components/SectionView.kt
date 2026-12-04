package io.github.toni500github.zzzstoryorder.components

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.modifiers.classNames
import com.varabyte.kobweb.silk.components.graphics.Image
import io.github.toni500github.zzzstoryorder.Entry
import io.github.toni500github.zzzstoryorder.Section
import io.github.toni500github.zzzstoryorder.SectionSpec
import io.github.toni500github.zzzstoryorder.asset
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.H4
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Section as SectionTag
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
private fun EntryView(spec: SectionSpec, e: Entry) {
    Div({ classes("${spec.key}-item") }) {
        H4 { Text(e.title) }
        e.agent?.let { agent ->
            P({ classes("agent") }) {
                Image(
                    asset("img/agents-mini-icons/$agent.png"),
                    "",
                    Modifier.classNames("agent-icon").lazyLoading(),
                )
                Span { Text(agent) }
            }
        }
        e.text?.let { Markdown(it) }
        if (e.links.isNotEmpty()) {
            P({ classes("links") }) {
                for (l in e.links) {
                    A(
                        href = l.url,
                        attrs = {
                            classes("ext-link")
                            attr("target", "_blank")
                            attr("rel", "noopener")
                        },
                    ) {
                        l.icon?.let {
                            Image(asset(it), "", Modifier.classNames("link-icon").lazyLoading())
                        }
                        Span { Text(l.label) }
                    }
                }
            }
        }
        e.picture?.let { Image(asset(it.src), it.alt, Modifier.lazyLoading()) }
    }
}

@Composable
fun SectionView(section: Section) {
    val spec = section.spec
    SectionTag({ classes(spec.key) }) {
        H3({ classes("with-icon") }) {
            spec.mascot?.let {
                Image(asset(it), "", Modifier.classNames("heading-icon").lazyLoading())
            }
            Span { Text(spec.heading) }
        }
        section.entries.forEach { EntryView(spec, it) }
    }
}

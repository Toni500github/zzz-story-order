package io.github.toni500github.zzzstoryorder.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.varabyte.kobweb.navigation.BasePath
import io.github.toni500github.zzzstoryorder.asset
import org.jetbrains.compose.web.dom.Div

@JsModule("marked")
@JsNonModule
external object Marked {
    fun parse(src: String, options: dynamic = definedExternally): String
}

@JsModule("dompurify")
@JsNonModule
external object DOMPurify {
    fun sanitize(dirty: String): String

    fun addHook(name: String, callback: (node: dynamic) -> Unit)
}

private var purifyReady = false

private fun isExternal(src: String): Boolean =
    src.startsWith("http://") || src.startsWith("https://") || src.startsWith("//") ||
        src.startsWith("data:") || src.startsWith("/")

private fun setupPurify() {
    if (purifyReady) {
        return
    }
    purifyReady = true
    // external links: open in a new tab, no opener
    DOMPurify.addHook("afterSanitizeAttributes") { node ->
        if (node.tagName == "A" && node.getAttribute("href") != null) {
            node.setAttribute("target", "_blank")
            node.setAttribute("rel", "noopener noreferrer")
        }
        if (node.tagName == "IMG") {
            node.setAttribute("loading", "lazy")
            val src = node.getAttribute("src") as? String
            if (src != null && !isExternal(src)) {
                node.setAttribute("src", BasePath.prependTo(asset(src)))
            }
        }
    }
}

private fun toSafeHtml(text: String): String {
    setupPurify()
    val options: dynamic = js("({ breaks: true })") // single newline becomes <br>
    return DOMPurify.sanitize(Marked.parse(text, options))
}

/** Markdown -> sanitized HTML. The only place in the app that uses innerHTML. */
@Composable
fun Markdown(text: String) {
    // key(): a new <div> per text, so the ref block runs again when the text changes
    key(text) {
        Div({
            classes("md")
            ref { element ->
                element.innerHTML = toSafeHtml(text)
                onDispose { }
            }
        })
    }
}
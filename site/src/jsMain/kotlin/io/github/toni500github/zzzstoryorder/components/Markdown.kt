package io.github.toni500github.zzzstoryorder.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.varabyte.kobweb.navigation.BasePath
import io.github.toni500github.zzzstoryorder.asset
import kotlinx.browser.document
import org.jetbrains.compose.web.dom.Div
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLImageElement
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

@JsModule("marked")
@JsNonModule
external object Marked {
    fun parse(src: String, options: dynamic = definedExternally): String

    fun use(vararg extensions: dynamic): dynamic
}

@JsModule("marked-alert")
@JsNonModule
external val markedAlertModule: dynamic

private fun markedAlert(options: dynamic = js("({})")): dynamic {
    val factory = markedAlertModule.default ?: markedAlertModule
    return factory(options)
}

@JsModule("dompurify")
@JsNonModule
external object DOMPurify {
    fun sanitize(dirty: String): String

    fun addHook(name: String, callback: (node: dynamic) -> Unit)
}

private var purifyReady = false
private var markedReady = false
private var lightboxReady = false
private var lightbox: HTMLElement? = null

private fun isExternal(src: String): Boolean =
    src.startsWith("http") || src.startsWith("//") || src.startsWith("data:") || src.startsWith("/")

private fun setupPurify() {
    if (purifyReady) return
    purifyReady = true
    // external links: open in a new tab, noopener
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
            // images inside a link keep their link behavior, all others open the lightbox
            if (node.closest("a") == null) {
                node.classList.add("zoomable")
                node.style.cursor = "zoom-in"
            }
        }
    }
}

private fun setupMarked() {
    if (markedReady) return
    markedReady = true
    Marked.use(
        js("({ breaks: true, gfm: true })"),
        markedAlert(),
    )
}

private fun closeLightbox() {
    lightbox?.remove()
    lightbox = null
}

private fun openLightbox(src: String, alt: String) {
    closeLightbox()

    val overlay = document.createElement("div") as HTMLElement
    overlay.style.cssText =
        "position:fixed;inset:0;z-index:1000;display:flex;align-items:center;" +
        "justify-content:center;background:rgba(0,0,0,.85);cursor:zoom-out;"

    val img = document.createElement("img") as HTMLImageElement
    img.src = src
    img.alt = alt
    img.style.cssText = "max-width:95vw;max-height:95vh;object-fit:contain;"

    overlay.appendChild(img)
    overlay.addEventListener("click", { closeLightbox() })
    document.body?.appendChild(overlay)
    lightbox = overlay
}

private fun setupLightbox() {
    if (lightboxReady) return
    lightboxReady = true
    document.addEventListener("keydown", { e ->
        if ((e as KeyboardEvent).key == "Escape") closeLightbox()
    })
}

private fun toSafeHtml(text: String): String {
    setupPurify()
    setupMarked()
    return DOMPurify.sanitize(Marked.parse(text))
}

/** Markdown -> sanitized HTML. The only place in the app that uses innerHTML. */
@Composable
fun Markdown(text: String) {
    // key(): a new <div> per text, so the ref block runs again when the text changes
    key(text) {
        Div({
            classes("md")
            ref { element ->
                setupLightbox()
                element.innerHTML = toSafeHtml(text)

                // event delegation: one listener covers every image in this block
                val onClick: (Event) -> Unit = { e ->
                    val img = e.target as? HTMLImageElement
                    if (img != null && img.classList.contains("zoomable")) {
                        openLightbox(img.src, img.alt)
                    }
                }
                element.addEventListener("click", onClick)

                onDispose {
                    element.removeEventListener("click", onClick)
                    closeLightbox()
                }
            }
        })
    }
}
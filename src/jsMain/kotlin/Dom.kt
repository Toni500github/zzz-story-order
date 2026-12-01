import kotlinx.browser.document
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLImageElement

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
        }
    }
}

/** Markdown -> sanitized HTML. The only place in the app that uses innerHTML. */
fun markdown(text: String): HTMLElement {
    setupPurify()
    val box = el("div", "md")
    val options: dynamic = js("({ breaks: true })") // single newline becomes <br>
    box.innerHTML = DOMPurify.sanitize(Marked.parse(text, options))
    return box
}

// Small helpers for building DOM nodes.

fun el(tag: String, cls: String = "", text: String = ""): HTMLElement {
    val node = document.createElement(tag) as HTMLElement
    node.className = cls
    node.textContent = text
    return node
}

fun heading(tag: String, text: String, icon: String? = null): HTMLElement {
    val h = el(tag, "with-icon")
    if (icon != null) {
        h.add(img(Picture(icon, ""), "heading-icon"))
    }
    h.add(el("span", text = text))
    return h
}

fun link(href: String, cls: String = "", text: String = ""): HTMLAnchorElement {
    val a = el("a", cls, text) as HTMLAnchorElement
    a.href = href
    return a
}

fun img(p: Picture, cls: String = ""): HTMLImageElement {
    val node = el("img", cls) as HTMLImageElement
    node.src = p.src
    node.alt = p.alt
    node.setAttribute("loading", "lazy")
    return node
}

fun HTMLElement.add(vararg children: HTMLElement): HTMLElement {
    children.forEach { appendChild(it) }
    return this
}
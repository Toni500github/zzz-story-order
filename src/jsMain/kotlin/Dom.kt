import kotlinx.browser.document
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLImageElement

// Small helpers for building DOM nodes. Text always goes through textContent,
// so content can never inject HTML.

fun el(tag: String, cls: String = "", text: String = ""): HTMLElement {
    val node = document.createElement(tag) as HTMLElement
    node.className = cls
    node.textContent = text
    return node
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

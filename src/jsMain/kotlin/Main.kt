import kotlinx.browser.document
import kotlinx.browser.localStorage
import org.w3c.dom.HTMLAnchorElement
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement
import org.w3c.xhr.XMLHttpRequest

external fun encodeURIComponent(s: String): String

class Entry(
    val id: String,
    val season: Int,
    val kind: String,
    val label: String?,
    val title: String,
    val patch: String?,
    val effPatch: String,
    val fandom: String?,
    val game8: Int?,
    val shownIn: List<String>,
    val note: String?,
    val idx: Int,
)

val gKinds = mapOf(
    "main" to "Main",
    "intermission" to "Intermission",
    "interlude" to "Interlude",
    "lull" to "Leisurely Lull",
    "special" to "Special Episode",
)
val gWikis = mapOf("fandom" to "Fandom", "game8" to "Game8")
val gOrders = mapOf("story" to "Story", "release" to "Release")
val gGame8Lists = mapOf("special" to 465159)
const val gGame8Default = 459441
const val gStorage = "zzz_guide."

var wiki = "fandom"
var order = "story"
val hidden = mutableSetOf<String>()
var entries = emptyList<Entry>()

fun el(tag: String, cls: String = "", text: String = ""): HTMLElement {
    val node = document.createElement(tag) as HTMLElement
    node.className = cls
    node.textContent = text
    return node
}

fun load(name: String): String? =
    try { localStorage.getItem(gStorage + name) } catch (_: Throwable) { null }

fun persist() {
    try {
        localStorage.setItem(gStorage + "wiki", wiki)
        localStorage.setItem(gStorage + "order", order)
        localStorage.setItem(gStorage + "hidden", hidden.joinToString(","))
    } catch (_: Throwable) {
    }
    render()
}

fun patchNum(p: String) = p.split(".").let { it[0].toInt() * 1000 + it[1].toInt() }

fun parse(text: String): List<Entry> {
    val data: dynamic = JSON.parse(text)
    var last = "0.0"
    return List(data.length as Int) { i ->
        val o = data[i]
        val wikiO = o["wiki"]
        val shown = o["shown_in"]
        val patch = o["patch"] as? String
        last = patch ?: last
        Entry(
            id = o["id"] as String,
            season = o["season"] as Int,
            kind = o["kind"] as String,
            label = o["label"] as? String,
            title = o["title"] as String,
            patch = patch,
            effPatch = last,
            fandom = if (wikiO == null) null else wikiO["fandom"] as? String,
            game8 = if (wikiO == null) null else wikiO["game8"] as? Int,
            shownIn = if (shown == null) emptyList() else List(shown.length as Int) { j -> shown[j] as String },
            note = o["note"] as? String,
            idx = i,
        )
    }
}

fun linkFor(e: Entry) = when (wiki) {
    "game8" -> "https://game8.co/games/Zenless-Zone-Zero/archives/" +
        (e.game8 ?: gGame8Lists[e.kind] ?: gGame8Default)
    else -> "https://zenless-zone-zero.fandom.com/wiki/" +
        (e.fandom ?: "Special:Search?query=${encodeURIComponent(e.title)}&go=Go")
}

fun card(e: Entry): HTMLElement {
    val estimated = e.patch == null
    val patch = el("span", "patch", (if (estimated) "≈" else "") + e.effPatch)
    if (estimated) patch.title = "Estimated: exact patch not recorded yet"

    val meta = el("div", "meta")
    meta.appendChild(el("span", "badge", gKinds.getValue(e.kind)))
    e.label?.let { meta.appendChild(el("span", text = it)) }
    meta.appendChild(patch)

    val link = el("a", text = e.title) as HTMLAnchorElement
    link.href = linkFor(e)
    link.target = "_blank"
    link.rel = "noopener"
    val heading = el("h3")
    heading.appendChild(link)

    val node = el("article", "entry")
    node.setAttribute("data-kind", e.kind)
    node.appendChild(meta)
    node.appendChild(heading)
    e.note?.let { node.appendChild(el("p", "note", it)) }

    val leaks = entries.filter { e.id in it.shownIn }
    if (leaks.isNotEmpty()) {
        val names = leaks.joinToString(", ") { "${it.title} (${it.effPatch})" }
        node.appendChild(el("p", "leak", "Also shown here: $names"))
    }
    return node
}

fun render() {
    val shown = entries.filter { it.kind !in hidden }
    val list = if (order == "release") shown.sortedWith(compareBy({ patchNum(it.effPatch) }, { it.idx })) else shown
    val timeline = document.getElementById("timeline")!!
    timeline.textContent = ""
    list.groupBy { if (order == "release") "Patch ${it.effPatch}" else "Season ${it.season}" }
        .forEach { (name, items) ->
            val group = el("section", "group")
            group.appendChild(el("h2", text = name))
            items.forEach { group.appendChild(card(it)) }
            timeline.appendChild(group)
        }
}

fun chip(type: String, name: String, label: String, checked: Boolean, kind: String? = null, onChange: (Boolean) -> Unit): HTMLElement {
    val input = el("input") as HTMLInputElement
    input.type = type
    input.name = name
    input.checked = checked
    input.onchange = { _ -> onChange(input.checked); null }
    val box = el("label")
    kind?.let { box.setAttribute("data-kind", it) }
    box.appendChild(input)
    box.appendChild(document.createTextNode(label))
    return box
}

fun fieldset(id: String, legend: String, chips: List<HTMLElement>): HTMLElement {
    val set = el("fieldset")
    set.id = id
    set.appendChild(el("legend", text = legend))
    chips.forEach { set.appendChild(it) }
    return set
}

fun radioSet(id: String, legend: String, options: Map<String, String>, current: String, onPick: (String) -> Unit) =
    fieldset(id, legend, options.map { (value, label) -> chip("radio", id, label, value == current) { onPick(value) } })

fun fail() {
    document.getElementById("timeline")!!.textContent = "Could not load entries.json. Serve the folder over http."
}

fun main() {
    load("wiki")?.takeIf { it in gWikis }?.let { wiki = it }
    load("order")?.takeIf { it in gOrders }?.let { order = it }
    load("hidden")?.split(",")?.filter { it in gKinds }?.let { hidden.addAll(it) }

    val controls = document.getElementById("controls")!!
    controls.appendChild(radioSet("wiki_ctl", "Links", gWikis, wiki) { wiki = it; persist() })
    controls.appendChild(radioSet("order_ctl", "Order", gOrders, order) { order = it; persist() })
    controls.appendChild(fieldset("kind_ctl", "Show", gKinds.map { (kind, name) ->
        chip("checkbox", "kind", name, kind !in hidden, kind) { on -> if (on) hidden.remove(kind) else hidden.add(kind); persist() }
    }))

    val xhr = XMLHttpRequest()
    xhr.open("GET", "entries.json")
    xhr.onload = { _ ->
        try {
            entries = parse(xhr.responseText)
            render()
        } catch (_: Throwable) {
            fail()
        }
        null
    }
    xhr.onerror = { _ -> fail(); null }
    xhr.send()
}

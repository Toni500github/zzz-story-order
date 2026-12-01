import org.w3c.xhr.XMLHttpRequest

/** GET a text file. Calls exactly one of the callbacks. */
fun fetchText(url: String, onOk: (String) -> Unit, onFail: (String) -> Unit) {
    val xhr = XMLHttpRequest()
    xhr.open("GET", url)
    xhr.onload = { _ ->
        val status = xhr.status.toInt()
        if (status in 200..299) {
            onOk(xhr.responseText)
        } else {
            onFail("$url (HTTP $status)")
        }
        null
    }
    xhr.onerror = { _ ->
        onFail("$url (network error)")
        null
    }
    xhr.send()
}
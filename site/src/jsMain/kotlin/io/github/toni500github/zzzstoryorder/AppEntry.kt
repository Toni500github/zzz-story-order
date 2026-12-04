package io.github.toni500github.zzzstoryorder

import androidx.compose.runtime.Composable
import com.varabyte.kobweb.core.App
import com.varabyte.kobweb.silk.SilkApp
import org.jetbrains.compose.web.dom.Main

@App
@Composable
fun AppEntry(content: @Composable () -> Unit) {
    SilkApp {
        Main({ id("app") }) { content() }
    }
}
package com.alhaq.amniquest.app.screens.etc

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.jeziellago.compose.markdowntext.MarkdownText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.alhaq.amniquest.backed.fetchUrlContent

@Composable
fun DocumentViewerScreen(url: String) {
    val context = LocalContext.current
    val isLoading = remember { mutableStateOf(true) }
    val response = remember { mutableStateOf("") }

    LaunchedEffect(url) {
        isLoading.value = true
        response.value = if (url.startsWith("asset://")) {
            val assetPath = url.removePrefix("asset://")
            withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open(assetPath).bufferedReader().use { it.readText() }
                }.getOrElse {
                    "Failed to load offline document: $assetPath"
                }
            }
        } else {
            fetchUrlContent(url) ?: "Failed to load document from $url"
        }
        isLoading.value = false
    }

    val scrollState = rememberScrollState()

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .verticalScroll(scrollState)
                .padding(innerPadding)
                .padding(16.dp)
                .fillMaxSize()
        ) {
            if (isLoading.value) {
                Text("Loading documentation...", style = MaterialTheme.typography.bodyMedium)
            } else {
                MarkdownText(
                    markdown = response.value,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

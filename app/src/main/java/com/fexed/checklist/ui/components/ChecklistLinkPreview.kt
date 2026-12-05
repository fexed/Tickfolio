package com.fexed.checklist.ui.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fexed.checklist.R
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.LinkedHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ChecklistLinkMetadata(
    val title: String?,
    val description: String?,
    val imageUrl: String?
)

@Composable
fun ChecklistLinkPreview(
    link: String,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val metadata = produceState<ChecklistLinkMetadata?>(initialValue = null, link) {
        value = ChecklistLinkPreviewLoader.load(link)
    }.value
    val uri = Uri.parse(link)
    val host = uri.host ?: link
    val title = metadata?.title?.takeIf(String::isNotBlank) ?: host
    val description = metadata?.description?.takeIf(String::isNotBlank)
        ?: link.removePrefix("https://").removePrefix("http://")

    Card(
        onClick = { uriHandler.openUri(link) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val imageUrl = metadata?.imageUrl
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 72.dp, height = 60.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(9.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!metadata?.description.isNullOrBlank()) {
                    Text(
                        text = metadata?.description.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.item_link_open_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

internal object ChecklistLinkPreviewLoader {
    private const val MAX_HTML_BYTES = 512 * 1024
    private const val MAX_REDIRECTS = 4
    private const val TIMEOUT_MILLIS = 4_000
    private val cache = object : LinkedHashMap<String, ChecklistLinkMetadata>(64, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, ChecklistLinkMetadata>?
        ): Boolean = size > 64
    }

    suspend fun load(link: String): ChecklistLinkMetadata? {
        synchronized(cache) { cache[link]?.let { return it } }
        val metadata = try {
            withContext(Dispatchers.IO) { fetch(link) }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        synchronized(cache) { cache[link] = metadata }
        return metadata
    }

    private fun fetch(link: String): ChecklistLinkMetadata? {
        var current = runCatching { URI(link).toURL() }.getOrNull() ?: return null
        if (current.protocol != "https") return null

        repeat(MAX_REDIRECTS + 1) { redirect ->
            val connection = current.openConnection() as? HttpURLConnection ?: return null
            try {
                connection.connectTimeout = TIMEOUT_MILLIS
                connection.readTimeout = TIMEOUT_MILLIS
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("Accept", "text/html")
                connection.setRequestProperty("User-Agent", "Tickfolio Link Preview")
                val status = connection.responseCode
                if (status in 300..399) {
                    if (redirect == MAX_REDIRECTS) return null
                    val location = connection.getHeaderField("Location") ?: return null
                    current = runCatching { current.toURI().resolve(location).toURL() }.getOrNull()
                        ?: return null
                    if (current.protocol != "https") return null
                    return@repeat
                }
                if (status !in 200..299 ||
                    !connection.contentType.orEmpty().contains("text/html", ignoreCase = true)
                ) {
                    return null
                }

                val html = connection.inputStream.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_HTML_BYTES) throw IOException("Link preview page is too large")
                        output.write(buffer, 0, read)
                    }
                    output.toString(Charsets.UTF_8.name())
                }
                return parseMetadata(html, current)
            } finally {
                connection.disconnect()
            }
        }
        return null
    }

    internal fun parseMetadata(html: String, pageUrl: URL): ChecklistLinkMetadata {
        val meta = META_TAG.findAll(html)
            .mapNotNull { match ->
                val attributes = ATTRIBUTE.findAll(match.value).associate { attribute ->
                    val value = attribute.groups[2]?.value
                        ?: attribute.groups[3]?.value
                        ?: attribute.groups[4]?.value.orEmpty()
                    attribute.groups[1]!!.value.lowercase() to value
                }
                val key = (attributes["property"] ?: attributes["name"]).orEmpty().lowercase()
                val content = attributes["content"]?.let(::decodeHtml).orEmpty().trim()
                if (key.isBlank() || content.isBlank()) null else key to content
            }
            .toMap()
        val title = meta["og:title"]
            ?: meta["twitter:title"]
            ?: htmlTitle(html)
        val description = meta["og:description"]
            ?: meta["description"]
            ?: meta["twitter:description"]
        val image = meta["og:image"] ?: meta["twitter:image"]
        val imageUrl = image?.let { runCatching { pageUrl.toURI().resolve(it).toURL() }.getOrNull() }
            ?.takeIf { it.protocol == "https" }
            ?.toString()
        return ChecklistLinkMetadata(title, description, imageUrl)
    }

    private fun htmlTitle(html: String): String? =
        TITLE_TAG.find(html)?.groupValues?.getOrNull(1)?.let(::decodeHtml)?.trim()?.takeIf(String::isNotBlank)

    private fun decodeHtml(value: String): String = value
        .replace("&amp;", "&", ignoreCase = true)
        .replace("&quot;", "\"", ignoreCase = true)
        .replace("&#39;", "'", ignoreCase = true)
        .replace("&apos;", "'", ignoreCase = true)
        .replace("&lt;", "<", ignoreCase = true)
        .replace("&gt;", ">", ignoreCase = true)
        .replace("&nbsp;", " ", ignoreCase = true)

    private val META_TAG = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val ATTRIBUTE = Regex(
        """([A-Za-z_:][-A-Za-z0-9_:.]*)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
        RegexOption.IGNORE_CASE
    )
    private val TITLE_TAG = Regex("<title\\b[^>]*>(.*?)</title\\s*>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
}

package com.fexed.checklist.ui.components

import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChecklistLinkPreviewLoaderTest {
    @Test
    fun readsOpenGraphMetadataAndResolvesSecureRelativeImageUrl() {
        val metadata = ChecklistLinkPreviewLoader.parseMetadata(
            """
                <html>
                    <head>
                        <meta content="A &amp; B" property="og:title">
                        <meta name="description" content="A useful page">
                        <meta property="og:image" content="/preview.jpg">
                    </head>
                </html>
            """.trimIndent(),
            URL("https://example.com/articles/checklist")
        )

        assertEquals("A & B", metadata.title)
        assertEquals("A useful page", metadata.description)
        assertEquals("https://example.com/preview.jpg", metadata.imageUrl)
    }

    @Test
    fun ignoresInsecurePreviewImages() {
        val metadata = ChecklistLinkPreviewLoader.parseMetadata(
            """<meta property="og:image" content="http://images.example.com/preview.jpg">""",
            URL("https://example.com/")
        )

        assertNull(metadata.imageUrl)
    }
}

package uwu.realness.gitveu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun parsesHeadingsBulletsQuotesCodeAndDividers() {
        val md = """
            ## What's Changed
            * **Fix** widget layout for `2x1`
            - Added *session* history and ~~old~~ tracker
            1. First step
            > Important note
            ---
            ```
            adb shell pm grant
            ```
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(7, blocks.size)
        assertTrue(blocks[0] is MarkdownBlock.Heading)
        assertEquals(2, (blocks[0] as MarkdownBlock.Heading).level)

        val b1 = blocks[1] as MarkdownBlock.BulletItem
        assertEquals("•", b1.marker)
        assertTrue(b1.spans.contains(MarkdownSpan.Bold("Fix")))
        assertTrue(b1.spans.contains(MarkdownSpan.Code("2x1")))

        val b2 = blocks[2] as MarkdownBlock.BulletItem
        assertTrue(b2.spans.contains(MarkdownSpan.Italic("session")))
        assertTrue(b2.spans.contains(MarkdownSpan.Strike("old")))

        val b3 = blocks[3] as MarkdownBlock.BulletItem
        assertEquals("1.", b3.marker)

        assertTrue(blocks[4] is MarkdownBlock.Quote)
        assertEquals(MarkdownBlock.Divider, blocks[5])
        assertEquals("adb shell pm grant", (blocks[6] as MarkdownBlock.CodeBlock).code)
    }

    @Test
    fun parsesMarkdownAndBareLinks() {
        val spans = MarkdownParser.parseInline(
            "See [Changelog](https://github.com/Cybertveu/Realness/releases) or https://example.com/test."
        )
        assertEquals(
            MarkdownSpan.Link("Changelog", "https://github.com/Cybertveu/Realness/releases"),
            spans.first { it is MarkdownSpan.Link }
        )
        val bare = spans.filterIsInstance<MarkdownSpan.Link>().last()
        assertEquals("https://example.com/test", bare.url)
        assertEquals(MarkdownSpan.Plain("."), spans.last())
    }
}

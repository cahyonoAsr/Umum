package com.example.ai

import com.example.data.ContentBlock
import com.example.data.RichBlockType
import com.example.data.RichBulletStyle
import com.example.data.RichFontFamily
import com.example.data.RichTextAlign
import java.util.UUID

enum class ExtractedSectionStyle {
    PARAGRAPH,
    BULLET_LIST,
    NUMBERED_LIST,
    CALLOUT;

    companion object {
        fun fromRaw(raw: String?): ExtractedSectionStyle =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PARAGRAPH
    }
}

data class ExtractedSection(
    val id: String = UUID.randomUUID().toString().take(8),
    val heading: String,
    val style: ExtractedSectionStyle,
    val items: List<String>
)

data class ExtractedDocument(
    val documentTitle: String,
    val documentMeta: String,
    val purposeSummary: String,
    val sections: List<ExtractedSection>
) {
    /**
     * Renders a neat, human-readable Indonesian document ready to copy or share.
     */
    fun toFormattedPlainText(): String = buildString {
        if (documentTitle.isNotBlank()) {
            appendLine(documentTitle.trim().uppercase())
        }
        if (documentMeta.isNotBlank()) {
            appendLine(documentMeta.trim())
        }
        if (purposeSummary.isNotBlank()) {
            appendLine()
            appendLine("MAKSUD & TUJUAN:")
            appendLine(purposeSummary.trim())
        }
        sections.forEach { sec ->
            if (sec.heading.isBlank() && sec.items.isEmpty()) return@forEach
            appendLine()
            if (sec.heading.isNotBlank()) {
                appendLine(sec.heading.trim().uppercase())
            }
            sec.items.filter { it.isNotBlank() }.forEachIndexed { index, item ->
                val cleanItem = stripLeadingListPrefix(item.trim(), sec.style)
                when (sec.style) {
                    ExtractedSectionStyle.NUMBERED_LIST -> appendLine("${index + 1}. $cleanItem")
                    ExtractedSectionStyle.BULLET_LIST -> appendLine("• $cleanItem")
                    ExtractedSectionStyle.CALLOUT -> appendLine("▸ $cleanItem")
                    ExtractedSectionStyle.PARAGRAPH -> appendLine(cleanItem)
                }
            }
        }
    }.trim()

    /**
     * Converts the structured document into clean Word-style ContentBlocks ready to insert into Buku Saku.
     */
    fun toWordContentBlocks(): List<ContentBlock> {
        val result = mutableListOf<ContentBlock>()

        if (documentTitle.isNotBlank()) {
            result.add(
                ContentBlock(
                    blockId = newBlockId(),
                    type = RichBlockType.TEXT.name,
                    text = documentTitle.trim(),
                    fontFamily = RichFontFamily.MODERN.name,
                    fontSizeSp = 19L,
                    bold = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#0B2545",
                    bulletStyle = RichBulletStyle.NONE.name
                )
            )
        }

        if (documentMeta.isNotBlank()) {
            result.add(
                ContentBlock(
                    blockId = newBlockId(),
                    type = RichBlockType.TEXT.name,
                    text = documentMeta.trim(),
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 13L,
                    italic = true,
                    alignment = RichTextAlign.CENTER.name,
                    textColorHex = "#0D7C7B",
                    bulletStyle = RichBulletStyle.NONE.name
                )
            )
        }

        if (purposeSummary.isNotBlank()) {
            result.add(
                ContentBlock(
                    blockId = newBlockId(),
                    type = RichBlockType.TEXT.name,
                    text = "Maksud & Tujuan:\n${purposeSummary.trim()}",
                    fontFamily = RichFontFamily.DEFAULT.name,
                    fontSizeSp = 14L,
                    bold = false,
                    alignment = RichTextAlign.LEFT.name,
                    textColorHex = "#0B2545",
                    highlightHex = "#CCFBF1",
                    bulletStyle = RichBulletStyle.CALLOUT.name
                )
            )
        }

        sections.forEach { section ->
            if (section.heading.isNotBlank()) {
                result.add(
                    ContentBlock(
                        blockId = newBlockId(),
                        type = RichBlockType.TEXT.name,
                        text = section.heading.trim(),
                        fontFamily = RichFontFamily.MODERN.name,
                        fontSizeSp = 16L,
                        bold = true,
                        alignment = RichTextAlign.LEFT.name,
                        textColorHex = "#0B2545",
                        bulletStyle = RichBulletStyle.NONE.name
                    )
                )
            }

            val cleanItems = section.items.map { it.trim() }.filter { it.isNotEmpty() }
            when (section.style) {
                ExtractedSectionStyle.NUMBERED_LIST -> {
                    val formatted = cleanItems.mapIndexed { idx, line ->
                        "${idx + 1}. ${stripLeadingListPrefix(line, ExtractedSectionStyle.NUMBERED_LIST)}"
                    }.joinToString("\n\n")
                    if (formatted.isNotBlank()) {
                        result.add(
                            ContentBlock(
                                blockId = newBlockId(),
                                type = RichBlockType.TEXT.name,
                                text = formatted,
                                fontFamily = RichFontFamily.DEFAULT.name,
                                fontSizeSp = 15L,
                                alignment = RichTextAlign.LEFT.name,
                                textColorHex = "#0F172A",
                                bulletStyle = RichBulletStyle.NONE.name
                            )
                        )
                    }
                }

                ExtractedSectionStyle.BULLET_LIST -> {
                    cleanItems.forEach { item ->
                        result.add(
                            ContentBlock(
                                blockId = newBlockId(),
                                type = RichBlockType.TEXT.name,
                                text = stripLeadingListPrefix(item, ExtractedSectionStyle.BULLET_LIST),
                                fontFamily = RichFontFamily.DEFAULT.name,
                                fontSizeSp = 15L,
                                alignment = RichTextAlign.LEFT.name,
                                textColorHex = "#0F172A",
                                bulletStyle = RichBulletStyle.BULLET.name
                            )
                        )
                    }
                }

                ExtractedSectionStyle.CALLOUT -> {
                    val body = cleanItems.joinToString("\n")
                    if (body.isNotBlank()) {
                        result.add(
                            ContentBlock(
                                blockId = newBlockId(),
                                type = RichBlockType.TEXT.name,
                                text = body,
                                fontFamily = RichFontFamily.DEFAULT.name,
                                fontSizeSp = 14L,
                                bold = true,
                                alignment = RichTextAlign.LEFT.name,
                                textColorHex = "#0B2545",
                                highlightHex = "#FEF3C7",
                                bulletStyle = RichBulletStyle.CALLOUT.name
                            )
                        )
                    }
                }

                ExtractedSectionStyle.PARAGRAPH -> {
                    val body = cleanItems.joinToString("\n\n")
                    if (body.isNotBlank()) {
                        result.add(
                            ContentBlock(
                                blockId = newBlockId(),
                                type = RichBlockType.TEXT.name,
                                text = body,
                                fontFamily = RichFontFamily.DEFAULT.name,
                                fontSizeSp = 15L,
                                alignment = RichTextAlign.JUSTIFY.name,
                                textColorHex = "#0F172A",
                                bulletStyle = RichBulletStyle.NONE.name
                            )
                        )
                    }
                }
            }
        }

        return result
    }

    private fun newBlockId(): String = "ocr_${UUID.randomUUID().toString().take(10)}"

    companion object {
        fun stripLeadingListPrefix(text: String, style: ExtractedSectionStyle): String {
            return when (style) {
                ExtractedSectionStyle.NUMBERED_LIST -> text.replace(Regex("^\\d+[.)]\\s+"), "")
                ExtractedSectionStyle.BULLET_LIST -> text.replace(Regex("^[•\\-*▸]\\s+"), "")
                else -> text
            }
        }
    }
}

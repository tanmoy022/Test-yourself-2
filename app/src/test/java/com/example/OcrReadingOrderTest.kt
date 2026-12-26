package com.example

import com.example.data.ocr.OcrReadingOrder
import com.example.data.ocr.PositionedTextBlock
import com.example.data.ocr.PositionedTextLine
import org.junit.Assert.assertEquals
import org.junit.Test

class OcrReadingOrderTest {

    @Test
    fun assembleReadingOrder_ordersStackedParagraphsTopToBottom() {
        val blocks = listOf(
            PositionedTextBlock(
                left = 40, top = 500, right = 900, bottom = 600,
                lines = listOf(PositionedTextLine(40, 500, "Bottom paragraph"))
            ),
            PositionedTextBlock(
                left = 40, top = 80, right = 900, bottom = 180,
                lines = listOf(PositionedTextLine(40, 80, "Header title"))
            ),
            PositionedTextBlock(
                left = 40, top = 260, right = 900, bottom = 380,
                lines = listOf(
                    PositionedTextLine(40, 310, "Middle line two"),
                    PositionedTextLine(40, 260, "Middle line one")
                )
            )
        )

        val result = OcrReadingOrder.assembleReadingOrder(blocks)
        assertEquals(
            "Header title\n\nMiddle line one\nMiddle line two\n\nBottom paragraph",
            result
        )
    }

    @Test
    fun assembleReadingOrder_ordersTwoColumnBandLeftToRightBeforeFooter() {
        val blocks = listOf(
            PositionedTextBlock(
                left = 520, top = 200, right = 940, bottom = 340,
                lines = listOf(PositionedTextLine(520, 200, "Right column"))
            ),
            PositionedTextBlock(
                left = 40, top = 460, right = 940, bottom = 540,
                lines = listOf(PositionedTextLine(40, 460, "Footer notes"))
            ),
            PositionedTextBlock(
                left = 40, top = 205, right = 460, bottom = 340,
                lines = listOf(PositionedTextLine(40, 205, "Left column"))
            )
        )

        val result = OcrReadingOrder.assembleReadingOrder(blocks)
        assertEquals(
            "Left column\n\nRight column\n\nFooter notes",
            result
        )
    }
}

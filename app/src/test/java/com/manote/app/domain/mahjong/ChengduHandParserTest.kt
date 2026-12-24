package com.manote.app.domain.mahjong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 牌谱输入：万 = m、条 = s、筒 = p。
 *
 * 这层是界面与向听计算之间唯一的翻译，用户手输错一个字母就会落到这里，
 * 因此除了正常写法，也把几种会写错的样子（末尾剩数字、花色前没数字、
 * 写了 t、超过四张）固定成明确的错误。
 */
class ChengduHandParserTest {

    @Test
    fun emptyInput_isEmptyHandWithoutError() {
        val parsed = ChengduHandParser.parse("")

        assertTrue(parsed.hand.isEmpty)
        assertNull(parsed.error)
    }

    @Test
    fun groupedNotation_readsAllThreeSuits() {
        val parsed = ChengduHandParser.parse("123m 456s 77p")

        assertNull(parsed.error)
        assertEquals(8, parsed.hand.size)
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.WAN, 1)))
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.WAN, 2)))
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.WAN, 3)))
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.TIAO, 4)))
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.TIAO, 5)))
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.TIAO, 6)))
        assertEquals(2, parsed.hand.countOf(ChengduTile(MahjongSuit.TONG, 7)))
    }

    @Test
    fun perTileLettersAndUppercase_areAccepted() {
        val parsed = ChengduHandParser.parse("1M2m3m 4S5s6s 7P7p")

        assertNull(parsed.error)
        assertEquals(8, parsed.hand.size)
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.WAN, 2)))
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.TIAO, 5)))
        assertEquals(2, parsed.hand.countOf(ChengduTile(MahjongSuit.TONG, 7)))
    }

    @Test
    fun separatorsBetweenGroups_areIgnored() {
        val parsed = ChengduHandParser.parse("123m，456s、77p")

        assertNull(parsed.error)
        assertEquals(8, parsed.hand.size)
    }

    @Test
    fun danglingDigits_reportErrorAndKeepParsedPrefix() {
        val parsed = ChengduHandParser.parse("123m4")

        assertEquals(HandInputError.DanglingDigits("4"), parsed.error)
        assertEquals(3, parsed.hand.size)
        assertEquals(1, parsed.hand.countOf(ChengduTile(MahjongSuit.WAN, 3)))
    }

    @Test
    fun suitWithoutDigits_reportsMissingDigits() {
        val parsed = ChengduHandParser.parse("m123m")

        assertEquals(HandInputError.MissingDigits(MahjongSuit.WAN), parsed.error)
        assertTrue(parsed.hand.isEmpty)
    }

    @Test
    fun unknownSymbol_reportsTheOffendingCharacter() {
        assertEquals(
            HandInputError.UnknownSymbol('0'),
            ChengduHandParser.parse("123m0s").error,
        )
        // 条用 s，不认测试简写里的 t
        assertEquals(
            HandInputError.UnknownSymbol('t'),
            ChengduHandParser.parse("123t").error,
        )
        assertEquals(
            HandInputError.UnknownSymbol('x'),
            ChengduHandParser.parse("123mx").error,
        )
    }

    @Test
    fun fifthCopy_reportsTooManyCopies() {
        val parsed = ChengduHandParser.parse("11111m")

        assertEquals(HandInputError.TooManyCopies(ChengduTile(MahjongSuit.WAN, 1)), parsed.error)
        assertEquals("出错前已经读进来的四张仍保留", 4, parsed.hand.size)
    }

    @Test
    fun fourCopiesAreStillAllowed() {
        val parsed = ChengduHandParser.parse("1111m")

        assertNull(parsed.error)
        assertEquals(4, parsed.hand.countOf(ChengduTile(MahjongSuit.WAN, 1)))
    }
}

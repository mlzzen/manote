package com.manote.app.domain.mahjong

/**
 * 牌谱输入里的花色字母：万 = m、条 = s、筒 = p。
 *
 * 只用小写字母对外展示；解析时 [ChengduHandParser] 也接受大写。
 * 注意与测试辅助 [handOf] 里的 `t` 不同——界面说明按用户习惯用 `s` 代表条。
 */
val MahjongSuit.notationLetter: Char
    get() = when (this) {
        MahjongSuit.WAN -> 'm'
        MahjongSuit.TIAO -> 's'
        MahjongSuit.TONG -> 'p'
    }

/** 牌谱输入出错的几种情况，文案由界面按资源翻译。 */
sealed interface HandInputError {
    /** 数字后面没有跟花色字母，例如 `123m4` 末尾的 `4`。 */
    data class DanglingDigits(val digits: String) : HandInputError

    /** 花色字母前面没有数字，例如 `m123m` 第一个 `m`。 */
    data class MissingDigits(val suit: MahjongSuit) : HandInputError

    /** 出现了 1-9 与 m / s / p 之外的字符，例如 `0`、`t` 或标点。 */
    data class UnknownSymbol(val symbol: Char) : HandInputError

    /** 某一种牌超过了四张。 */
    data class TooManyCopies(val tile: ChengduTile) : HandInputError
}

/**
 * 解析结果。
 *
 * [hand] 是出错之前已经读出来的那部分牌——输入到一半（`123m4`）时画面不会整手清空，
 * 用户能看着已经认出来的牌继续改。出错时 [error] 不为 null，界面会停掉结果区。
 */
data class HandInput(val hand: ChengduHand, val error: HandInputError?)

/**
 * 把玩家输入的牌谱读成 [ChengduHand]。
 *
 * 支持最常见的写法：`123m 456s 77p`（同花色连写），也支持 `1m2m3m` 这样逐张带字母；
 * 空格、逗号、顿号、分号只用来分组，会被忽略。数字只认 1-9，花色只认 m / s / p，
 * 大小写不敏感。
 */
object ChengduHandParser {

    fun parse(input: String): HandInput {
        var hand = ChengduHand.empty
        val digits = StringBuilder()
        var error: HandInputError? = null

        parseLoop@ for (raw in input) {
            val symbol = raw.lowercaseChar()
            when {
                symbol in '1'..'9' -> digits.append(symbol)

                symbol == 'm' || symbol == 's' || symbol == 'p' -> {
                    val suit = when (symbol) {
                        'm' -> MahjongSuit.WAN
                        's' -> MahjongSuit.TIAO
                        else -> MahjongSuit.TONG
                    }
                    if (digits.isEmpty()) {
                        error = HandInputError.MissingDigits(suit)
                        break@parseLoop
                    }
                    for (digit in digits) {
                        val tile = ChengduTile(suit, digit - '0')
                        if (hand.countOf(tile) >= ChengduTile.COPIES) {
                            error = HandInputError.TooManyCopies(tile)
                            break@parseLoop
                        }
                        hand = hand.plus(tile)
                    }
                    digits.clear()
                }

                symbol.isWhitespace() || symbol in ",，、;；" -> Unit

                else -> {
                    error = HandInputError.UnknownSymbol(raw)
                    break@parseLoop
                }
            }
        }

        if (error == null && digits.isNotEmpty()) {
            error = HandInputError.DanglingDigits(digits.toString())
        }
        return HandInput(hand, error)
    }
}

package com.manote.app.ui.mahjong

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.manote.app.R
import com.manote.app.domain.mahjong.ChengduHand
import com.manote.app.domain.mahjong.ChengduHandParser
import com.manote.app.domain.mahjong.ChengduShanten
import com.manote.app.domain.mahjong.ChengduTile
import com.manote.app.domain.mahjong.DiscardOption
import com.manote.app.domain.mahjong.HandInputError
import com.manote.app.domain.mahjong.notationLetter
import com.manote.app.ui.components.ManoteCard
import com.manote.app.ui.components.ManoteHeroCard
import com.manote.app.ui.components.ManoteHeroChip
import com.manote.app.ui.components.ManoteScaffold
import com.manote.app.ui.components.ManoteSectionHeader
import com.manote.app.ui.components.ManoteTextAction
import com.manote.app.ui.components.manoteTextFieldColors
import com.manote.app.ui.theme.manote

/**
 * 算听牌：输进手里剩下的牌，看还差几步听牌、摸哪些牌有用。
 *
 * 参考的是 tenhou 的牌理工具，按成都麻将改了两处：
 * - **没有字牌**，只有万、条、筒三门 1-9，因此手牌用牌谱输入：万 m、条 s、筒 p；
 * - **碰过、杠过也照样算**。手牌只填还没摊出去的那些，副露占掉的面子
 *   由张数倒推（见 `ChengduShanten.meldsOf`），所以十张、七张、
 *   四张甚至只剩一张单钓都能给出向听。
 *
 * 页面自上而下：向听（整页唯一的结论）→ 手牌输入与摊开 → 进张或打牌建议。
 * 输入文本用 `rememberSaveable` 存着，转屏回来不会丢——打牌时转个屏就要重输十三张，
 * 那种事发生一次就不会再打开这个页面了。
 */
@Composable
fun ShantenScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by rememberSaveable { mutableStateOf("") }

    ShantenContent(
        input = input,
        onInputChange = { input = it },
        onClear = { input = "" },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

/**
 * 算听牌页的纯内容层：输入文本由外部给，自己不持有状态。
 *
 * 拆成 Screen + Content 是这一套页面的惯例（见月历页、首页）：
 * 渲染测试要在没有 ViewModel、没有数据库的前提下把页面真画一遍，
 * 状态若长在 Screen 里，就画不出「已经输了十几张牌」的样子。
 */
@Composable
internal fun ShantenContent(
    input: String,
    onInputChange: (String) -> Unit,
    onClear: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val parsed = remember(input) { ChengduHandParser.parse(input) }
    val hand = parsed.hand
    val error = parsed.error

    ManoteScaffold(
        title = stringResource(R.string.mahjong_shanten_title),
        modifier = modifier,
        onNavigateBack = onNavigateBack,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShantenHeroCard(
                hand = hand,
                inputBlank = input.isBlank(),
                hasError = error != null,
            )

            HandCard(
                input = input,
                hand = hand,
                error = error,
                onInputChange = onInputChange,
                onClear = onClear,
            )

            if (error == null) {
                ResultSection(hand = hand)
            }

            Text(
                text = stringResource(R.string.mahjong_shanten_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

/**
 * 英雄卡：整页唯一被放大的数字。
 *
 * 显示的既可能是「2 向听」，也可能是「听牌 / 和了」——两字与三字混排时字号不跳，
 * 因为 headlineLarge 是固定的，变的只是字数。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShantenHeroCard(hand: ChengduHand, inputBlank: Boolean, hasError: Boolean) {
    val colors = MaterialTheme.manote
    val shanten = ChengduShanten.of(hand)
    // 张数为 3 的倍数时（十二张、九张……）这一手既不是「等摸」也不是「该打」，
    // 副露数没有意义，不如不报——报出来反而像是在替一个输错的牌型背书。
    val melds = if (hand.size % 3 == 0) 0 else ChengduShanten.meldsOf(hand)

    ManoteHeroCard {
        Text(
            text = stringResource(R.string.mahjong_shanten_hero_label),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onHeroMuted,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (inputBlank || hasError) {
                stringResource(R.string.common_unavailable)
            } else {
                shantenText(shanten)
            },
            style = MaterialTheme.typography.headlineLarge,
            color = colors.onHero,
        )

        if (inputBlank) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.mahjong_shanten_hero_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onHeroMuted,
            )
            return@ManoteHeroCard
        }
        if (hasError) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.mahjong_shanten_hero_invalid),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onHeroMuted,
            )
            return@ManoteHeroCard
        }

        Spacer(modifier = Modifier.height(10.dp))
        // 胶囊在窄屏上会顶出去，改用 FlowRow 让它自己折行。
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ManoteHeroChip(
                stringResource(R.string.mahjong_shanten_count_format, hand.size),
            )
            if (melds > 0) {
                ManoteHeroChip(
                    stringResource(R.string.mahjong_shanten_melds_format, melds),
                )
            }
        }
    }
}

/**
 * 手牌输入与摊开。
 *
 * 输入框是「我已经有什么」的唯一入口：万 = m、条 = s、筒 = p，支持 `123m 456s 77p`
 * 这种同花色连写。下面把认出来的牌**摊开**：同一种牌有几张就摆几张，
 * 一眼能看出这一门攥了几张；出错时只改输入即可，不必对着键盘一张张点。
 *
 * 碰过、杠过的人最容易在这里输错：把副露那三张也输进来，张数就变成了十三张，
 * 算出来的是「没碰过的一手」——所以提示一直压在卡片底部。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HandCard(
    input: String,
    hand: ChengduHand,
    error: HandInputError?,
    onInputChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    ManoteCard {
        ManoteSectionHeader(
            title = stringResource(R.string.mahjong_shanten_hand_label),
            trailing = {
                if (input.isNotEmpty()) {
                    ManoteTextAction(
                        label = stringResource(R.string.mahjong_shanten_clear),
                        onClick = onClear,
                        chevron = false,
                    )
                }
            },
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text(text = stringResource(R.string.mahjong_shanten_input_placeholder))
            },
            isError = error != null,
            shape = MaterialTheme.shapes.small,
            colors = manoteTextFieldColors(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
            ),
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (error != null) {
            Text(
                text = handInputErrorText(error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            Text(
                text = stringResource(R.string.mahjong_shanten_input_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (hand.isEmpty) {
            Text(
                text = stringResource(R.string.mahjong_shanten_hand_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MAHJONG_TILE_GAP),
                verticalArrangement = Arrangement.spacedBy(MAHJONG_TILE_GAP),
            ) {
                hand.tiles().forEach { tile ->
                    repeat(hand.countOf(tile)) {
                        MahjongTileFace(
                            tile = tile,
                            width = HAND_TILE_WIDTH,
                            contentDescription = tileDescription(tile),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.mahjong_shanten_melds_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 把解析错误翻成一句能照着改的提示。 */
@Composable
private fun handInputErrorText(error: HandInputError): String = when (error) {
    is HandInputError.DanglingDigits -> stringResource(
        R.string.mahjong_shanten_input_error_dangling,
        error.digits,
    )

    is HandInputError.MissingDigits -> stringResource(
        R.string.mahjong_shanten_input_error_missing,
        error.suit.notationLetter.toString(),
    )

    is HandInputError.UnknownSymbol -> stringResource(
        R.string.mahjong_shanten_input_error_unknown,
        error.symbol.toString(),
    )

    is HandInputError.TooManyCopies -> stringResource(
        R.string.mahjong_shanten_input_error_too_many,
        tileDescription(error.tile),
    )
}

/**
 * 结果区：先看有没有和，再按张数分三种说法。
 *
 * `3n+1` 张（十三张、十张……）问「摸什么有用」，`3n+2` 张（十四张、十一张……）问「打哪张」，
 * 其余张数还没成整手，先说清楚还差几张——把一手十二张的牌硬算成「进张」，
 * 报出来的数对不上任何一次真实的摸牌。
 *
 * 张数带余数这件事本身就是「有副露」的信号：碰一组少三张，
 * 所以十张、十一张、七张、八张都是正当的牌局状态，不必刻意凑到十三张。
 * 只有余数为 0（十二张、九张……）才真的还没打完一轮。
 */
@Composable
private fun ResultSection(hand: ChengduHand) {
    if (hand.isEmpty) return

    val shanten = ChengduShanten.of(hand)

    if (shanten < 0) {
        // 已经和了，但「打哪张」照样有用：从和了的手里换出一张，剩下的必然听牌
        // （听回自己刚打出去的那张）。看牌型、算还剩几张、跟别人的听牌对撞，
        // 都要靠这一份。所以这里不给一句「已经和了」就收工。
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ManoteCard {
                Text(
                    text = stringResource(R.string.mahjong_shanten_win_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.mahjong_shanten_win_discard_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DiscardCard(hand = hand)
        }
        return
    }

    when (hand.size % 3) {
        // 十四张、十一张、八张、五张、二张：先打一张
        2 -> DiscardCard(hand = hand)

        // 十三张、十张、七张、四张、一张：等摸一张
        1 -> WaitCard(hand = hand, shanten = shanten)

        else -> ManoteCard {
            Text(
                text = stringResource(R.string.mahjong_shanten_odd_count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 进张：摸到哪些牌能让这一手快一步，各自还剩几张。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaitCard(hand: ChengduHand, shanten: Int) {
    val waits = ChengduShanten.effectiveTiles(hand)
    val isTenpai = shanten == 0

    ManoteCard {
        ManoteSectionHeader(
            title = stringResource(
                if (isTenpai) {
                    R.string.mahjong_shanten_tenpai_waits_label
                } else {
                    R.string.mahjong_shanten_waits_label
                },
            ),
        )
        Spacer(modifier = Modifier.height(12.dp))

        when {
            shanten < 0 -> Text(
                text = stringResource(R.string.mahjong_shanten_win_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            waits.isEmpty() -> Text(
                text = stringResource(R.string.mahjong_shanten_waits_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            else -> {
                Text(
                    text = stringResource(
                        if (isTenpai) {
                            R.string.mahjong_shanten_tenpai_waits_note_format
                        } else {
                            R.string.mahjong_shanten_waits_note_format
                        },
                        waits.sumOf { it.remaining },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MAHJONG_TILE_GAP),
                    verticalArrangement = Arrangement.spacedBy(MAHJONG_TILE_GAP),
                ) {
                    waits.forEach { wait ->
                        MahjongTileFace(
                            tile = wait.tile,
                            width = HAND_TILE_WIDTH,
                            badge = wait.remaining.toString(),
                            contentDescription = tileDescription(wait.tile),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 打牌建议：向听最好的那几种打法，好的排在前面。
 *
 * 「最好」是整份候选里向听最小的**全部**，不是固定的前四条。
 * 一手牌能听牌的打法常常不止一种（`34445567778889m` 就有六种），
 * 它们之间只差进张多少；按条数截掉后面几条，界面上就变成了「这些打法不存在」——
 * 而它们一样听牌，只是听的那几张在外面剩得少。
 *
 * 每条都带一排小牌：那才是「听什么」。只写「进张 6 张」，
 * 人还得自己把这六张拆回两个点数。
 */
@Composable
private fun DiscardCard(hand: ChengduHand) {
    val options = ChengduShanten.bestDiscards(hand)

    ManoteCard {
        ManoteSectionHeader(title = stringResource(R.string.mahjong_shanten_discards_label))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.mahjong_shanten_discards_note_format, options.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))

        options.forEachIndexed { index, option ->
            DiscardRow(option = option)
            if (index != options.lastIndex) {
                Spacer(modifier = Modifier.height(14.dp))
                // 每条候选都带一排小牌，行与行之间不加分隔线就会连成一片：
                // 上一行的「听 6 9」看着像下一行的一部分。
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

/**
 * 一条打法：打哪张 → 打完什么向听 → 摸到哪些牌有用。
 *
 * 那排小牌是这一行真正的信息。合计枚数写在它上面一行，
 * 只当成一个可以快速比较的读数，不必逐块去加。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscardRow(option: DiscardOption) {
    Row(modifier = Modifier.fillMaxWidth()) {
        MahjongTileFace(
            tile = option.tile,
            width = DISCARD_TILE_WIDTH,
            contentDescription = tileDescription(option.tile),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = shantenText(option.shanten),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = when {
                    option.shanten < 0 -> stringResource(R.string.mahjong_shanten_win_note)
                    // 听牌时这一串就是和了牌，叫「进张」会让人以为还得再摸一次
                    option.shanten == 0 -> stringResource(
                        R.string.mahjong_shanten_win_tiles_format,
                        option.ukeire,
                    )

                    else -> stringResource(R.string.mahjong_shanten_ukeire_format, option.ukeire)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (option.waits.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(WAIT_TILE_GAP),
                    verticalArrangement = Arrangement.spacedBy(WAIT_TILE_GAP),
                ) {
                    option.waits.forEach { wait ->
                        MahjongTileFace(
                            tile = wait.tile,
                            width = WAIT_TILE_WIDTH,
                            badge = wait.remaining.toString(),
                            contentDescription = tileDescription(wait.tile),
                        )
                    }
                }
            }
        }
    }
}

/** 向听的中文说法：-1 和了、0 听牌、其余报步数。 */
@Composable
private fun shantenText(shanten: Int): String = when {
    shanten < 0 -> stringResource(R.string.mahjong_shanten_win)
    shanten == 0 -> stringResource(R.string.mahjong_shanten_tenpai)
    else -> stringResource(R.string.mahjong_shanten_tiles_format, shanten)
}

/** 读屏用的一句话，例如「3 筒」。 */
@Composable
private fun tileDescription(tile: ChengduTile): String =
    stringResource(R.string.mahjong_tile_format, tile.rank, tile.suit.label())

/** 手牌与进张里的牌宽：比键盘略大一点，因为这里没有九张一行的硬约束。 */
private val HAND_TILE_WIDTH = 34.dp

/** 打牌建议里的牌宽：它跟着一行文字走，不能比那一行高太多。 */
private val DISCARD_TILE_WIDTH = 32.dp

/**
 * 每条建议下面那排「听什么」的牌宽。
 *
 * 比待打的那张（28dp）反而略大一点：这一排才是要读的东西，
 * 而牌面上的角标是按牌宽的比例缩的——26dp 时那个数字只剩 5sp 出头，
 * 手机上得凑近看。这里卡在 30dp，与键盘上那排牌（约 36dp）同一个量级。
 */
private val WAIT_TILE_WIDTH = 30.dp

/** 那排小牌的间隙：比手牌紧一档，一整排才不至于散成互不相干的方块。 */
private val WAIT_TILE_GAP = 3.dp

package com.example.mahjongcompanion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

@Composable
fun Guide(page: Screen) {
    when (page) {
        Screen.PLAY_GUIDE -> {
            CardBox(tr(R.string.guide_setup)) {
                Text(tr(R.string.guide_setup_text))
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { Text(tr(R.string.north)); Text(tr(R.string.guide_seat_diagram)); Text(tr(R.string.south)) }
            }
            CardBox(tr(R.string.guide_dice)) { Text(tr(R.string.guide_dice_text)); Text(tr(R.string.guide_dice_example)) }
            CardBox(tr(R.string.guide_deal)) { Text(tr(R.string.guide_deal_text)) }
            CardBox(tr(R.string.guide_missing_suit)) { Text(tr(R.string.guide_missing_suit_text)) }
            CardBox(tr(R.string.guide_end)) { Text(tr(R.string.guide_end_text)) }
        }

        Screen.SCORE_GUIDE -> ScoreGuide()

        Screen.GLOSSARY -> Glossary()

        else -> Tiles()
    }
}

private val glossaryCategories = listOf(
    R.string.glossary_game to R.array.glossary_game_terms,
    R.string.glossary_tiles to R.array.glossary_tile_terms,
    R.string.glossary_missing_suit to R.array.glossary_missing_suit_terms,
    R.string.glossary_melds to R.array.glossary_meld_terms,
    R.string.glossary_winning to R.array.glossary_winning_terms,
    R.string.glossary_fan to R.array.glossary_fan_terms,
    R.string.glossary_settlement to R.array.glossary_settlement_terms
)

@Composable
private fun Glossary() {
    val weights = listOf(1f, 1.2f, 1.4f)
    val headings = listOf(tr(R.string.glossary_chinese), tr(R.string.glossary_pinyin), tr(R.string.glossary_german))
    glossaryCategories.forEach { (title, terms) ->
        CardBox(tr(title)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))) {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(vertical = 8.dp)
                ) {
                    headings.forEachIndexed { column, heading ->
                        Text(
                            heading,
                            Modifier.weight(weights[column]).padding(horizontal = 4.dp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                // Each term spans four array items: Chinese, Pinyin, German term, German meaning.
                stringArrayResource(terms).toList().chunked(4).forEach { (chinese, pinyin, german, meaning) ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(chinese, Modifier.weight(weights[0]).padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)
                            Text(pinyin, Modifier.weight(weights[1]).padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium)
                            Text(german, Modifier.weight(weights[2]).padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(
                            meaning,
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreGuide() {
    CardBox(tr(R.string.guide_pong_kong)) {
        Text(tr(R.string.guide_pong_kong_text))
        val active = tr(R.string.guide_active_payers)
        val discard = tr(R.string.guide_discard_payer)
        ScoreGuideTable(
            listOf(tr(R.string.guide_action), tr(R.string.guide_payer), tr(R.string.guide_points)),
            listOf(1.7f, 1.15f, .8f),
            listOf(
                listOf(tr(R.string.guide_pong_row), tr(R.string.guide_no_payer), "0"),
                listOf(tr(R.string.guide_added_row), active, tr(R.string.guide_each, Kong.ADDED.price)),
                listOf(tr(R.string.guide_claim_row), discard, Kong.CLAIM.price.toString()),
                listOf(tr(R.string.guide_hidden_row), active, tr(R.string.guide_each, Kong.HIDDEN.price))
            )
        )
        Text(tr(R.string.guide_kong_example), style = MaterialTheme.typography.bodyMedium)
    }
    CardBox(tr(R.string.guide_hu_payments)) {
        ScoreFormula(R.string.guide_hu_discard)
        ScoreFormula(R.string.guide_hu_self_draw)
        Text(tr(R.string.guide_hu_cap), style = MaterialTheme.typography.bodyMedium)
        ScoreGuideTable(
            listOf(tr(R.string.guide_fan), tr(R.string.guide_discard_column), tr(R.string.guide_self_draw_column)),
            listOf(.6f, 1f, 1f),
            (0..3).map { fan -> listOf(fan.toString(), (1 shl fan).toString(), ((1 shl fan) + 1).toString()) },
            firstColumnCentered = true
        )
        ScoreFormula(R.string.guide_hu_example)
    }
    CardBox(tr(R.string.guide_fan_hands)) {
        Text(tr(R.string.guide_fan_text))
        ScoreGuideTable(
            listOf(tr(R.string.guide_combination), tr(R.string.guide_fan)),
            listOf(3.5f, 1f),
            listOf(
                R.string.guide_fan_root to 1,
                R.string.guide_fan_triples to 1,
                R.string.guide_fan_hook to 1,
                R.string.guide_fan_pure to 2,
                R.string.guide_fan_pairs to 2,
                R.string.guide_fan_replacement to 1,
                R.string.guide_fan_after to 1,
                R.string.guide_fan_rob to 1,
                R.string.guide_fan_last to 1
            ).map { (label, fan) -> listOf(tr(label), tr(R.string.guide_fan_delta, fan)) }
        )
        Text(tr(R.string.guide_fan_example), style = MaterialTheme.typography.bodyMedium)
    }
    CardBox(tr(R.string.guide_settlement)) {
        ScoreGuideNote(R.string.guide_last_heading, R.string.guide_last_text)
        ScoreGuideNote(R.string.guide_kong_refund_heading, R.string.guide_after_kong_text)
        ScoreGuideNote(R.string.guide_wall_heading, R.string.guide_wall_text)
        ScoreGuideNote(R.string.never_cleared, R.string.never_cleared_help)
        ScoreGuideNote(R.string.violation, R.string.violation_help, MISSING_SUIT_PENALTY)
    }
    Text(tr(R.string.guide_source), style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun ScoreGuideNote(heading: Int, body: Int, vararg args: Any) {
    Column {
        Text(tr(heading), style = MaterialTheme.typography.titleSmall)
        Text(tr(body, *args), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ScoreFormula(resource: Int) {
    // Carets in the resource mark the start and end of the superscript.
    val parts = tr(resource).split('^')
    Text(buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            if (index % 2 == 0) append(part)
            else withStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = .75.em)) { append(part) }
        }
    })
}

@Composable
private fun ScoreGuideTable(
    headings: List<String>,
    weights: List<Float>,
    rows: List<List<String>>,
    firstColumnCentered: Boolean = false
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))) {
        (listOf(headings) + rows).forEachIndexed { rowIndex, cells ->
            val header = rowIndex == 0
            if (!header) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().background(
                    if (header) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                ).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                cells.forEachIndexed { column, cell ->
                    Text(
                        cell,
                        Modifier.weight(weights[column]).padding(horizontal = 4.dp),
                        color = if (header) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                        style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                        textAlign = if (column == 0 && !firstColumnCentered) TextAlign.Start else TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun digits() = tr(R.string.tile_digits)
@Composable
private fun Tiles() {
    val digits = digits()
    val sounds = stringArrayResource(R.array.tile_rank_pinyin)
    val suitSounds = stringArrayResource(R.array.tile_suit_pinyin)
    val suitNames = stringArrayResource(R.array.tile_suit_names)
    val suitCharacters = stringArrayResource(R.array.tile_suit_characters)
    suitNames.zip(suitCharacters).forEachIndexed { suit, (name, han) ->
        CardBox(tr(R.string.guide_tile_suit, name, han)) {
            (1..9).chunked(3).forEach { group ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    group.forEach { rank ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Tile(suit, rank); Text(
                            tr(
                                R.string.guide_tile_chinese,
                                digits[rank - 1].toString(),
                                han
                            )
                        ); Text(
                            tr(
                                R.string.guide_tile_pinyin,
                                if (rank == 1 && suit == 0) tr(R.string.tile_yi_tone_change) else sounds[rank - 1],
                                suitSounds[suit]
                            ), style = MaterialTheme.typography.labelMedium
                        )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(suit: Int, rank: Int) {
    val digits = digits()
    val jade = Color(0xFF176144);
    val red = Color(0xFFAE3D2B);
    val blue = Color(0xFF294A66)
    Surface(
        modifier = Modifier.size(49.dp, 66.dp),
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFFFFF8E1),
        shadowElevation = 2.dp
    ) {
        if (suit == 0) Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                digits[rank - 1].toString(),
                fontSize = 22.sp,
                color = blue
            ); Text(tr(R.string.guide_traditional_character), fontSize = 21.sp, color = red)
        }
        else Canvas(Modifier
            .fillMaxSize()
            .padding(5.dp)) {
            if (suit == 1 && rank == 1) {
                drawLine(
                    jade,
                    Offset(size.width * .15f, size.height * .8f),
                    Offset(size.width * .55f, size.height * .57f),
                    size.width * .15f,
                    StrokeCap.Round
                )
                drawOval(
                    jade,
                    Offset(size.width * .25f, size.height * .38f),
                    androidx.compose.ui.geometry.Size(size.width * .50f, size.height * .32f)
                ); drawCircle(
                    jade,
                    size.width * .17f,
                    Offset(size.width * .63f, size.height * .35f)
                ); drawLine(
                    red,
                    Offset(size.width * .73f, size.height * .34f),
                    Offset(size.width * .9f, size.height * .36f),
                    size.width * .07f
                ); drawCircle(
                    Color.White,
                    size.width * .035f,
                    Offset(size.width * .66f, size.height * .32f)
                )
            } else {
                val rows = when (rank) {
                    1 -> listOf(1); 2 -> listOf(1, 1); 3 -> listOf(1, 1, 1); 4 -> listOf(
                        2,
                        2
                    ); 5 -> listOf(2, 1, 2); 6 -> listOf(2, 2, 2); 7 -> listOf(
                        1,
                        2,
                        2,
                        2
                    ); 8 -> listOf(2, 2, 2, 2); else -> listOf(3, 3, 3)
                }
                rows.forEachIndexed { row, count ->
                    repeat(count) { col ->
                        val center = Offset(
                            size.width * (col + 1) / (count + 1),
                            size.height * (row + .5f) / rows.size
                        );
                        val ink = listOf(jade, blue, red)[row % 3]
                        if (suit == 2) {
                            val radius =
                                size.width * (if (rank == 1) .38f else if (rank >= 9) .105f else .135f); drawCircle(
                                ink,
                                radius,
                                center
                            ); drawCircle(Color.White, radius * .62f, center); drawCircle(
                                ink,
                                radius * .36f,
                                center
                            )
                        } else {
                            val length = size.height / rows.size * .28f; drawLine(
                                ink,
                                center.copy(y = center.y - length),
                                center.copy(y = center.y + length),
                                size.width * .09f,
                                StrokeCap.Round
                            ); drawLine(
                                jade,
                                center.copy(x = center.x - size.width * .08f),
                                center.copy(x = center.x + size.width * .08f),
                                size.width * .05f
                            )
                        }
                    }
                }
            }
        }
    }
}

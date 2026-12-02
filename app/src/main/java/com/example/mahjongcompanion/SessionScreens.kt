package com.example.mahjongcompanion

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

data class PlayerSuggestion(val name: String, val emoji: String)
private val stringListSaver = listSaver<SnapshotStateList<String>, String>({ it.toList() }, { it.toMutableStateList() })
private val emojiOptions = defaultEmojis + listOf("🐲", "🐱", "🐶", "🐰", "🐸", "🐵", "🦉", "🐙", "🦋", "🐝", "🌸", "🎋", "🍀", "🌙", "☀️", "🀄")
private val currencies = linkedMapOf("" to R.string.no_currency, "EUR" to R.string.eur, "USD" to R.string.usd, "CNY" to R.string.cny)

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Settings(game: Game, history: List<PlayerSuggestion>, save: (Game)->Unit) {
    var title by rememberSaveable { mutableStateOf(game.title) }
    val names = rememberSaveable(saver = stringListSaver) { game.names.toMutableStateList() }
    val emojis = rememberSaveable(saver = stringListSaver) { game.emojis.toMutableStateList() }
    var focus by remember { mutableIntStateOf(-1) }
    var currency by rememberSaveable { mutableStateOf(game.currency) }
    var rate by rememberSaveable { mutableStateOf(game.rate.replace('.',',')) }
    var showCurrencies by remember { mutableStateOf(false) }
    val amount=rate.replace(',','.').toBigDecimalOrNull()
    val valid=currency.isEmpty() || amount?.signum()==1
    val date = remember(game.createdAt) { dateOnly(game.createdAt.takeIf { it > 0 } ?: System.currentTimeMillis()) }
    CardBox(tr(R.string.session)) {
        OutlinedTextField(title,{ title=it.take(60) },Modifier.fillMaxWidth(),label={ Text(tr(R.string.session_name)) },singleLine=true)
        Text(date)
    }
    CardBox(tr(R.string.seats)) { seats.forEach { seat ->
        var picker by remember { mutableStateOf(false) }
        OutlinedTextField(names[seat],{ value -> names[seat]=value.take(40) },Modifier.fillMaxWidth().onFocusChanged { if(it.isFocused) focus=seat },label={ Text(tr(winds[seat])) },singleLine=true,
            leadingIcon={ Box {
                val description = tr(R.string.pick_emoji,tr(winds[seat]),emojis[seat])
                IconButton({ picker=true },Modifier.semantics { contentDescription=description }) { Text(emojis[seat]) }
                DropdownMenu(expanded=picker,onDismissRequest={picker=false}) {
                    emojiOptions.chunked(5).forEach { group -> Row { group.forEach { emoji ->
                        IconButton({ emojis[seat]=emoji; picker=false }) { Text(emoji) }
                    } } }
                }
            } })
        if(focus==seat) {
            val matches=history.filter { it.name.startsWith(names[seat],true) && it.name !in names }.take(4)
            if(matches.isNotEmpty()) Choices(tr(R.string.played_before),matches.map { tr(R.string.player_name,it.emoji,it.name) },emptySet()) { pos ->
                names[seat]=matches[pos].name
                emojis[seat]=matches[pos].emoji
            }
        }
    } }
    CardBox(tr(R.string.scoring_limit)) { Text(tr(R.string.money_optional))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            ExposedDropdownMenuBox(showCurrencies,{ showCurrencies=it },Modifier.weight(1f)) {
                OutlinedTextField(currencies[currency]?.let { tr(it) } ?: currency,{},Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),readOnly=true,label={Text(tr(R.string.currency))},singleLine=true,trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(showCurrencies)})
                ExposedDropdownMenu(showCurrencies,{ showCurrencies=false }) {
                    currencies.forEach { (code,label) -> DropdownMenuItem(text={Text(tr(label))},onClick={ currency=code; if(code.isEmpty()) rate=""; showCurrencies=false }) }
                }
            }
            OutlinedTextField(rate,{ if(it.matches(Regex("[0-9]{0,9}([,.][0-9]{0,6})?"))) rate=it },Modifier.weight(1f),label={Text(tr(R.string.rate))},singleLine=true,enabled=currency.isNotEmpty(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal))
        }
        if(!valid) Text(tr(R.string.invalid_rate))
    }
    Button({ save(game.copy(names=names.map(String::trim),emojis=emojis.toList(),title=title.trim(),currency=currency,rate=if(currency.isEmpty()) "" else amount?.toPlainString().orEmpty())) },enabled=valid) { Text(tr(R.string.save)) }
}
fun signed(points: Int) = if(points>0) "+$points" else points.toString()
private fun Game.money(points: Int): String? {
    if(currency.isEmpty()) return null
    val unit = Currency.getInstance(currency)
    return NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
        currency=unit; minimumFractionDigits=unit.defaultFractionDigits.coerceAtLeast(0); maximumFractionDigits=minimumFractionDigits
    }.format(rate.toBigDecimal()*points.toBigDecimal())
}
@Composable fun ScoreTable(game: Game, book: List<Ledger>, inspect: (Int, Int) -> Unit) {
    Text(tr(R.string.score_hint))
    val colors = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val positive = if (dark) Color(0xFF91D8A4) else Color(0xFF176437)
    val negative = if (dark) Color(0xFFFFB4AB) else Color(0xFFA12622)
    val zero = if (dark) colors.onSurface else Color.Black
    fun pointColor(value: Int) = when {
        value > 0 -> positive
        value < 0 -> negative
        else -> zero
    }
    val separator = tr(R.string.separator)
    val empty = tr(R.string.empty_value)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Fit all columns on regular screens and keep them legible on narrower ones.
        val handWidth = 56.dp
        val playerWidth = ((this.maxWidth - handWidth) / seats.size).coerceAtLeast(68.dp)
        Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row {
                TableCell(tr(R.string.hand), handWidth, style = MaterialTheme.typography.titleSmall)
                seats.forEach {
                    TableCell(game.player(it), playerWidth, AnnotatedString(tr(winds[it])), style = MaterialTheme.typography.titleSmall)
                }
            }
            book.forEachIndexed { index, ledger ->
                val background = if (ledger.closed) Color.Transparent else colors.secondaryContainer
                Row(Modifier.background(background, RoundedCornerShape(8.dp))) {
                    TableCell(
                        (index + 1).toString(), handWidth,
                        if (ledger.closed) AnnotatedString(tr(R.string.finished)) else null
                    )
                    seats.forEach { seat ->
                        val value = ledger.points(seat)
                        val deltas = ledger.payments.map { it.delta(seat) }.filter { it != 0 }
                        val note = buildAnnotatedString {
                            if (deltas.isEmpty()) append(empty)
                            deltas.forEachIndexed { i, delta ->
                                if (i > 0) append(separator)
                                withStyle(SpanStyle(color = pointColor(delta))) { append(signed(delta)) }
                            }
                        }
                        TableCell(signed(value), playerWidth, note, game.money(value), pointColor(value)) { inspect(index, seat) }
                    }
                }
            }
            HorizontalDivider(Modifier.width(handWidth + playerWidth * seats.size))
            Row {
                TableCell(tr(R.string.total), handWidth, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                seats.forEach { seat ->
                    val sum = book.sumOf { it.points(seat) }
                    TableCell(signed(sum), playerWidth, money = game.money(sum), color = pointColor(sum))
                }
            }
        }
    }
}
@Composable fun RoundScores(game: Game, ledger: Ledger) {
    Surface(shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(vertical=12.dp,horizontal=4.dp)) {
            seats.forEach { seat ->
                val won = seat !in ledger.active
                Column(Modifier.weight(1f).padding(horizontal=3.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text(game.player(seat),Modifier.weight(1f,fill=false),maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodyMedium,
                            color=if(won) MaterialTheme.colorScheme.primary else LocalContentColor.current,fontWeight=if(won) FontWeight.Bold else FontWeight.Normal)
                        if(seat==ledger.dealer) Text(tr(R.string.dealer_star),style=MaterialTheme.typography.bodySmall)
                    }
                    Text(signed(ledger.points(seat)),style=MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
@Composable private fun TableCell(
    value: String,
    width: Dp,
    note: AnnotatedString? = null,
    money: String? = null,
    color: Color = Color.Unspecified,
    style: TextStyle = MaterialTheme.typography.titleLarge,
    maxLines: Int = Int.MAX_VALUE,
    click: (() -> Unit)? = null
) {
    Column(
        Modifier.width(width)
            .then(if (click != null) Modifier.clickable(onClick = click) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 6.dp)
    ) {
        note?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
        Text(value, color = color, style = style, maxLines = maxLines)
        money?.let { Text(it, color = color, style = MaterialTheme.typography.labelMedium) }
    }
}

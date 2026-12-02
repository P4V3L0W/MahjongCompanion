package com.example.mahjongcompanion

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable fun tr(resource: Int, vararg args: Any) = stringResource(resource, *args)
@Composable fun Message.localized(): String {
    val values = args.map { if(it is Message) it.localized() else it }.toTypedArray()
    return quantity?.let { pluralStringResource(resource, it, *values) } ?: tr(resource, *values)
}
@Composable fun Payment.reason() = reasons.map { it.localized() }.joinToString(tr(R.string.separator))
@Composable fun Game.player(seat: Int) = tr(R.string.player_name, emojis.getOrElse(seat) { defaultEmojis[seat] }, names[seat].ifBlank { tr(winds[seat]) })
@Composable fun Game.sessionTitle() = title.ifBlank { tr(R.string.unnamed_session) }
fun dateOnly(time: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(time))
fun Context.localize(message: Message): String {
    val values = message.args.map { if(it is Message) localize(it) else it }.toTypedArray()
    return message.quantity?.let { resources.getQuantityString(message.resource, it, *values) } ?: getString(message.resource, *values)
}

enum class EntryMode(val label: Int) { WIN(R.string.hu), KONG(R.string.kong), WALL(R.string.wall) }
fun Event.entryMode() = when(this) { is Wall -> EntryMode.WALL; is Quad -> EntryMode.KONG; is Win -> if(finish == Finish.ROB) EntryMode.KONG else EntryMode.WIN }
fun Event.label() = if(this is Win && finish == Finish.ROB) R.string.rob else entryMode().label

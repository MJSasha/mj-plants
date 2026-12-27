package dev.mjplants

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.mjbase.ui.MjIconAction
import dev.mjbase.ui.mjScreenEntrance
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

// Single-date variant of MJ Bank's CalendarPicker. A choice is local until «Готово».
private enum class CalendarPane { Days, Months, Years }

@Composable
internal fun CareCalendar(
    title: String, date: LocalDate, today: LocalDate, dismiss: () -> Unit, confirm: (LocalDate) -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(maxOf(date, today)) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(selected)) }
    var pane by rememberSaveable { mutableStateOf(CalendarPane.Days) }
    val first = YearMonth.from(today)
    val last = YearMonth.of(maxOf(2100, today.year, date.year), 12)
    fun show(value: YearMonth) {
        month = value.coerceIn(first, last)
        pane = CalendarPane.Days
    }
    Dialog(dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(pane != CalendarPane.Days) { pane = CalendarPane.Days }
        Surface(
            Modifier.padding(horizontal = 8.dp, vertical = 12.dp).widthIn(max = 440.dp)
                .fillMaxWidth().mjScreenEntrance(title).testTag("care-calendar"),
            shape = shapes.large, color = palette.surface,
        ) {
            Column(Modifier.padding(8.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) { Heading(title) }
                    MonthHeader(month, first, last, pane, { pane = it }, ::show)
                    when (pane) {
                        CalendarPane.Days -> MonthGrid(month, today, selected) { selected = it }
                        CalendarPane.Months -> PeriodList(
                            values = 1..12, active = month.monthValue,
                            label = { month.withMonth(it).monthName() },
                            enabled = { month.withMonth(it) in first..last },
                            choose = { show(month.withMonth(it)) },
                        )
                        CalendarPane.Years -> PeriodList(
                            values = first.year..last.year, active = month.year, label = Int::toString,
                            choose = { show(month.withYear(it)) },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                ) {
                    TextButton(dismiss) { Text("Отмена") }
                    Button(
                        { confirm(selected) }, shape = shapes.small,
                        enabled = pane == CalendarPane.Days && selected >= today && YearMonth.from(selected) == month,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    ) { Text("Готово") }
                }
            }
        }
    }
}

private fun YearMonth.monthName() = atDay(1).display("LLLL").replaceFirstChar { it.titlecase(russian) }

@Composable
private fun MonthHeader(
    month: YearMonth, first: YearMonth, last: YearMonth, pane: CalendarPane,
    switch: (CalendarPane) -> Unit, show: (YearMonth) -> Unit,
) {
    val expanded = pane != CalendarPane.Days
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            TextButton(
                { switch(if (expanded) CalendarPane.Days else CalendarPane.Months) },
                Modifier.heightIn(min = 48.dp).semantics { contentDescription = "Выбрать месяц и год" },
                contentPadding = PaddingValues(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = palette.onSurface),
            ) {
                Text(
                    buildAnnotatedString {
                        append(month.monthName())
                        withStyle(SpanStyle(color = palette.onSurfaceVariant)) { append(" ${month.year}") }
                    },
                    Modifier.weight(1f, fill = false), style = type.titleMedium, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.width(6.dp))
                Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, Modifier.size(20.dp))
            }
        }
        MjIconAction(Icons.Outlined.ChevronLeft, "Предыдущий месяц",
            { show(month.minusMonths(1)) }, enabled = month > first)
        MjIconAction(Icons.Outlined.ChevronRight, "Следующий месяц",
            { show(month.plusMonths(1)) }, enabled = month < last)
    }
    if (expanded) {
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(pane == CalendarPane.Months, { switch(CalendarPane.Months) }, { Text("Месяц") })
            FilterChip(pane == CalendarPane.Years, { switch(CalendarPane.Years) }, { Text("Год") })
        }
    }
}

@Composable
private fun PeriodList(
    values: IntRange, active: Int, label: (Int) -> String, enabled: (Int) -> Boolean = { true },
    choose: (Int) -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxWidth().height(224.dp).mjScreenEntrance(values.first),
        state = rememberLazyListState((active - values.first - 1).coerceAtLeast(0)),
    ) {
        items(values.toList(), key = { it }) { value ->
            val available = enabled(value)
            Text(
                label(value),
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .background(if (value == active) palette.primaryContainer else Color.Transparent)
                    .selectable(value == active, enabled = available, role = Role.Button, onClick = { choose(value) })
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                color = when {
                    !available -> palette.onSurfaceVariant.copy(alpha = .45f)
                    value == active -> palette.onPrimaryContainer
                    else -> palette.onSurface
                },
                style = type.bodyLarge,
            )
        }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, today: LocalDate, selected: LocalDate, choose: (LocalDate) -> Unit) {
    val markerSize = if (LocalDensity.current.fontScale > 1.35f) 44.dp else 34.dp
    Column(Modifier.fillMaxWidth().mjScreenEntrance(month, 3.dp).padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            DayOfWeek.entries.forEach { day ->
                Text(
                    day.getDisplayName(TextStyle.SHORT, russian).replaceFirstChar { it.titlecase(russian) },
                    Modifier.weight(1f), textAlign = TextAlign.Center, color = palette.onSurfaceVariant,
                    style = type.bodySmall, fontWeight = FontWeight.Medium,
                )
            }
        }
        val offset = month.atDay(1).dayOfWeek.value - 1
        val days = month.lengthOfMonth()
        repeat((offset + days + 6) / 7) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val day = 1 + week * 7 + weekday - offset
                    val cell = Modifier.weight(1f).height(48.dp)
                    if (day !in 1..days) {
                        Spacer(cell)
                    } else {
                        val date = month.atDay(day)
                        val active = date == selected && date >= today
                        val label = date.display("d MMMM yyyy") + if (date == today) ", сегодня" else ""
                        Box(
                            cell.clip(CircleShape)
                                .selectable(active, enabled = date >= today, role = Role.Button) { choose(date) }
                                .semantics { contentDescription = label },
                            contentAlignment = Alignment.Center,
                        ) {
                            val mark = when {
                                active -> Modifier.background(palette.primary, CircleShape)
                                date == today -> Modifier.border(1.dp, palette.primary, CircleShape)
                                else -> Modifier
                            }
                            Box(Modifier.sizeIn(maxWidth = markerSize).fillMaxWidth().aspectRatio(1f).then(mark),
                                contentAlignment = Alignment.Center) {
                                Text(
                                    day.toString(), style = type.bodyMedium, maxLines = 1,
                                    color = when {
                                        active -> palette.onPrimary
                                        date < today -> palette.onSurfaceVariant.copy(alpha = .45f)
                                        else -> palette.onSurface
                                    },
                                    fontWeight = if (date == today || active) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.jantursky.kascii.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.jantursky.kascii.compose.LocalKasciiTheme
import com.jantursky.kascii.core.Grid
import com.jantursky.kascii.core.KasciiTheme
import com.jantursky.kascii.core.label

/**
 * A month grid. [selectedDay] is drawn as `[14]`, [today] as `(14)`. [month] is 1 to 12.
 *
 * Weeks start on Monday unless [firstDayOfWeek] says otherwise: 1 is Monday through 7 for Sunday, as in ISO 8601.
 *
 * With no callbacks the calendar is a picture. Passing [onDayClick] or [onMonthChange] makes it interactive: each
 * day is its own accessible item with its full date, and [onMonthChange] adds previous and next controls in the
 * title row. The calendar keeps no state of its own. Update [year], [month] and [selectedDay] from the callbacks.
 *
 * @param onDayClick Called with the day number when a day is clicked, or activated with Enter or Space.
 * @param onMonthChange Called with the year and month to show after a previous or next control is activated. December
 * steps forward to January of the next year, and January steps back to December of the previous year.
 */
@Composable
public fun AsciiCalendar(
    year: Int,
    month: Int,
    modifier: Modifier = Modifier,
    selectedDay: Int? = null,
    today: Int? = null,
    firstDayOfWeek: Int = 1,
    onDayClick: ((Int) -> Unit)? = null,
    onMonthChange: ((year: Int, month: Int) -> Unit)? = null,
) {
    require(month in 1..12) { "month must be 1..12, got $month" }
    require(firstDayOfWeek in 1..7) { "firstDayOfWeek must be 1..7, got $firstDayOfWeek" }
    val strings = LocalAsciiStrings.current
    val theme = LocalKasciiTheme.current
    val title = "${strings.monthNames[month - 1]} $year"
    val interactive = onDayClick != null || onMonthChange != null
    val grid =
        renderCalendar(
            year,
            month,
            selectedDay,
            today,
            theme,
            strings,
            firstDayOfWeek,
            controls = onMonthChange != null,
        )
    if (!interactive) {
        val description =
            listOfNotNull(
                "${strings.calendar}, $title",
                selectedDay?.let { "selected day $it" },
                today?.let { "today $it" },
            )
        GridSurface(grid, modifier, description.joinToString(", "))
        return
    }
    CellOverlay(grid.cols, grid.rows, modifier) {
        GridSurface(grid, theme = theme)
        if (onMonthChange != null) {
            val (prevYear, prevMonth) = shiftMonth(year, month, -1)
            val (nextYear, nextMonth) = shiftMonth(year, month, 1)
            MonthControl(0, strings.previousMonth) { onMonthChange(prevYear, prevMonth) }
            MonthControl(grid.cols - 1, strings.nextMonth) { onMonthChange(nextYear, nextMonth) }
        }
        for (day in 1..daysInMonth(year, month)) {
            val slot = offset(year, month, firstDayOfWeek) + day - 1
            val isSelected = day == selectedDay
            val isToday = day == today
            val dayName = "${strings.monthNames[month - 1]} $day, $year" + (if (isToday) ", today" else "")
            val interaction = remember { MutableInteractionSource() }
            val activate =
                if (onDayClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null) { onDayClick(day) }
                } else {
                    Modifier
                }
            Box(
                Modifier
                    .gridCell(slot % 7 * DAY_WIDTH, 2 + slot / 7, DAY_WIDTH)
                    .semantics {
                        contentDescription = dayName
                        selected = isSelected
                    }.then(activate),
            )
        }
    }
}

@Composable
private fun MonthControl(
    col: Int,
    name: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .gridCell(col, 0)
            .semantics { contentDescription = name }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    )
}

internal fun renderCalendar(
    year: Int,
    month: Int,
    selectedDay: Int?,
    today: Int?,
    theme: KasciiTheme,
    strings: AsciiStrings = AsciiStrings(),
    firstDayOfWeek: Int = 1,
    controls: Boolean = false,
): Grid {
    val days = daysInMonth(year, month)
    val start = offset(year, month, firstDayOfWeek)
    val grid = Grid(DAY_WIDTH * 7, 2 + (start + days + 6) / 7)
    grid.label(grid.cols / 2, 0, "${strings.monthNames[month - 1]} $year")
    if (controls) {
        grid.put(0, 0, '<', theme.dim())
        grid.put(grid.cols - 1, 0, '>', theme.dim())
    }
    strings.weekdays.forEachIndexed { i, _ ->
        val name = strings.weekdays[(i + firstDayOfWeek - 1) % 7]
        grid.write(i * DAY_WIDTH, 1, " $name ", theme.dim())
    }
    for (day in 1..days) {
        val slot = start + day - 1
        val text =
            when (day) {
                selectedDay -> "[${day.toString().padStart(2)}]"
                today -> "(${day.toString().padStart(2)})"
                else -> " ${day.toString().padStart(2)} "
            }
        grid.write(slot % 7 * DAY_WIDTH, 2 + slot / 7, text, if (day == selectedDay) theme.accent else null)
    }
    return grid
}

/** The column of day 1 in the first week: how many empty cells come before it. */
internal fun offset(
    year: Int,
    month: Int,
    firstDayOfWeek: Int,
): Int {
    require(firstDayOfWeek in 1..7) { "firstDayOfWeek must be 1..7, got $firstDayOfWeek" }
    return (dayOfWeek(year, month, 1) + 7 - firstDayOfWeek % 7) % 7
}

/** The year and month [delta] months away from [year] and [month], wrapping across years. */
internal fun shiftMonth(
    year: Int,
    month: Int,
    delta: Int,
): Pair<Int, Int> {
    val total = year * 12 + (month - 1) + delta
    return Pair(total.floorDiv(12), total.mod(12) + 1)
}

internal fun daysInMonth(
    year: Int,
    month: Int,
): Int =
    when (month) {
        2 -> if (isLeap(year)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

private fun isLeap(year: Int) = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

/** Day of the week for a date: 0 is Sunday. Sakamoto's method. */
internal fun dayOfWeek(
    year: Int,
    month: Int,
    day: Int,
): Int {
    val y = if (month < 3) year - 1 else year
    return (y + y / 4 - y / 100 + y / 400 + MONTH_OFFSETS[month - 1] + day) % 7
}

private val MONTH_OFFSETS = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
private const val DAY_WIDTH = 4

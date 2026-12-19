package com.jantursky.kascii.samples.gallery.examples

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.jantursky.kascii.components.AsciiCalendar

// The caller holds the month and the selected day. Clicking a day or a month control reports it, and the calendar
// is redrawn from the new state. The week starts on Sunday here.
@Composable
fun InteractiveCalendarExample(modifier: Modifier = Modifier) {
    var year by remember { mutableIntStateOf(2026) }
    var month by remember { mutableIntStateOf(11) }
    var selectedDay by remember { mutableStateOf<Int?>(20) }
    AsciiCalendar(
        year = year,
        month = month,
        modifier = modifier,
        selectedDay = selectedDay,
        today = if (year == 2026 && month == 11) 12 else null,
        firstDayOfWeek = 7,
        onDayClick = { selectedDay = it },
        onMonthChange = { newYear, newMonth ->
            year = newYear
            month = newMonth
            selectedDay = null
        },
    )
}

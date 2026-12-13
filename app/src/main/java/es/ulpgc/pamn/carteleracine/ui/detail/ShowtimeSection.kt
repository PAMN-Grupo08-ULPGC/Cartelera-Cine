package es.ulpgc.pamn.carteleracine.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.ShowtimeSummary
import java.time.LocalDate
import java.time.ZoneId

const val SHOWTIME_SECTION_TAG = "detail-showtimes"
fun showtimeTag(id: String) = "showtime-$id"

@Composable
fun ShowtimeSection(
    days: List<ShowtimeDay>,
    selectedDay: ShowtimeDay?,
    zone: ZoneId,
    onDaySelected: (LocalDate) -> Unit,
    onShowtimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().testTag(SHOWTIME_SECTION_TAG),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.detail_showtimes), style = MaterialTheme.typography.titleMedium)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(days, key = { it.date }) { day ->
                FilterChip(
                    selected = day.date == selectedDay?.date,
                    onClick = { onDaySelected(day.date) },
                    label = { Text(day.label) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        selectedDay?.showtimes.orEmpty().forEach { showtime ->
            ShowtimeCard(showtime, zone, onShowtimeSelected)
        }
    }
}

@Composable
private fun ShowtimeCard(
    showtime: ShowtimeSummary,
    zone: ZoneId,
    onShowtimeSelected: (String) -> Unit,
) {
    val time = formatShowtimeTime(showtime.startsAt, zone) ?: showtime.startsAt
    Card(
        onClick = { onShowtimeSelected(showtime.id) },
        enabled = !showtime.isSoldOut,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(showtimeTag(showtime.id)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                time,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(
                    R.string.detail_showtime_meta,
                    showtime.hallName,
                    formatPrice(showtime.priceCents),
                ),
                modifier = Modifier.padding(start = 12.dp).weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (showtime.isSoldOut) {
                Text(
                    stringResource(R.string.detail_sold_out),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

package es.ulpgc.pamn.carteleracine.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.ShowtimeSummary
import es.ulpgc.pamn.carteleracine.ui.components.SectionHeader
import java.time.LocalDate
import java.time.ZoneId

const val SHOWTIME_SECTION_TAG = "detail-showtimes"
fun showtimeTag(id: String) = "showtime-$id"

/** Sesiones por fila en la rejilla, como en el prototipo 08. */
private const val SHOWTIMES_PER_ROW = 3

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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionHeader(stringResource(R.string.detail_showtimes))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
            items(days, key = { it.date }) { day ->
                DayTile(day.label, day.date == selectedDay?.date) { onDaySelected(day.date) }
            }
        }
        selectedDay?.showtimes.orEmpty().chunked(SHOWTIMES_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { showtime ->
                    ShowtimeTile(showtime, zone, onShowtimeSelected, Modifier.weight(1f))
                }
                repeat(SHOWTIMES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Día como baldosa: rellena de acento cuando está elegido. */
@Composable
private fun DayTile(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primary else colors.surfaceContainerHigh,
            contentColor = if (selected) colors.onPrimary else colors.onSurface,
        ),
        modifier = Modifier.heightIn(min = 56.dp).widthIn(min = 72.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp).fillMaxWidth(),
        )
    }
}

@Composable
private fun ShowtimeTile(
    showtime: ShowtimeSummary,
    zone: ZoneId,
    onShowtimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val time = formatShowtimeTime(showtime.startsAt, zone) ?: showtime.startsAt
    Card(
        onClick = { onShowtimeSelected(showtime.id) },
        enabled = !showtime.isSoldOut,
        modifier = modifier.heightIn(min = 72.dp).testTag(showtimeTag(showtime.id)),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceContainer,
            disabledContainerColor = colors.surfaceContainerLow,
        ),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                time,
                style = MaterialTheme.typography.titleLarge,
                color = if (showtime.isSoldOut) colors.onSurfaceVariant else colors.onSurface,
                textDecoration = if (showtime.isSoldOut) TextDecoration.LineThrough else null,
            )
            Text(
                stringResource(R.string.detail_showtime_meta, showtime.hallName, formatPrice(showtime.priceCents)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.primary,
                textAlign = TextAlign.Center,
            )
            if (showtime.isSoldOut) {
                Text(
                    stringResource(R.string.detail_sold_out),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.error,
                )
            }
        }
    }
}

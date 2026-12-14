package es.ulpgc.pamn.carteleracine.ui.seats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Seat
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatMap
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatStatus
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

private val CELL_SIZE = 48.dp       // área táctil mínima (RNF-09); la sala se desplaza si no cabe

/** Cuadrícula de la sala. Las celdas sin asiento quedan vacías y forman los pasillos. */
@Composable
fun SeatMapView(seatMap: SeatMap, selectedIds: Set<String>, onSeatClick: (Seat) -> Unit, modifier: Modifier = Modifier) {
    val seatsByPosition = seatMap.seats.associateBy { it.gridRow to it.gridColumn }
    val scrollState = rememberScrollState()  // si la sala no cabe, se abre por la izquierda: con las letras de fila
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.seats_screen), style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column(Modifier.horizontalScroll(scrollState)) {
        // La pantalla ocupa el ancho de los asientos (sin la columna de letras)
        ScreenBar(Modifier.padding(start = CELL_SIZE, top = 6.dp, bottom = 12.dp).width(CELL_SIZE * seatMap.gridColumns))
        for (gridRow in 1..seatMap.gridRows) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val rowName = seatMap.seats.firstOrNull { it.gridRow == gridRow }?.row.orEmpty()
                Box(Modifier.size(CELL_SIZE), contentAlignment = Alignment.Center) {
                    Text(rowName, style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                for (gridColumn in 1..seatMap.gridColumns) {
                    val seat = seatsByPosition[gridRow to gridColumn]
                    if (seat == null) Box(Modifier.size(CELL_SIZE))
                    else SeatCell(seat, seat.id in selectedIds, onSeatClick)
                }
            }
        }
    }
    }
}

/** Libre: número sobre fondo; seleccionado: ✓; ocupado: borde y ✕. No depende solo del color. */
@Composable
private fun SeatCell(seat: Seat, isSelected: Boolean, onClick: (Seat) -> Unit) {
    val isAvailable = seat.status == SeatStatus.AVAILABLE
    val state = stringResource(
        when {
            isSelected -> R.string.seat_selected
            isAvailable -> R.string.seat_available
            else -> R.string.seat_taken
        }
    )
    val description = stringResource(R.string.seat_description, seat.row, seat.number, state)
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .size(CELL_SIZE)
            .padding(4.dp)
            .toggleable(isSelected, enabled = isAvailable, role = Role.Checkbox) { onClick(seat) }
            .semantics { contentDescription = description },
        // Esquinas de arriba más redondeadas: recuerda al respaldo de una butaca
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
        color = when {
            isSelected -> colors.primary
            isAvailable -> colors.surfaceContainerHighest
            else -> colors.surfaceContainerLow
        },
        contentColor = when {
            isSelected -> colors.onPrimary
            isAvailable -> colors.onSurface
            else -> colors.onSurfaceVariant.copy(alpha = 0.6f)
        },
        border = if (isAvailable) null else BorderStroke(1.dp, colors.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = when {
                    isSelected -> "✓"
                    isAvailable -> seat.number.toString()
                    else -> "✕"
                },
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clearAndSetSemantics {},     // TalkBack ya lee la descripción
            )
        }
    }
}

/** Pantalla de la sala: una barra luminosa que se desvanece hacia la sala. */
@Composable
private fun ScreenBar(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(accent))
        Box(Modifier.fillMaxWidth().height(18.dp)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.25f), Color.Transparent))))
    }
}

/** Sala de ejemplo para las vistas previas: 3 filas con un pasillo en la columna 4. */
internal val previewSeatMap = SeatMap(
    showtimeId = "preview", startsAt = "2026-12-20T19:45:00Z", hallName = "Sala 1",
    priceCents = 920, gridRows = 3, gridColumns = 7,
    seats = listOf("A", "B", "C").flatMapIndexed { index, row ->
        listOf(1, 2, 3, 5, 6, 7).mapIndexed { position, column ->
            val status = if (column == 2) SeatStatus.SOLD else SeatStatus.AVAILABLE
            Seat("$row$column", row, position + 1, index + 1, column, status)
        }
    },
)

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun SeatMapPreview() = CarteleraCineTheme {
    Surface { SeatMapView(previewSeatMap, setOf("A1", "A3"), {}) }
}

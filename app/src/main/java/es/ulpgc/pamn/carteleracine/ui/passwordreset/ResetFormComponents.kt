package es.ulpgc.pamn.carteleracine.ui.passwordreset

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.carteleracine.ui.components.AppTopBar
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton

/** Armazón común de las dos pantallas: barra con «Volver» y formulario con scroll. */
@Composable
fun ResetFormScaffold(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = { AppTopBar(title = title, onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun ResetError(text: String) = Text(
    text, color = MaterialTheme.colorScheme.error,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },   // TalkBack lo lee al aparecer
)

@Composable
fun ResetNotice(text: String) = Text(
    text, color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
fun SubmitButton(text: String, isSubmitting: Boolean, onClick: () -> Unit) {
    PrimaryButton(
        text = text,
        onClick = onClick,
        enabled = !isSubmitting,
        loading = isSubmitting,
        modifier = Modifier.fillMaxWidth(),
    )
}

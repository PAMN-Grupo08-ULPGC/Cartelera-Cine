package es.ulpgc.pamn.carteleracine.ui.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.ui.components.AppTextField

/** Texto de cada error de campo (la validación devuelve el tipo, la vista elige el texto). */
@Composable
fun InputError.message(): String = stringResource(
    when (this) {
        InputError.REQUIRED -> R.string.input_error_required
        InputError.INVALID_EMAIL -> R.string.input_error_invalid_email
        InputError.TOO_SHORT -> R.string.input_error_too_short
        InputError.TOO_LONG -> R.string.input_error_too_long
        InputError.EMAIL_TAKEN -> R.string.input_error_email_taken
        InputError.INVALID -> R.string.input_error_invalid
        InputError.MISMATCH -> R.string.input_error_mismatch
    }
)

@Composable
fun EmailField(value: String, onValueChange: (String) -> Unit, error: InputError?, modifier: Modifier = Modifier) {
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(R.string.field_email),
        placeholder = stringResource(R.string.field_email_placeholder),
        leadingIcon = Icons.Outlined.Email,   // decorativo: ya hay etiqueta
        isError = error != null,
        supportingText = error?.message(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun PasswordField(
    value: String, onValueChange: (String) -> Unit, error: InputError?, modifier: Modifier = Modifier,
    hint: String? = null, onDone: () -> Unit = {},
    label: String = stringResource(R.string.field_password), imeAction: ImeAction = ImeAction.Done,
) {
    var isVisible by rememberSaveable { mutableStateOf(false) }
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        leadingIcon = Icons.Outlined.Lock,
        trailingIcon = {
            IconButton(onClick = { isVisible = !isVisible }) {          // IconButton ya mide 48 dp (RNF-09)
                Icon(
                    if (isVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = stringResource(if (isVisible) R.string.hide_password else R.string.show_password),
                )
            }
        },
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        isError = error != null,
        supportingText = error?.message() ?: hint,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.fillMaxWidth(),
    )
}

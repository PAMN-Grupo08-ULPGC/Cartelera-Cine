package es.ulpgc.pamn.carteleracine.ui.state

/**
 * Estado de una pantalla con datos asíncronos (RNF-07).
 * Cada ViewModel expone un `StateFlow<UiState<T>>` y la pantalla dibuja
 * un contenido distinto para cada caso.
 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data object Empty : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
}

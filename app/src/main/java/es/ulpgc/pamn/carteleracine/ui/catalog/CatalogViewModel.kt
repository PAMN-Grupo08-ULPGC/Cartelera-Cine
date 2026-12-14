package es.ulpgc.pamn.carteleracine.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogResult
import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Cartelera y selección de cine (spec app 002). */
class CatalogViewModel(private val repository: CatalogRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    init { load() }

    fun retry() = load()

    fun onQueryChange(query: String) = _uiState.update { it.copy(query = query) }

    fun onGenreChange(genre: String?) = _uiState.update { it.copy(genre = genre) }

    fun onCinemaSelected(cinemaId: String) {
        _uiState.update {
            it.copy(status = CatalogStatus.LOADING, query = "", genre = null, error = null)
        }
        viewModelScope.launch { apply(repository.selectCinema(cinemaId)) }
    }

    private fun load() {
        _uiState.update { it.copy(status = CatalogStatus.LOADING, error = null) }
        viewModelScope.launch { apply(repository.load()) }
    }

    private fun apply(result: CatalogResult) = _uiState.update {
        when (result) {
            is CatalogResult.Loaded -> it.copy(
                status = CatalogStatus.CONTENT,
                cinemas = result.cinemas,
                selectedCinema = result.selectedCinema,
                movies = result.movies,
                isCached = result.isCached,
                error = null,
            )
            is CatalogResult.NotCached -> it.copy(
                status = CatalogStatus.NO_CACHE_FOR_CINEMA,
                cinemas = result.cinemas,
                selectedCinema = result.selectedCinema,
                movies = emptyList(),
                isCached = true,
                error = null,
            )
            is CatalogResult.Failed -> it.copy(
                status = CatalogStatus.ERROR,
                error = if (result.error == ApiError.Network) CatalogError.NETWORK else CatalogError.UNEXPECTED,
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                CatalogViewModel(application.container.catalogRepository)
            }
        }
    }
}

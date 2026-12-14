package es.ulpgc.pamn.carteleracine.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import es.ulpgc.pamn.carteleracine.CarteleraApplication
import es.ulpgc.pamn.carteleracine.data.remote.dto.User
import es.ulpgc.pamn.carteleracine.data.session.SessionStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Datos de la cuenta abierta; null cuando no hay sesión. */
class ProfileViewModel(sessionStore: SessionStore) : ViewModel() {
    val user: StateFlow<User?> = sessionStore.session
        .map { it?.user }
        .stateIn(viewModelScope, SharingStarted.Eagerly, sessionStore.session.value?.user)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as CarteleraApplication
                ProfileViewModel(application.container.sessionStore)
            }
        }
    }
}

package com.android.spotted.ui.authentification

import com.android.spotted.model.auth.User
import com.android.spotted.ui.components.UiText

data class SignInUiState(
    val isLoading: Boolean = false,
    val errorMessage: UiText? = null,
    val user: User? = null,
)

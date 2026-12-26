package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Hosts : AppRoute

    @Serializable
    data object Terminal : AppRoute

    @Serializable
    data object Sftp : AppRoute

    @Serializable
    data object Vault : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data object About : AppRoute
}

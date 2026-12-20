package com.motorrental.core.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose destinations for Motor Rental Manager.
 */
sealed interface AppRoute {
    @Serializable
    data object Dashboard : AppRoute

    @Serializable
    data object Motorcycles : AppRoute

    @Serializable
    data object History : AppRoute

    @Serializable
    data object Reports : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data class StartRental(val preselectedMotorcycleId: String? = null) : AppRoute

    @Serializable
    data class ActiveRental(val rentalId: String) : AppRoute

    @Serializable
    data class RentalGroup(val groupId: String) : AppRoute

    @Serializable
    data class MotorcycleDetail(val motorcycleId: String) : AppRoute
}

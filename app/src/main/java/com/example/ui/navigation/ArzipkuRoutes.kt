package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface ArzipkuRoute {
    @Serializable
    data object Onboarding : ArzipkuRoute

    @Serializable
    data object Home : ArzipkuRoute

    @Serializable
    data object Documents : ArzipkuRoute

    @Serializable
    data class AddDocument(
        val preselectedCategoryId: String? = null
    ) : ArzipkuRoute

    @Serializable
    data class DocumentDetail(
        val documentId: String
    ) : ArzipkuRoute

    @Serializable
    data class DocumentViewer(
        val documentId: String
    ) : ArzipkuRoute

    @Serializable
    data object Trash : ArzipkuRoute

    @Serializable
    data object Settings : ArzipkuRoute
}

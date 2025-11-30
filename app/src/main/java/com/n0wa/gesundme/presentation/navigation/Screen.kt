package com.n0wa.gesundme.presentation.navigation

sealed class Screen(val route: String) {
    object Main : Screen("main")
    object AddEditWeight : Screen("add_edit_weight/{entryId}") {
        fun createRoute(entryId: Long? = null) = 
            "add_edit_weight/${entryId ?: -1L}"
    }
    object Statistics : Screen("statistics")
    object Settings : Screen("settings")
    object WeightEntriesList : Screen("weight_entries_list")
}

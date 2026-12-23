package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit

/** Remembers how the library was last sorted and laid out. */
object LibraryViewStore {

    private const val PREFS = "library_view"
    private const val KEY_SORT = "sort"
    private const val KEY_GRID = "grid"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun sort(context: Context): String? = prefs(context).getString(KEY_SORT, null)

    fun isGrid(context: Context): Boolean = prefs(context).getBoolean(KEY_GRID, true)

    fun save(context: Context, sort: String, grid: Boolean) {
        prefs(context).edit {
            putString(KEY_SORT, sort)
            putBoolean(KEY_GRID, grid)
        }
    }
}

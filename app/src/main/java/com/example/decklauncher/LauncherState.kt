package com.example.decklauncher

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class LauncherState(
    private val repo: AppRepository,
    private val onLaunch: (String) -> Boolean,
) {
    val tabNames = listOf("PREFERITI", "COLLEZIONE", "RECENTI")

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var favorites by mutableStateOf(repo.loadFavorites())
        private set
    var recents by mutableStateOf(repo.loadRecents())
        private set
    var tab by mutableIntStateOf(1)
        private set
    var selected by mutableIntStateOf(0)
        private set
    /** Incrementato da onResume per ricaricare la lista app (installazioni/rimozioni). */
    var refreshTick by mutableIntStateOf(0)
        private set

    val visible: List<AppEntry>
        get() = when (tab) {
            0 -> apps.filter { it.packageName in favorites }
            2 -> recents.mapNotNull { p -> apps.firstOrNull { it.packageName == p } }
            else -> apps
        }

    val current: AppEntry? get() = visible.getOrNull(selected)

    fun requestRefresh() { refreshTick++ }

    fun updateApps(list: List<AppEntry>) {
        apps = list
        clamp()
    }

    fun move(delta: Int) {
        val n = visible.size
        if (n == 0) return
        selected = (selected + delta).coerceIn(0, n - 1)
    }

    fun select(index: Int) {
        selected = index.coerceIn(0, (visible.size - 1).coerceAtLeast(0))
    }

    fun changeTab(delta: Int) {
        tab = (tab + delta + tabNames.size) % tabNames.size
        selected = 0
    }

    fun goToTab(index: Int) {
        tab = index.coerceIn(0, tabNames.size - 1)
        selected = 0
    }

    fun launchAt(index: Int) {
        val app = visible.getOrNull(index) ?: return
        launch(app.packageName)
    }

    fun launchSelected() {
        current?.let { launch(it.packageName) }
    }

    fun launchRandom() {
        val list = visible
        if (list.isEmpty()) return
        val i = list.indices.random()
        selected = i
        launch(list[i].packageName)
    }

    fun toggleFavorite(packageName: String? = current?.packageName) {
        val p = packageName ?: return
        favorites = if (p in favorites) favorites - p else favorites + p
        repo.saveFavorites(favorites)
        clamp()
    }

    private fun launch(packageName: String) {
        if (onLaunch(packageName)) {
            recents = (listOf(packageName) + recents.filter { it != packageName }).take(30)
            repo.saveRecents(recents)
        }
    }

    private fun clamp() {
        selected = selected.coerceIn(0, (visible.size - 1).coerceAtLeast(0))
    }
}

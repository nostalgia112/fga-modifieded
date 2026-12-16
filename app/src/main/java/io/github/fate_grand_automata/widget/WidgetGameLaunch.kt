package io.github.fate_grand_automata.widget

import android.content.Intent
import io.github.fate_grand_automata.prefs.core.PrefsCore
import io.github.fate_grand_automata.scripts.enums.GameServer
import io.github.fate_grand_automata.scripts.enums.GameServers

internal fun widgetGameIntent(server: String, resolve: (String) -> Intent?): Intent? {
    val games = GameServers.packageNames.mapNotNull { (pkg, game) ->
        if (game != GameServer.Kr && game != GameServer.Jp.Original) return@mapNotNull null
        if (server != PrefsCore.GAME_SERVER_AUTO_DETECT && server != game.serialize()) return@mapNotNull null
        resolve(pkg)
    }
    return when (games.size) {
        0 -> null

        1 -> games.first()

        else -> Intent.createChooser(games.first(), null)
            .putExtra(Intent.EXTRA_INITIAL_INTENTS, games.drop(1).toTypedArray())
    }
}

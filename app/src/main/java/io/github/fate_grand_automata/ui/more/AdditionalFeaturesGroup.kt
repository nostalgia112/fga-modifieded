package io.github.fate_grand_automata.ui.more

import android.os.Build
import androidx.compose.foundation.lazy.LazyListScope
import io.github.fate_grand_automata.prefs.core.PrefsCore

fun LazyListScope.additionalFeaturesGroup(
    prefs: PrefsCore,
    preview: GameAreaPreviewManager
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        item { ScreenSharingPreference() }
    }
    item {
        GameAreaPreference(prefs, preview)
    }
}

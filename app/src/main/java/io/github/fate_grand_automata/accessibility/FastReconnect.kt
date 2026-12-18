package io.github.fate_grand_automata.accessibility

import io.github.fate_grand_automata.BuildConfig

internal fun refreshTapper(read: () -> String?, write: (String) -> Boolean): Boolean {
    val service = "${BuildConfig.APPLICATION_ID}/${TapperService::class.java.name}"
    // Never touch an unregistered service, another accessibility tool or an unknown state.
    if (read() != service) return false
    write("")
    if ((read() ?: read()) != "") return false
    if (!write(service) && read() == "") write(service)
    return read() == service
}

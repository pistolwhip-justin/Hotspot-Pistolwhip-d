package com.pistolwhip.hotspot

/** Pure readiness rules for the user-confirmed preconnect checklist. */
object PreconnectChecklistRules {
    fun shareReady(checked: List<Boolean>): Boolean = checked.size == 2 && checked.all { it }
    fun receiveReady(checked: List<Boolean>): Boolean = checked.size == 2 && checked.all { it }
}

package com.pistolwhip.hotspot

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreconnectChecklistTest {
    @Test fun shareRequiresBothConfirmations() {
        assertFalse(PreconnectChecklistRules.shareReady(listOf(false, false)))
        assertFalse(PreconnectChecklistRules.shareReady(listOf(true, false)))
        assertFalse(PreconnectChecklistRules.shareReady(listOf(false, true)))
        assertTrue(PreconnectChecklistRules.shareReady(listOf(true, true)))
    }

    @Test fun receiveRequiresBothConfirmations() {
        assertFalse(PreconnectChecklistRules.receiveReady(listOf(false, false)))
        assertFalse(PreconnectChecklistRules.receiveReady(listOf(true, false)))
        assertFalse(PreconnectChecklistRules.receiveReady(listOf(false, true)))
        assertTrue(PreconnectChecklistRules.receiveReady(listOf(true, true)))
    }

    @Test fun incompleteOrUnexpectedChecklistCannotPass() {
        assertFalse(PreconnectChecklistRules.shareReady(emptyList()))
        assertFalse(PreconnectChecklistRules.receiveReady(listOf(true)))
        assertFalse(PreconnectChecklistRules.shareReady(listOf(true, true, true)))
    }
}

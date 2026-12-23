package com.ritik.musafir.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WikiMatchTest {
    @Test fun spellingVariantsMatch() {
        assertTrue(WikiApi.titlesMatch("Hadimba Devi Temple", "Hidimba Devi Temple"))
        assertTrue(WikiApi.titlesMatch("Bhima Kali Temple", "Bhimakali Temple"))
        assertTrue(WikiApi.titlesMatch("Kedarnath", "Kedarnath Temple"))
    }

    @Test fun unrelatedPagesDoNotMatch() {
        assertFalse(WikiApi.titlesMatch("Jogini Falls", "Manali"))
        assertFalse(WikiApi.titlesMatch("Shiv Temple", "Manali"))
    }
}

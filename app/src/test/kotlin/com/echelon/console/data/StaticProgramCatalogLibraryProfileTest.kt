package com.echelon.console.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StaticProgramCatalogLibraryProfileTest {
    private val catalog = StaticProgramCatalog()

    @Test
    fun `library programs carry the same profile and intensity as their detail`() {
        val libraryEntries = catalog.listHeroPrograms().map { Triple(it.id, it.profile, it.intensity) } +
            catalog.listPrograms().map { Triple(it.id, it.profile, it.intensity) }

        assertEquals(22, libraryEntries.size)
        libraryEntries.forEach { (id, profile, intensity) ->
            val detail = requireNotNull(catalog.findProgramDetail(id))
            assertTrue("${id.value} has no library profile", profile.isNotEmpty())
            assertEquals(id.value, detail.profile, profile)
            assertEquals(id.value, detail.defaultSettings.intensity, intensity)
        }
    }
}

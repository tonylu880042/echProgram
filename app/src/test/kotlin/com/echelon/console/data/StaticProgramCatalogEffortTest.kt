package com.echelon.console.data

import com.echelon.console.domain.EffortLevel.EASY
import com.echelon.console.domain.EffortLevel.HARD
import com.echelon.console.domain.EffortLevel.MAX
import com.echelon.console.domain.EffortLevel.VERY_HARD
import com.echelon.console.domain.ProgramId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StaticProgramCatalogEffortTest {
    private val catalog = StaticProgramCatalog()

    @Test
    fun `fat burn carries the proposed effort for every segment`() {
        val profile = requireNotNull(catalog.findProgramDetail(ProgramId("FAT_BURN"))).profile

        assertEquals(
            listOf(EASY, HARD, HARD, VERY_HARD, HARD, VERY_HARD, MAX, VERY_HARD, EASY),
            profile.map { it.effort },
        )
    }

    @Test
    fun `every catalog segment declares an effort level`() {
        val ids = (catalog.listHeroPrograms().map { it.id } + catalog.listPrograms().map { it.id })
        val missing = ids.flatMap { id ->
            requireNotNull(catalog.findProgramDetail(id)).profile
                .filter { it.effort == null }
                .map { "${id.value}:${it.name}" }
        }

        assertTrue("Segments without effort: $missing", missing.isEmpty())
    }
}

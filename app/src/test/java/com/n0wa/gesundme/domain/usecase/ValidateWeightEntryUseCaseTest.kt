package com.n0wa.gesundme.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidateWeightEntryUseCaseTest {

    private val useCase = ValidateWeightEntryUseCase()

    @Test
    fun `parseWeight accepts comma and period decimals`() {
        assertEquals(81.2f, useCase.parseWeight("81.2"))
        assertEquals(81.2f, useCase.parseWeight("81,2"))
    }

    @Test
    fun `parseWeight rejects invalid values`() {
        assertNull(useCase.parseWeight("0"))
        assertNull(useCase.parseWeight("-1"))
        assertNull(useCase.parseWeight("NaN"))
        assertNull(useCase.parseWeight("Infinity"))
        assertNull(useCase.parseWeight("abc"))
    }

    @Test
    fun `invoke accepts a valid past weight entry`() {
        val now = System.currentTimeMillis()
        val result = useCase(
            weight = "70,5",
            dateMillis = now - 60_000,
            timeMillis = now - 60_000,
        )
        assertTrue(result is ValidationResult.Valid)
    }
}

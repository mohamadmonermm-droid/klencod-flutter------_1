package com.example

import com.example.ai.WeldVisualAnalyzer
import com.example.data.WeldCategory
import com.example.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeldAnalyzerUnitTest {

    @Test
    fun `vector serialize and deserialize roundtrip preserves cosine similarity`() {
        val original = FloatArray(WeldVisualAnalyzer.VECTOR_SIZE) { i -> (i + 1) / 48f }
        val serialized = WeldVisualAnalyzer.serializeVector(original)
        val restored = WeldVisualAnalyzer.deserializeVector(serialized)
        assertNotNull(restored)
        val sim = WeldVisualAnalyzer.cosineSimilarity(original, restored!!)
        assertTrue("Expected near-1.0 cosine similarity, got $sim", sim > 0.999)
    }

    @Test
    fun `invalid vector csv returns null`() {
        assertNull(WeldVisualAnalyzer.deserializeVector("1.0,2.0"))
        assertNull(WeldVisualAnalyzer.deserializeVector(""))
    }

    @Test
    fun `capacity formatting handles decimal and whole kg`() {
        assertEquals("12.5 كجم", FormatUtils.formatCapacityKg(12.5))
        assertEquals("25 كجم", FormatUtils.formatCapacityKg(25.0))
    }

    @Test
    fun `unknown category safely falls back to UNCERTAIN`() {
        assertEquals(WeldCategory.UNCERTAIN, WeldCategory.fromCode("UNKNOWN_VALUE"))
    }
}

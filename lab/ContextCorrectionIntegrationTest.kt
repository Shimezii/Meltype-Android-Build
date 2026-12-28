// SPDX-License-Identifier: GPL-3.0-or-later
package com.kazumaproject.markdownhelperkeyboard.joint_ime

import com.kazumaproject.markdownhelperkeyboard.converter.candidate.Candidate
import com.kazumaproject.markdownhelperkeyboard.converter.candidate.CANDIDATE_TYPE_CONVERSION
import com.kazumaproject.markdownhelperkeyboard.converter.candidate.CANDIDATE_TYPE_KANA_TYPO_CORRECTION
import com.kazumaproject.markdownhelperkeyboard.converter.candidate.ConversionCorrection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Controlled LM scores exercise the real pool and fusion, not model accuracy. */
class ContextCorrectionIntegrationTest {
    @Test
    fun qwertyCorrectionCompetesWithCleanReadingAndNeedsEvidence() {
        val clean = Candidate("何年", CANDIDATE_TYPE_CONVERSION, 4.toUByte(), 5000, "なんねん")
        val corrected = Candidate("何円", CANDIDATE_TYPE_KANA_TYPO_CORRECTION, 4.toUByte(),
            4600, "なんえん", correctionMask = ConversionCorrection.QWERTY_ROMAJI)
        val hypothesis = RerankCandidateInput(
            candidate = corrected, surface = corrected.string, reading = "なんえん",
            viterbiCost = 4800, typoChannelCost = 0.55f, predictedExtraChars = 0,
            isUserOrLearnedExact = false, isStandaloneUnigram = false,
            sourceBucket = CandidatePoolBucket.LAYER_B_QWERTY,
        )
        val pool = JointCandidatePoolBuilder.buildPool(
            rawInput = "なんねん",
            layerACandidates = listOf(clean),
            labQwertyVerified = listOf(hypothesis),
            hasExternalContext = true,
        )
        assertEquals(listOf("何年","何円"), pool.map { it.surface })
        assertEquals(JointCandidateFusion.EditChannel.LAYER_B_NEURAL, JointCandidateFusion.classifyChannel(pool[1]))
        // Only a decisive LM preference should promote an edited reading.
        val price = JointCandidateFusion.fuseAndRank(
            pool, floatArrayOf(-18f,-1f), hasExternalContext = true, rawInputLength = 4,
        )!!
        assertEquals("何円", price.first().input.surface)
        val age = JointCandidateFusion.fuseAndRank(
            pool, floatArrayOf(-1f,-18f), hasExternalContext = true, rawInputLength = 4,
        )!!
        assertEquals("何年", age.first().input.surface)
        assertTrue(age.any { it.input.surface == "何円" })
    }
}

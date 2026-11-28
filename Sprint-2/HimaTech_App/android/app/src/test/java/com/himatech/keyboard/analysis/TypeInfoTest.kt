package com.himatech.keyboard.analysis

import org.junit.Assert.assertEquals
import org.junit.Test

class TypeInfoTest {
    /** The 13 labels exactly as the training notebook's sorted(train_df["Type"].unique()) gives them. */
    private val modelLabels = listOf(
        "Denigration_Humiliation", "Exclusion", "Harassment", "Impersonation", "Insulting_Flaming", "Normal",
        "Personal disclosure", "Sexualization", "Threatening", "Trust_Building", "emotional_dependency",
        "meeting_escalation", "secrecy",
    )

    @Test fun everyModelLabelIsKnown() {
        for (label in modelLabels) {
            assert(TypeInfo.of(label).category != TypeInfo.UNKNOWN) { "no TypeInfo for $label" }
        }
    }

    @Test fun categoriesMatchDataset() {
        assertEquals(TypeInfo.NORMAL, TypeInfo.of("Normal").category)
        assertEquals(TypeInfo.GROOMING, TypeInfo.of("secrecy").category)
        assertEquals(TypeInfo.CYBERBULLYING, TypeInfo.of("Threatening").category)
    }

    @Test fun provisionalSeverity() {
        assertEquals(0, TypeInfo.of("Normal").severity)
        assertEquals(1, TypeInfo.of("Insulting_Flaming").severity)   // 24.24
        assertEquals(2, TypeInfo.of("Threatening").severity)         // 48.48
        assertEquals(3, TypeInfo.of("Sexualization").severity)       // 75.76
        assertEquals(3, TypeInfo.of("meeting_escalation").severity)  // 75
    }

    @Test fun weightsMatchRiskScoreWorkbook() {
        // TYPE_WEIGHTS in the RiskScore1 notebook, x100
        assertEquals(75.7576, TypeInfo.of("Sexualization").weightPercent, 1e-4)
        assertEquals(54.5455, TypeInfo.of("Harassment").weightPercent, 1e-4)
        assertEquals(24.2424, TypeInfo.of("Trust_Building").weightPercent, 1e-4)
        assertEquals(33.3333, TypeInfo.of("Personal disclosure").weightPercent, 1e-4)
    }
}

package com.aritxonly.teak.common.modal

import androidx.compose.ui.unit.dp
import com.aritxonly.teak.common.modal.sheet.sheetBottomCornerRadius
import org.junit.Assert.assertEquals
import org.junit.Test

class ModalPolicyTest {
    @Test fun attachedAndFloatingSheetsUseDifferentBottomCorners() {
        assertEquals(2.dp, sheetBottomCornerRadius(411.dp, 560.dp))
        assertEquals(2.dp, sheetBottomCornerRadius(560.dp, 560.dp))
        assertEquals(36.dp, sheetBottomCornerRadius(1200.dp, 560.dp))
    }
}
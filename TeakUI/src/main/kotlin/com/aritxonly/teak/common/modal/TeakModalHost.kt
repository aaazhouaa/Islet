package com.aritxonly.teak.common.modal

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.Scaffold

/** 全局弹层宿主：嵌套主题复用同一份 Scaffold。 */
@Composable
fun TeakModalHost(content: @Composable () -> Unit) {
    Scaffold(containerColor = Color.Transparent, contentWindowInsets = WindowInsets(0, 0, 0, 0)) {
        content()
    }
}
package com.tniany.cheese.liquid

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.tniany.cheese.LocalColorMode

@Composable
fun isInDarkTheme(): Boolean = when (LocalColorMode.current) {
    2, 5 -> true
    0, 3 -> isSystemInDarkTheme()
    else -> false
}

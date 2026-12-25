@file:JvmName("MacPlatformShim")
package androidx.compose.ui.platform

import android.content.Context
import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf

private val theOne = android.app.Activity()
val LocalContext = staticCompositionLocalOf<Context> { theOne }
val LocalView = staticCompositionLocalOf { View() }

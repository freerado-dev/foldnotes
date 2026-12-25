package com.foldnotes.app.ui

import android.graphics.Paint
import android.graphics.SkText
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Rect

internal fun Canvas.drawText(t: String, x: Float, y: Float, p: Paint) = SkText.draw(this, t, x, y, p)
internal fun Canvas.clipRect(l: Float, t: Float, r: Float, b: Float) = clipRect(Rect.makeLTRB(l, t, r, b))

package io.github.karino2.pngnote.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import io.github.karino2.pngnote.BookActivity
import kotlin.concurrent.withLock

/*
   BitmapBackendは背後で持つBitmapとそのCanvasを扱う。
*/
class BitmapBackend {
    var bitmap: Bitmap? = null
        private set
    var bmpCanvas: Canvas? = null
        private set

    fun newBitmap(width: Int, height: Int) : Pair<Bitmap, Canvas> {
        bitmap = createBitmap(width, height).apply {
            eraseColor(Color.WHITE)
        }
        bmpCanvas = Canvas(bitmap!!)
        return Pair(bitmap!!, bmpCanvas!!)
    }

    private val bmpPaint = Paint(Paint.DITHER_FLAG)

    fun setupNewBitmap(newBmp: Bitmap) {
        val (_, canvas) = newBitmap(newBmp.width, newBmp.height)
        BookActivity.bitmapLock.withLock {
            canvas.drawBitmap(newBmp, 0f, 0f, bmpPaint)
        }
    }

    fun clear() {
        bitmap?.eraseColor(Color.WHITE)
    }
}

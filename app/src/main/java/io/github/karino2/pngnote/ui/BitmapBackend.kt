package io.github.karino2.pngnote.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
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


    fun ensureBitmap(width: Int, height: Int): Pair<Bitmap, Canvas> {
        if (bitmap == null) {
            bitmap = createBitmap(width, height).apply {
                eraseColor(Color.WHITE)
            }
            bmpCanvas = Canvas(bitmap!!)
        }
        return Pair(bitmap!!, bmpCanvas!!)
    }

    fun newBitmap(width: Int, height: Int) : Pair<Bitmap, Canvas> {
        bitmap = createBitmap(width, height).apply {
            eraseColor(Color.WHITE)
        }
        bmpCanvas = Canvas(bitmap!!)
        return Pair(bitmap!!, bmpCanvas!!)
    }

    fun cleanInit(width: Int, height: Int, initialBmp: Bitmap?) {
        val (targetBmp, canvas) = ensureBitmap(width, height)
        initialBmp?.let {
            BookActivity.bitmapLock.withLock {
                canvas.drawBitmap(
                    it,
                    Rect(0, 0, it.width, it.height),
                    Rect(0, 0, targetBmp.width, targetBmp.height),
                    Paint(Paint.DITHER_FLAG)
                )
            }
        }
    }

    private val bmpPaint = Paint(Paint.DITHER_FLAG)

    fun resize(width: Int, height: Int, initialBmp: Bitmap?) {
        bitmap?.let { oldbmp ->
            val (_, bcanvas) = newBitmap(width, height)
            BookActivity.bitmapLock.withLock {
                bcanvas.drawBitmap(
                    oldbmp,
                    Rect(0, 0, oldbmp.width, oldbmp.height),
                    Rect(0, 0, width, height),
                    bmpPaint
                )
            }
        } ?: return cleanInit(width, height, initialBmp)
    }

    fun setupNewBitmap(newBmp: Bitmap) {
        ensureBitmap(newBmp.width, newBmp.height).let { (_, canvas) ->
            canvas.drawBitmap(newBmp, 0f, 0f, bmpPaint)
        }
    }

    fun clear() {
        bitmap?.eraseColor(Color.WHITE)
    }
}

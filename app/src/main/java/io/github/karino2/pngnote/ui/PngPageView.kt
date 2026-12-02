package io.github.karino2.pngnote.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.View
import io.github.karino2.pngnote.book.PageInfo


@SuppressLint("ViewConstructor")
class PngPageView(context: Context, val backend: BitmapBackend, var initialBmp: Bitmap? = null, private val background: Bitmap?, initialPageIdx:Int  = 0) : View(context) {
    private val bmpPaint = Paint(Paint.DITHER_FLAG)
    private val bmpPaintWithBG = Paint(Paint.DITHER_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)

        backend.resize(w, h, initialBmp)
        initialBmp = null
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.WHITE)
        val paint = background?.let {
            canvas.drawBitmap(it, 0f, 0f, bmpPaint)
            bmpPaintWithBG
        } ?: bmpPaint
        canvas.drawBitmap(backend.bitmap!!, 0f, 0f, paint)
    }

    fun onPageIdx(pageInfo: PageInfo) {
        invalidate()
    }
}
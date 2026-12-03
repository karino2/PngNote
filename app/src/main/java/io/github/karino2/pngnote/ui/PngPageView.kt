package io.github.karino2.pngnote.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import io.github.karino2.pngnote.book.PageInfo


@SuppressLint("ViewConstructor")
class PngPageView(context: Context, val backend: BitmapBackend, var initialBmp: Bitmap? = null, private val background: Bitmap?, initialPageIdx:Int  = 0) : View(context) {
    private val bmpPaint = Paint(Paint.DITHER_FLAG)
    private val bmpPaintWithBG = Paint(Paint.DITHER_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY) }

    var onNextPageListener: (() -> Unit)? = null
    var onPrevPageListener: (() -> Unit)? = null

    private val displayMatrix = Matrix()
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var activePointerId = MotionEvent.INVALID_POINTER_ID

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            val viewW = width.toFloat()
            if (viewW <= 0f) return false

            if (e.x < viewW / 3f) {
                onPrevPageListener?.invoke()
                return true
            } else if (e.x > viewW * 2f / 3f) {
                onNextPageListener?.invoke()
                return true
            }
            return false
        }
    })

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val scale = detector.scaleFactor
            displayMatrix.postScale(scale, scale, detector.focusX, detector.focusY)
            invalidate()
            return true
        }
    })

    init {
        initialBmp?.let {
            backend.setupNewBitmap(it)
            initialBmp = null
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        scaleDetector.onTouchEvent(event)

        val action = event.actionMasked
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                val pointerIndex = event.actionIndex
                lastTouchX = event.getX(pointerIndex)
                lastTouchY = event.getY(pointerIndex)
                activePointerId = event.getPointerId(0)
            }
            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(activePointerId)
                if (pointerIndex != -1 && !scaleDetector.isInProgress) {
                    val x = event.getX(pointerIndex)
                    val y = event.getY(pointerIndex)
                    val dx = x - lastTouchX
                    val dy = y - lastTouchY

                    displayMatrix.postTranslate(dx, dy)

                    lastTouchX = x
                    lastTouchY = y
                    invalidate()
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val pointerIndex = event.actionIndex
                val pointerId = event.getPointerId(pointerIndex)
                if (pointerId == activePointerId) {
                    val newPointerIndex = if (pointerIndex == 0) 1 else 0
                    lastTouchX = event.getX(newPointerIndex)
                    lastTouchY = event.getY(newPointerIndex)
                    activePointerId = event.getPointerId(newPointerIndex)
                }
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_UP -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
            }
        }
        return true
    }

    private var isInitialFitted = false

    private fun fitToScreen() {
        val bmp = backend.bitmap ?: return
        val viewW = width.toFloat()
        val viewH = height.toFloat()
        if (viewW <= 0f || viewH <= 0f || bmp.width <= 0 || bmp.height <= 0) return

        val scale = minOf(viewW / bmp.width, viewH / bmp.height)
        val dx = (viewW - bmp.width * scale) / 2f
        val dy = (viewH - bmp.height * scale) / 2f

        displayMatrix.reset()
        displayMatrix.postScale(scale, scale)
        displayMatrix.postTranslate(dx, dy)

        isInitialFitted = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!isInitialFitted) {
            fitToScreen()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (!isInitialFitted) {
            fitToScreen()
        }
        canvas.drawColor(Color.WHITE)
        canvas.save()
        canvas.concat(displayMatrix)

        val paint = background?.let {
            canvas.drawBitmap(it, 0f, 0f, bmpPaint)
            bmpPaintWithBG
        } ?: bmpPaint
        backend.bitmap?.let {
            canvas.drawBitmap(it, 0f, 0f, paint)
        }
        canvas.restore()
    }

    fun onPageIdx(pageInfo: PageInfo) {
        if (!isInitialFitted) {
            fitToScreen()
        }
        invalidate()
    }
}
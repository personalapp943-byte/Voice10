package com.voice10.agent

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager

object ScreenNumbersOverlay {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var overlayView: View? = null

    fun showNumbers(ctx: Context, items: List<Triple<Int, String, Pair<Float, Float>>>) {
        mainHandler.post {
            hide()
            val windowManager = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm = windowManager
            val view = object : View(ctx) {
                private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E60284C7"); style = Paint.Style.FILL }
                private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 3f }
                private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
                override fun onDraw(canvas: Canvas) {
                    super.onDraw(canvas)
                    for ((num, _, pt) in items) {
                        val x = pt.first; val y = pt.second
                        canvas.drawCircle(x, y, 28f, bgPaint)
                        canvas.drawCircle(x, y, 28f, strokePaint)
                        canvas.drawText(num.toString(), x, y - (textPaint.descent() + textPaint.ascent()) / 2f, textPaint)
                    }
                }
            }
            overlayView = view
            try { windowManager.addView(view, buildParams()) } catch (_: Exception) {}
        }
    }

    fun showGrid(ctx: Context) {
        mainHandler.post {
            hide()
            val windowManager = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm = windowManager
            val view = object : View(ctx) {
                private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC38BDF8"); style = Paint.Style.STROKE; strokeWidth = 4f }
                private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CC0F172A"); style = Paint.Style.FILL }
                private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8"); textSize = 72f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
                override fun onDraw(canvas: Canvas) {
                    super.onDraw(canvas)
                    val w = width.toFloat(); val h = height.toFloat(); val cw = w / 3f; val ch = h / 3f
                    for (i in 1..2) {
                        canvas.drawLine(i * cw, 0f, i * cw, h, linePaint)
                        canvas.drawLine(0f, i * ch, w, i * ch, linePaint)
                    }
                    var cell = 1
                    for (row in 0..2) {
                        for (col in 0..2) {
                            val cx = (col + 0.5f) * cw; val cy = (row + 0.5f) * ch
                            canvas.drawCircle(cx, cy, 56f, bgPaint)
                            canvas.drawCircle(cx, cy, 56f, linePaint)
                            canvas.drawText(cell.toString(), cx, cy - (textPaint.descent() + textPaint.ascent()) / 2f, textPaint)
                            cell++
                        }
                    }
                }
            }
            overlayView = view
            try { windowManager.addView(view, buildParams()) } catch (_: Exception) {}
        }
    }

    fun hide() {
        mainHandler.post {
            try { overlayView?.let { wm?.removeView(it) } } catch (_: Exception) {}
            overlayView = null
        }
    }

    private fun buildParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
    }
}

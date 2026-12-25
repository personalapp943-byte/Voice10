package com.voice10.agent

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.TextView

object ScreenNumbersOverlay {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var overlayView: FrameLayout? = null

    fun showNumbers(ctx: Context, items: List<Triple<Int, String, Pair<Float, Float>>>) {
        RemoteLogger.send("NUMBERS", "showNumbers items=${items.size}")
        mainHandler.post {
            hideInternal()
            val windowManager = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm = windowManager
            val root = FrameLayout(ctx)
            val dm = ctx.resources.displayMetrics
            val sizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 28f, dm).toInt()

            for ((num, _, pt) in items) {
                val badge = TextView(ctx).apply {
                    text = num.toString()
                    setTextColor(Color.WHITE)
                    textSize = 12f
                    gravity = Gravity.CENTER
                    paint.isFakeBoldText = true
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#E60284C7"))
                        setStroke(4, Color.WHITE)
                    }
                }
                val lp = FrameLayout.LayoutParams(sizePx, sizePx, Gravity.TOP or Gravity.START).apply {
                    leftMargin = (pt.first - sizePx / 2f).toInt().coerceAtLeast(0)
                    topMargin = (pt.second - sizePx / 2f).toInt().coerceAtLeast(0)
                }
                root.addView(badge, lp)
            }

            overlayView = root
            try {
                windowManager.addView(root, buildParams())
                RemoteLogger.send("OVERLAY_OK", "Numbers overlay added (${items.size})")
            } catch (e: Exception) {
                RemoteLogger.send("OVERLAY_ERR", e.toString())
            }
        }
    }

    fun showGrid(ctx: Context) {
        RemoteLogger.send("GRID", "showGrid called")
        mainHandler.post {
            hideInternal()
            val windowManager = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm = windowManager
            val root = FrameLayout(ctx)
            val grid = GridLayout(ctx).apply { rowCount = 3; columnCount = 3 }
            val dm = ctx.resources.displayMetrics
            val cSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 52f, dm).toInt()

            for (cell in 1..9) {
                val cellBox = FrameLayout(ctx).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#330F172A"))
                        setStroke(4, Color.parseColor("#CC38BDF8"))
                    }
                }
                val numView = TextView(ctx).apply {
                    text = cell.toString()
                    setTextColor(Color.parseColor("#38BDF8"))
                    textSize = 26f
                    gravity = Gravity.CENTER
                    paint.isFakeBoldText = true
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#CC0F172A"))
                        setStroke(4, Color.parseColor("#38BDF8"))
                    }
                }
                cellBox.addView(numView, FrameLayout.LayoutParams(cSize, cSize, Gravity.CENTER))
                grid.addView(cellBox, GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, 1f),
                    GridLayout.spec(GridLayout.UNDEFINED, 1f)
                ).apply { width = 0; height = 0 })
            }

            root.addView(grid, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
            overlayView = root
            try {
                windowManager.addView(root, buildParams())
                RemoteLogger.send("OVERLAY_OK", "Grid overlay added")
            } catch (e: Exception) {
                RemoteLogger.send("OVERLAY_ERR", e.toString())
            }
        }
    }

    fun hide() { mainHandler.post { hideInternal() } }

    private fun hideInternal() {
        try { overlayView?.let { wm?.removeView(it) } } catch (_: Exception) {}
        overlayView = null
    }

    private fun buildParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
    }
}

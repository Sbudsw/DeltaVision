package com.fish.deltavision

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

class OverlayView(context: Context) : View(context) {
    private val paint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
        color = Color.GREEN
        isAntiAlias = true
    }
    private var boxes = emptyList<RectF>()

    fun updateBoxes(results: FloatArray, screenW: Float, screenH: Float) {
        val list = mutableListOf<RectF>()
        var i = 0
        while (i + 4 < results.size) {
            list.add(RectF(results[i] * screenW, results[i+1] * screenH, results[i+2] * screenW, results[i+3] * screenH))
            i += 5
        }
        boxes = list
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (box in boxes) {
            canvas.drawRect(box, paint)
        }
    }
}

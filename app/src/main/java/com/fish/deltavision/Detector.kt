package com.fish.deltavision

import android.graphics.Bitmap

object Detector {
    init {
        System.loadLibrary("deltavision")
    }
    external fun detect(bitmap: Bitmap): FloatArray
}

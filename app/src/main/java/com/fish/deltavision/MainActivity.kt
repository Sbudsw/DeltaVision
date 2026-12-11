package com.fish.deltavision

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private val reqOverlay = 1001
    private val reqCapture = 1002
    private var mediaProjectionData: Intent? = null
    private var mediaProjectionCode = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val btn = Button(this).apply {
            text = "启动鲸萝绘制"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    startActivityForResult(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")), reqOverlay)
                } else {
                    requestCapture()
                }
            }
        }
        setContentView(btn)
    }

    private fun requestCapture() {
        val mgr = getSystemService(MediaProjectionManager::class.java)
        startActivityForResult(mgr.createScreenCaptureIntent(), reqCapture)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == reqOverlay && Settings.canDrawOverlays(this)) {
            requestCapture()
        } else if (requestCode == reqCapture && resultCode == RESULT_OK && data != null) {
            mediaProjectionData = data
            mediaProjectionCode = resultCode
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1003)
            } else {
                startService()
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1003) startService()
    }

    private fun startService() {
        val i = Intent(this, CaptureService::class.java).apply {
            putExtra("code", mediaProjectionCode)
            putExtra("data", mediaProjectionData)
        }
        ContextCompat.startForegroundService(this, i)
        finish()
    }
}

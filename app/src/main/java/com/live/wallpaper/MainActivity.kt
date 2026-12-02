package com.live.wallpaper

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val refreshRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.mode?.refreshRate ?: 60f
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.refreshRate
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#060914"))
            setPadding(64, 64, 64, 64)
        }

        val title = TextView(this).apply {
            text = "LIVE WALLPAPER"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Display Refresh Rate: ${refreshRate.toInt()} Hz\n120FPS GPU Shader Engine Ready"
            textSize = 15f
            setTextColor(Color.parseColor("#88AACC"))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 72)
        }

        val btnBg = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#0AA0E0"), Color.parseColor("#941FD1"))
        ).apply {
            cornerRadius = 100f
        }

        val applyButton = Button(this).apply {
            text = "APPLY LIVE WALLPAPER"
            textSize = 16f
            setTextColor(Color.WHITE)
            background = btnBg
            setPadding(72, 40, 72, 40)
            setOnClickListener {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(
                        WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(this@MainActivity, LiveWallpaperService::class.java)
                    )
                }
                startActivity(intent)
            }
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(applyButton)
        setContentView(root)
    }
}

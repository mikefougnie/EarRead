package com.earread.app

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
        }
        layout.addView(TextView(this).apply {
            text = "EarRead"
            textSize = 30f
            gravity = Gravity.CENTER
        })
        layout.addView(TextView(this).apply {
            text = "Hear incoming messages through your headphones while your music is playing."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 24)
        })
        layout.addView(Button(this).apply {
            text = "Enable notification access"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        })
        layout.addView(TextView(this).apply {
            text = "After enabling access, connect your Bluetooth earbuds or wired headphones. EarRead will read supported message notifications aloud. You can disable access at any time in Android Settings."
            textSize = 14f
            setPadding(0, 24, 0, 0)
        })
        setContentView(layout)
    }
}

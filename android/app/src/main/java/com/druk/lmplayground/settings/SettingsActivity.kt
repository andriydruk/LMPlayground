package com.druk.lmplayground.settings

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.druk.lmplayground.R

/**
 * Settings and the screens under it. An activity, so it opens and closes with
 * the system's own animation.
 */
class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.content_settings)
    }
}

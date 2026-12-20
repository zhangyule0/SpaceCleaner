package com.zyl.spacecleaner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.zyl.spacecleaner.ui.SpaceCleanerApp
import com.zyl.spacecleaner.ui.theme.SpaceCleanerTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      SpaceCleanerTheme {
        SpaceCleanerApp()
      }
    }
  }
}

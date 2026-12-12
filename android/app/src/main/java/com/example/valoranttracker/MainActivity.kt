package com.example.valoranttracker

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.example.valoranttracker.theme.ValorantTrackerTheme
import com.example.valoranttracker.ui.main.MainScreen
import com.example.valoranttracker.ui.main.SetupGuideDialog

class MainActivity : ComponentActivity() {

    private var pendingMatchIntent: Intent? = null
    private val showSetupDialog = mutableStateOf(false)

    private val prefs by lazy {
        getSharedPreferences("valo_tracker_prefs", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            ValorantTrackerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        onPinClick = { match ->
                            val scoreText = if (match.status == "upcoming") {
                                "vs"
                            } else {
                                "${match.team1Score.ifEmpty { "0" }} - ${match.team2Score.ifEmpty { "0" }}"
                            }
                            val serviceIntent = Intent(this, FloatingScoreService::class.java).apply {
                                putExtra("match_id", match.id)
                                putExtra("team1", match.team1Name)
                                putExtra("team2", match.team2Name)
                                putExtra("score", scoreText)
                                putExtra("status", match.status)
                            }
                            checkOverlayPermissionAndStart(serviceIntent)
                        },
                        onUnpinClick = {
                            stopService(Intent(this, FloatingScoreService::class.java))
                        }
                    )

                    if (showSetupDialog.value) {
                        SetupGuideDialog(
                            onDismiss = {
                                showSetupDialog.value = false
                                pendingMatchIntent = null
                            },
                            onOpenAppInfo = {
                                prefs.edit().putBoolean("restricted_guide_seen", true).apply()
                                openAppInfoSettings()
                            },
                            onOpenOverlaySettings = {
                                prefs.edit().putBoolean("restricted_guide_seen", true).apply()
                                openOverlayPermissionSettings()
                            }
                        )
                    }
                }
            }
        }
    }

    private fun checkOverlayPermissionAndStart(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            pendingMatchIntent = intent
            val guideSeen = prefs.getBoolean("restricted_guide_seen", false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !guideSeen) {
                showSetupDialog.value = true
            } else {
                openOverlayPermissionSettings()
            }
        } else {
            startFloatingService(intent)
        }
    }

    private fun openAppInfoSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }

    private fun openOverlayPermissionSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            try {
                startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(this, "Enable 'Display over other apps' in App Info.", Toast.LENGTH_LONG).show()
                openAppInfoSettings()
            }
        }
    }

    private fun startFloatingService(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        val pending = pendingMatchIntent
        if (pending != null && (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this))) {
            startFloatingService(pending)
            pendingMatchIntent = null
            showSetupDialog.value = false
        }
    }
}

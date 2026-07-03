package com.example.valoranttracker

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.valoranttracker.theme.ValorantTrackerTheme
import com.example.valoranttracker.ui.main.MainScreen
import com.example.valoranttracker.ui.main.SetupGuideDialog

class MainActivity : ComponentActivity() {

    private var pendingMatchIntent: Intent? = null

    // Shared state so the Compose UI can trigger and dismiss the setup dialog
    private val showSetupDialog = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ValorantTrackerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        onPinClick = { match ->
                            val serviceIntent = Intent(this, FloatingScoreService::class.java).apply {
                                putExtra("match_id", match.id)
                                putExtra("team1", match.team1Name)
                                putExtra("team2", match.team2Name)
                                putExtra("score", "${match.team1Score} - ${match.team2Score}")
                            }
                            checkOverlayPermissionAndStart(serviceIntent)
                        }
                    )

                    // Show setup guide dialog when permission is restricted
                    if (showSetupDialog.value) {
                        SetupGuideDialog(
                            onDismiss = { showSetupDialog.value = false },
                            onOpenSettings = {
                                // Open the app's info page where the user can find
                                // the three-dot menu to allow restricted settings
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:$packageName")
                                }
                                startActivity(intent)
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
            // On Android 13+ sideloaded apps face "Restricted Settings" — show
            // the in-app guide rather than a plain toast
            showSetupDialog.value = true
        } else {
            startFloatingService(intent)
        }
    }

    private fun startFloatingService(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 102) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this)) {
                pendingMatchIntent?.let {
                    startFloatingService(it)
                    pendingMatchIntent = null
                }
            } else {
                Toast.makeText(this, "Overlay permission denied.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // When user returns from Settings, check if overlay is now granted and start service
        if (pendingMatchIntent != null && Settings.canDrawOverlays(this)) {
            startFloatingService(pendingMatchIntent!!)
            pendingMatchIntent = null
        }
    }
}

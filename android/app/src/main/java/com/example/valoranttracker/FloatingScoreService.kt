package com.example.valoranttracker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.valoranttracker.data.MatchDetail
import com.example.valoranttracker.data.MatchParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

import android.view.animation.Animation
import android.view.animation.OvershootInterpolator
import android.view.animation.ScaleAnimation

class FloatingScoreService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private var updateJob: Job? = null
    private val client = OkHttpClient()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannelAndStartForeground()
        setupFloatingWindow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val matchId = intent?.getStringExtra("match_id")
        val team1 = intent?.getStringExtra("team1") ?: "TEAM 1"
        val team2 = intent?.getStringExtra("team2") ?: "TEAM 2"
        val score = intent?.getStringExtra("score") ?: "0 - 0"

        // Set initial data passed from the list
        floatingView.findViewById<TextView>(R.id.text_team1).text = team1
        floatingView.findViewById<TextView>(R.id.text_team2).text = team2
        floatingView.findViewById<TextView>(R.id.text_score).text = score

        if (!matchId.isNullOrEmpty()) {
            updateJob?.cancel()
            startUpdatingScore(matchId)
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannelAndStartForeground() {
        val channelId = "floating_score_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "VALORANT Floating Live Score",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows pinned Valorant match scores over other apps."
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("VALORANT Live Pin Active")
            .setContentText("Tracking live esports scores on your screen.")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(101, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(101, notification)
        }
    }

    private fun setupFloatingWindow() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        floatingView = LayoutInflater.from(this).inflate(R.layout.layout_floating_widget, null)

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 150
            y = 150
        }

        val cardRoot = floatingView.findViewById<View>(R.id.card_root)

        // Attach touch dragging logic with boundary limits for multiple resolutions
        cardRoot.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val displayMetrics = v.resources.displayMetrics
                val screenWidth = displayMetrics.widthPixels
                val screenHeight = displayMetrics.heightPixels
                val viewWidth = floatingView.width
                val viewHeight = floatingView.height

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        // Calculate target coordinate and clamp within screen dimensions
                        val targetX = initialX + (event.rawX - initialTouchX).toInt()
                        val targetY = initialY + (event.rawY - initialTouchY).toInt()

                        params.x = targetX.coerceIn(0, screenWidth - viewWidth)
                        params.y = targetY.coerceIn(0, screenHeight - viewHeight)

                        windowManager.updateViewLayout(floatingView, params)
                        return true
                    }
                }
                return false
            }
        })

        // Setup close button click with a scale-down exit animation
        val btnClose = floatingView.findViewById<View>(R.id.btn_close)
        btnClose.setOnClickListener {
            val scaleDown = ScaleAnimation(
                1f, 0f, 1f, 0f,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
            ).apply {
                duration = 200
                setAnimationListener(object : Animation.AnimationListener {
                    override fun onAnimationStart(animation: Animation?) {}
                    override fun onAnimationRepeat(animation: Animation?) {}
                    override fun onAnimationEnd(animation: Animation?) {
                        stopSelf()
                    }
                })
            }
            cardRoot.startAnimation(scaleDown)
        }

        windowManager.addView(floatingView, params)

        // Play entrance bounce/scale animation
        val scaleUp = ScaleAnimation(
            0f, 1f, 0f, 1f,
            Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        ).apply {
            duration = 300
            interpolator = OvershootInterpolator(1.2f)
        }
        cardRoot.startAnimation(scaleUp)
    }

    private fun startUpdatingScore(matchId: String) {
        updateJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    val request = Request.Builder()
                        .url("https://www.vlr.gg/$matchId/match-page")
                        .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                        .build()

                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val html = response.body?.string()
                            if (html != null) {
                                val detail = MatchParser.parseMatchDetail(html, matchId)
                                if (detail != null) {
                                    withContext(Dispatchers.Main) {
                                        updateUi(detail)
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                // Poll every 30 seconds
                delay(30000)
            }
        }
    }

    private fun updateUi(detail: MatchDetail) {
        floatingView.findViewById<TextView>(R.id.text_team1).text = detail.team1Name
        floatingView.findViewById<TextView>(R.id.text_team2).text = detail.team2Name
        floatingView.findViewById<TextView>(R.id.text_score).text = "${detail.score1} - ${detail.score2}"
    }

    override fun onDestroy() {
        super.onDestroy()
        updateJob?.cancel()
        if (::floatingView.isInitialized && ::windowManager.isInitialized) {
            windowManager.removeView(floatingView)
        }
    }
}

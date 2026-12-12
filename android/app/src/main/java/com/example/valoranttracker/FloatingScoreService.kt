package com.example.valoranttracker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.Animation
import android.view.animation.OvershootInterpolator
import android.view.animation.ScaleAnimation
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.valoranttracker.data.HttpClientProvider
import com.example.valoranttracker.data.MatchDetail
import com.example.valoranttracker.data.MatchParser
import com.example.valoranttracker.data.PinnedMatchInfo
import com.example.valoranttracker.data.PinnedMatchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlin.math.abs

class FloatingScoreService : Service() {

    companion object {
        const val ACTION_STOP = "com.example.valoranttracker.ACTION_STOP"
        private const val CHANNEL_ID = "floating_score_channel"
        private const val NOTIFICATION_ID = 101
    }

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private lateinit var layoutParams: WindowManager.LayoutParams
    private var isViewAdded = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var updateJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannelAndStartForeground()
        if (!setupFloatingWindow()) {
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val matchId = intent?.getStringExtra("match_id")
        if (!matchId.isNullOrEmpty() && isViewAdded) {
            val team1 = intent.getStringExtra("team1")?.takeIf { it.isNotBlank() } ?: "TEAM 1"
            val team2 = intent.getStringExtra("team2")?.takeIf { it.isNotBlank() } ?: "TEAM 2"
            val status = intent.getStringExtra("status") ?: "upcoming"
            val rawScore = intent.getStringExtra("score") ?: ""
            val scoreText = if (status == "upcoming" || rawScore.isBlank()) "vs" else rawScore

            applyScoreboardUi(team1, team2, scoreText, status)
            PinnedMatchState.update(
                PinnedMatchInfo(
                    matchId = matchId,
                    team1Name = team1,
                    team2Name = team2,
                    scoreText = scoreText,
                    status = status
                )
            )

            updateJob?.cancel()
            startUpdatingScore(matchId, fallbackTeam1 = team1, fallbackTeam2 = team2)
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannelAndStartForeground() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "VALORANT Floating Live Score",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows pinned Valorant match scores over other apps."
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingScoreService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("VALORANT Live Pin Active")
            .setContentText("Tracking live esports scores on your screen.")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Unpin", stopPendingIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun setupFloatingWindow(): Boolean {
        return try {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            floatingView = LayoutInflater.from(this).inflate(R.layout.layout_floating_widget, null)

            val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }

            layoutParams = WindowManager.LayoutParams(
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
            val touchSlop = ViewConfiguration.get(this).scaledTouchSlop

            cardRoot.setOnTouchListener(object : View.OnTouchListener {
                private var initialX = 0
                private var initialY = 0
                private var initialTouchX = 0f
                private var initialTouchY = 0f
                private var moved = false

                override fun onTouch(v: View, event: MotionEvent): Boolean {
                    val (screenWidth, screenHeight) = getScreenBounds()
                    val viewWidth = floatingView.width
                    val viewHeight = floatingView.height
                    val maxX = (screenWidth - viewWidth).coerceAtLeast(0)
                    val maxY = (screenHeight - viewHeight).coerceAtLeast(0)

                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            initialX = layoutParams.x
                            initialY = layoutParams.y
                            initialTouchX = event.rawX
                            initialTouchY = event.rawY
                            moved = false
                            return true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.rawX - initialTouchX
                            val dy = event.rawY - initialTouchY
                            if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                                moved = true
                            }
                            layoutParams.x = (initialX + dx.toInt()).coerceIn(0, maxX)
                            layoutParams.y = (initialY + dy.toInt()).coerceIn(0, maxY)
                            if (floatingView.isAttachedToWindow) {
                                windowManager.updateViewLayout(floatingView, layoutParams)
                            }
                            return true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!moved) {
                                v.performClick()
                            }
                            return true
                        }
                    }
                    return false
                }
            })

            val btnClose = floatingView.findViewById<View>(R.id.btn_close)
            btnClose.setOnClickListener {
                stopSelf()
            }

            windowManager.addView(floatingView, layoutParams)
            isViewAdded = true

            val scaleUp = ScaleAnimation(
                0f, 1f, 0f, 1f,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
            ).apply {
                duration = 300
                interpolator = OvershootInterpolator(1.2f)
            }
            cardRoot.startAnimation(scaleUp)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun getScreenBounds(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!isViewAdded || !::floatingView.isInitialized || !floatingView.isAttachedToWindow) return
        val (screenWidth, screenHeight) = getScreenBounds()
        val maxX = (screenWidth - floatingView.width).coerceAtLeast(0)
        val maxY = (screenHeight - floatingView.height).coerceAtLeast(0)
        layoutParams.x = layoutParams.x.coerceIn(0, maxX)
        layoutParams.y = layoutParams.y.coerceIn(0, maxY)
        windowManager.updateViewLayout(floatingView, layoutParams)
    }

    private fun startUpdatingScore(
        matchId: String,
        fallbackTeam1: String,
        fallbackTeam2: String
    ) {
        updateJob = serviceScope.launch {
            while (isActive) {
                var isCompleted = false
                try {
                    val request = Request.Builder()
                        .url("https://www.vlr.gg/$matchId/match-page")
                        .header(
                            "User-Agent",
                            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                        )
                        .build()

                    HttpClientProvider.client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            val html = response.body?.string()
                            if (html != null) {
                                val detail = MatchParser.parseMatchDetail(
                                    html = html,
                                    matchId = matchId,
                                    fallbackTeam1 = fallbackTeam1,
                                    fallbackTeam2 = fallbackTeam2
                                )
                                if (detail != null) {
                                    isCompleted = detail.status == "completed"
                                    val scoreText = if (detail.status == "upcoming") {
                                        "vs"
                                    } else {
                                        "${detail.score1} - ${detail.score2}"
                                    }
                                    PinnedMatchState.update(
                                        PinnedMatchInfo(
                                            matchId = matchId,
                                            team1Name = detail.team1Name,
                                            team2Name = detail.team2Name,
                                            scoreText = scoreText,
                                            status = detail.status
                                        )
                                    )
                                    withContext(Dispatchers.Main) {
                                        updateUi(detail, scoreText)
                                    }
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                if (isCompleted) break
                delay(30000)
            }
        }
    }

    private fun updateUi(detail: MatchDetail, scoreText: String) {
        if (!isViewAdded || !::floatingView.isInitialized) return
        applyScoreboardUi(detail.team1Name, detail.team2Name, scoreText, detail.status)
    }

    private fun applyScoreboardUi(team1: String, team2: String, scoreText: String, status: String) {
        floatingView.findViewById<TextView>(R.id.text_team1).text = team1
        floatingView.findViewById<TextView>(R.id.text_team2).text = team2

        val scoreView = floatingView.findViewById<TextView>(R.id.text_score)
        scoreView.text = scoreText
        val accentColor = when (status) {
            "live" -> Color.parseColor("#FF4655")
            "upcoming" -> Color.parseColor("#00BCD4")
            else -> Color.parseColor("#ECE8E1")
        }
        scoreView.setTextColor(accentColor)

        val dotColor = when (status) {
            "live" -> Color.parseColor("#FF4655")
            "upcoming" -> Color.parseColor("#00BCD4")
            else -> Color.parseColor("#8F9499")
        }
        val dot = floatingView.findViewById<View>(R.id.status_dot)
        dot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(dotColor)
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        updateJob?.cancel()
        serviceScope.cancel()
        PinnedMatchState.clear()
        if (isViewAdded && ::floatingView.isInitialized && ::windowManager.isInitialized) {
            isViewAdded = false
            try {
                windowManager.removeViewImmediate(floatingView)
            } catch (_: Exception) {
            }
        }
    }
}

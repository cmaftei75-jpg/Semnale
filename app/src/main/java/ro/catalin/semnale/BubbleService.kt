package ro.catalin.semnale

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class BubbleService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var root: LinearLayout
    private lateinit var head: TextView
    private lateinit var web: WebView
    private lateinit var lp: WindowManager.LayoutParams
    private var expanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onCreate() {
        super.onCreate()
        goForeground()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        buildViews()
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("bula", "Bula Semnale", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "bula")
            .setContentTitle("Semnale")
            .setContentText("Bula e pornită. Atinge ca să deschizi aplicația.")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentIntent(open)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun buildViews() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        head = TextView(this).apply {
            text = "Semnale · se încarcă"
            setTextColor(0xFFFFFFFF.toInt()); textSize = 14f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = pill(0xEE20252E.toInt())
        }
        val close = TextView(this).apply {
            text = "✕"; setTextColor(0xFFFFFFFF.toInt()); textSize = 16f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = pill(0xEE3A1010.toInt())
            setOnClickListener { stopSelf() }
        }
        bar.addView(head)
        bar.addView(close, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
        root.addView(bar)

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            setBackgroundColor(0xFF0E1116.toInt())
            addJavascriptInterface(Bridge(), "Android")
            loadUrl("file:///android_asset/index.html")
            visibility = View.GONE
        }
        root.addView(web, LinearLayout.LayoutParams(dp(330), dp(520)).apply { topMargin = dp(6) })

        lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(8); y = dp(120) }

        var sx = 0; var sy = 0; var tx = 0f; var ty = 0f
        head.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = sx + (e.rawX - tx).toInt(); lp.y = sy + (e.rawY - ty).toInt()
                    wm.updateViewLayout(root, lp); true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(e.rawX - tx) < dp(8) && abs(e.rawY - ty) < dp(8)) toggle(); true
                }
                else -> false
            }
        }
        wm.addView(root, lp)
    }

    private fun pill(color: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(20).toFloat() }

    private fun toggle() {
        expanded = !expanded
        web.visibility = if (expanded) View.VISIBLE else View.GONE
        lp.flags = if (expanded) WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        wm.updateViewLayout(root, lp)
    }

    inner class Bridge {
        @JavascriptInterface fun isBubble(): Boolean = true
        @JavascriptInterface fun startBubble() {}
        @JavascriptInterface fun onSignal(text: String, kind: String) {
            head.post {
                head.text = text
                head.background = pill(when (kind) {
                    "up" -> 0xEE00994F.toInt()
                    "dn" -> 0xEED0302A.toInt()
                    else -> 0xEE20252E.toInt()
                })
            }
        }
    }

    override fun onDestroy() {
        try { wm.removeView(root) } catch (e: Exception) {}
        web.destroy()
        super.onDestroy()
    }
}

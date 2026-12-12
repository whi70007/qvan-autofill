package com.fides.qvanautofill

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast

class FloatingWidgetService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var rootLayout: LinearLayout

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#DD1A237E"))
            setPadding(16, 16, 16, 16)
        }

        val btnAutoFill = createActionButton("⚡ 전항목 자동입력", "#00C853") {
            val service = UniversalAutoFillService.instance
            if (service != null) {
                val count = service.executeUniversalAutoFill()
                Toast.makeText(this, "${count}개 항목 자동입력 완료", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "설정 > 접근성에서 권한을 켜주세요", Toast.LENGTH_LONG).show()
            }
        }
        rootLayout.addView(btnAutoFill)

        val btnMapping = createActionButton("🔍 현재 VAN 화면 칸 매핑", "#FF8F00").apply {
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 8 }
            layoutParams = lp
        }
        btnMapping.setOnClickListener {
            CustomMappingHelper.showMappingOverlayDialog(this)
        }
        rootLayout.addView(btnMapping)

        val data = BizDataHolder.currentData

        val copyRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 8, 0, 0)
        }
        val quickItems1 = listOf(
            "사업자" to data.bizNo.replace("-", ""),
            "상호" to data.storeName,
            "대표" to data.ownerName,
            "전화" to data.phone.replace("-", ""),
            "주소" to data.address
        )
        for ((label, value) in quickItems1) {
            copyRow1.addView(createMiniCopyButton(label, value))
        }
        rootLayout.addView(copyRow1)

        val copyRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 6, 0, 0)
        }
        val quickItems2 = listOf(
            "은행" to data.bankName,
            "계좌" to data.accountNo.replace("-", ""),
            "예금주" to data.accountHolder.ifBlank { data.ownerName },
            "단말기" to data.terminalModel,
            "대리점" to data.agencyCode
        )
        for ((label, value) in quickItems2) {
            copyRow2.addView(createMiniCopyButton(label, value))
        }
        rootLayout.addView(copyRow2)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 20
            y = 250
        }

        rootLayout.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX - (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(rootLayout, params)
                        return true
                    }
                }
                return false
            }
        })

        windowManager.addView(rootLayout, params)
    }

    private fun createActionButton(title: String, bgHex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = title
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor(bgHex))
            setPadding(24, 14, 24, 14)
            setOnClickListener { onClick() }
        }
    }

    private fun createMiniCopyButton(label: String, value: String): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#3949AB"))
            setPadding(10, 6, 10, 6)
            setOnClickListener {
                UniversalAutoFillService.instance?.copyToClipboard(label, value)
                Toast.makeText(context, "[$label] 복사됨: $value", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::rootLayout.isInitialized) {
            windowManager.removeView(rootLayout)
        }
    }
}

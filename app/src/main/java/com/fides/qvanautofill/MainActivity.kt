package com.fides.qvanautofill

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.textfield.TextInputEditText
import com.google.mlkit.vision.common.InputImage

class MainActivity : AppCompatActivity() {

    private lateinit var btnPermOverlay: Button
    private lateinit var btnPermAccessibility: Button
    private lateinit var ivPreview: ImageView
    private lateinit var etPhone: TextInputEditText
    private lateinit var etBizNo: TextInputEditText
    private lateinit var etOpenDate: TextInputEditText
    private lateinit var etStoreName: TextInputEditText
    private lateinit var etOwnerName: TextInputEditText
    private lateinit var etAddress: TextInputEditText
    private lateinit var etBizType: TextInputEditText
    private lateinit var etBizItem: TextInputEditText
    private lateinit var etBankName: TextInputEditText
    private lateinit var etAccountNo: TextInputEditText
    private lateinit var etAccountHolder: TextInputEditText
    private lateinit var etTerminalModel: TextInputEditText
    private lateinit var etAgencyCode: TextInputEditText
    private lateinit var spinnerVanApps: Spinner

    private var installedVanApps: List<Pair<String, String>> = emptyList()

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            ivPreview.setImageURI(it)
            val image = InputImage.fromFilePath(this, it)
            runOcr(image)
        }
    }

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        bitmap?.let {
            ivPreview.setImageBitmap(it)
            val image = InputImage.fromBitmap(it, 0)
            runOcr(image)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        initPresetViews()
        setupListeners()
        loadInstalledVanApps()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionButtons()
    }

    private fun initViews() {
        btnPermOverlay = findViewById(R.id.btnPermOverlay)
        btnPermAccessibility = findViewById(R.id.btnPermAccessibility)
        ivPreview = findViewById(R.id.ivPreview)
        etPhone = findViewById(R.id.etPhone)
        etBizNo = findViewById(R.id.etBizNo)
        etOpenDate = findViewById(R.id.etOpenDate)
        etStoreName = findViewById(R.id.etStoreName)
        etOwnerName = findViewById(R.id.etOwnerName)
        etAddress = findViewById(R.id.etAddress)
        etBizType = findViewById(R.id.etBizType)
        etBizItem = findViewById(R.id.etBizItem)
        etBankName = findViewById(R.id.etBankName)
        etAccountNo = findViewById(R.id.etAccountNo)
        etAccountHolder = findViewById(R.id.etAccountHolder)
        etTerminalModel = findViewById(R.id.etTerminalModel)
        etAgencyCode = findViewById(R.id.etAgencyCode)
        spinnerVanApps = findViewById(R.id.spinnerVanApps)
    }

    private fun initPresetViews() {
        val saved = BizDataHolder.loadPresets(this)
        etBankName.setText(saved.bankName)
        etAccountNo.setText(saved.accountNo)
        etAccountHolder.setText(saved.accountHolder)
        etTerminalModel.setText(saved.terminalModel)
        etAgencyCode.setText(saved.agencyCode)
    }

    private fun setupListeners() {
        btnPermOverlay.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnPermAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnPickGallery).setOnClickListener {
            galleryLauncher.launch("image/*")
        }

        findViewById<Button>(R.id.btnTakePhoto).setOnClickListener {
            cameraLauncher.launch(null)
        }

        findViewById<Button>(R.id.btnSavePreset).setOnClickListener {
            BizDataHolder.savePresets(
                context = this,
                bankName = etBankName.text?.toString()?.trim() ?: "",
                accountNo = etAccountNo.text?.toString()?.trim() ?: "",
                accountHolder = etAccountHolder.text?.toString()?.trim() ?: "",
                terminalModel = etTerminalModel.text?.toString()?.trim() ?: "",
                agencyCode = etAgencyCode.text?.toString()?.trim() ?: ""
            )
            Toast.makeText(this, "계좌·단말기 기본값이 태블릿에 영구 저장되었습니다.", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnLaunchWithFloating).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "'다른 앱 위에 표시' 권한을 먼저 허용해주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            syncFormToHolder()

            stopService(Intent(this, FloatingWidgetService::class.java))
            startService(Intent(this, FloatingWidgetService::class.java))

            val selectedIdx = spinnerVanApps.selectedItemPosition
            if (selectedIdx in installedVanApps.indices) {
                val targetPkg = installedVanApps[selectedIdx].second
                if (targetPkg.isNotEmpty()) {
                    val launchIntent = packageManager.getLaunchIntentForPackage(targetPkg)
                    if (launchIntent != null) {
                        startActivity(launchIntent)
                        return@setOnClickListener
                    }
                }
            }
            Toast.makeText(this, "플로팅 버튼이 실행되었습니다. QVAN 앱을 열어주세요.", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnStopFloating).setOnClickListener {
            stopService(Intent(this, FloatingWidgetService::class.java))
            Toast.makeText(this, "플로팅 버튼이 종료되었습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun runOcr(image: InputImage) {
        Toast.makeText(this, "사업자등록증 인식 중...", Toast.LENGTH_SHORT).show()
        val phone = etPhone.text?.toString()?.trim() ?: ""

        BizLicenseParser.extract(image, phone) { info ->
            runOnUiThread {
                etBizNo.setText(info.bizNo)
                etOpenDate.setText(info.openDate)
                etStoreName.setText(info.storeName)
                etOwnerName.setText(info.ownerName)
                etAddress.setText(info.address)
                etBizType.setText(info.bizType)
                etBizItem.setText(info.bizItem)
                syncFormToHolder()
                Toast.makeText(this, "인식 완료! 내용을 확인해주세요.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun syncFormToHolder() {
        val owner = etOwnerName.text?.toString()?.trim() ?: ""
        val holder = etAccountHolder.text?.toString()?.trim() ?: ""

        BizDataHolder.currentData = BizInfo(
            bizNo = etBizNo.text?.toString()?.trim() ?: "",
            storeName = etStoreName.text?.toString()?.trim() ?: "",
            ownerName = owner,
            openDate = etOpenDate.text?.toString()?.trim() ?: "",
            address = etAddress.text?.toString()?.trim() ?: "",
            bizType = etBizType.text?.toString()?.trim() ?: "",
            bizItem = etBizItem.text?.toString()?.trim() ?: "",
            phone = etPhone.text?.toString()?.trim() ?: "",
            bankName = etBankName.text?.toString()?.trim() ?: "",
            accountNo = etAccountNo.text?.toString()?.trim() ?: "",
            accountHolder = holder.ifBlank { owner },
            terminalModel = etTerminalModel.text?.toString()?.trim() ?: "",
            agencyCode = etAgencyCode.text?.toString()?.trim() ?: ""
        )
    }

    private fun loadInstalledVanApps() {
        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, 0)

        val vanKeywords = listOf(
            "qvan", "van", "smartro", "스마트로", "kis", "nice", "나이스",
            "kicc", "이지", "ksnet", "jtnet", "kovan", "kftc", "daou", "다우", "가맹점", "단말기"
        )

        val prioritized = mutableListOf<Pair<String, String>>()
        val others = mutableListOf<Pair<String, String>>()

        for (resolveInfo in apps) {
            val pkg = resolveInfo.activityInfo.packageName
            if (pkg == packageName) continue
            val label = resolveInfo.loadLabel(pm).toString()

            val isVan = vanKeywords.any { kw ->
                label.contains(kw, ignoreCase = true) || pkg.contains(kw, ignoreCase = true)
            }
            if (isVan) {
                prioritized.add("[추천 VAN] $label" to pkg)
            } else {
                others.add(label to pkg)
            }
        }

        installedVanApps = listOf("직접 수동 전환 (플로팅만 띄우기)" to "") +
                prioritized.sortedBy { it.first } +
                others.sortedBy { it.first }

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            installedVanApps.map { it.first }
        )
        spinnerVanApps.adapter = adapter
    }

    private fun updatePermissionButtons() {
        val hasOverlay = Settings.canDrawOverlays(this)
        btnPermOverlay.text = if (hasOverlay) "다른 앱 위에 표시: 허용됨 ✅" else "다른 앱 위에 표시: 설정 필요 ⚠️"

        val hasAcc = isAccessibilityEnabled(this)
        btnPermAccessibility.text = if (hasAcc) "접근성 서비스: 허용됨 ✅" else "접근성 서비스: 설정 필요 ⚠️"
    }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_GENERIC)
        return enabledServices.any {
            it.resolveInfo.serviceInfo.packageName == context.packageName
        }
    }
}

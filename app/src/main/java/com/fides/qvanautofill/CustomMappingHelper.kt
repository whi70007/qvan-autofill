package com.fides.qvanautofill

import android.app.AlertDialog
import android.content.Context
import android.os.Build
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

object CustomMappingHelper {

    private val FIELD_OPTIONS = listOf(
        "선택 안함 (건너뛰기)" to "",
        "사업자등록번호" to "bizNo",
        "상호 (가맹점명)" to "storeName",
        "대표자 성명" to "ownerName",
        "대표자 전화번호" to "phone",
        "사업장 소재지 (주소)" to "address",
        "업태" to "bizType",
        "종목" to "bizItem",
        "개업연월일" to "openDate",
        "정산 은행명" to "bankName",
        "정산 계좌번호" to "accountNo",
        "예금주명" to "accountHolder",
        "단말기 기종(모델)" to "terminalModel",
        "대리점 코드" to "agencyCode"
    )

    fun showMappingOverlayDialog(context: Context) {
        val service = UniversalAutoFillService.instance
        if (service == null) {
            Toast.makeText(context, "접근성 서비스를 먼저 활성화해주세요.", Toast.LENGTH_SHORT).show()
            return
        }

        val scannedFields = service.scanCurrentScreenFields()
        if (scannedFields.isEmpty()) {
            Toast.makeText(context, "현재 화면에서 입력칸(EditText)을 찾지 못했습니다.", Toast.LENGTH_SHORT).show()
            return
        }

        val targetPkg = scannedFields.first().packageName
        val existingMap = MappingStorage.getProfile(context, targetPkg)

        val scrollView = ScrollView(context)
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 24, 40, 24)
        }
        scrollView.addView(container)

        val spinners = mutableListOf<Pair<String, Spinner>>()

        for (field in scannedFields) {
            val label = TextView(context).apply {
                text = "칸 #${field.index + 1} (${field.hint})"
                textSize = 14f
                setPadding(0, 12, 0, 4)
            }
            val spinner = Spinner(context).apply {
                adapter = ArrayAdapter(
                    context,
                    android.R.layout.simple_spinner_dropdown_item,
                    FIELD_OPTIONS.map { it.first }
                )
                val savedKey = existingMap[field.viewId]
                val savedIdx = FIELD_OPTIONS.indexOfFirst { it.second == savedKey }
                if (savedIdx >= 0) setSelection(savedIdx)
            }

            container.addView(label)
            container.addView(spinner)
            spinners.add(field.viewId to spinner)
        }

        val dialog = AlertDialog.Builder(context, android.R.style.Theme_Material_Light_Dialog_Alert)
            .setTitle("VAN 화면 입력칸 매핑 저장\n($targetPkg)")
            .setView(scrollView)
            .setPositiveButton("저장 후 즉시 입력") { _, _ ->
                val newMapping = mutableMapOf<String, String>()
                for ((viewId, spinner) in spinners) {
                    val selectedKey = FIELD_OPTIONS[spinner.selectedItemPosition].second
                    if (selectedKey.isNotEmpty()) {
                        newMapping[viewId] = selectedKey
                    }
                }
                MappingStorage.saveProfile(context, targetPkg, newMapping)
                val count = service.executeUniversalAutoFill()
                Toast.makeText(context, "프로필 저장 및 ${count}개 항목 입력 완료!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("취소", null)
            .create()

        dialog.window?.setType(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        )
        dialog.show()
    }
}

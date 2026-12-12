package com.fides.qvanautofill

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class UniversalAutoFillService : AccessibilityService() {

    companion object {
        var instance: UniversalAutoFillService? = null

        val KEYWORD_DICTIONARY = mapOf(
            "bizNo" to listOf("사업자번호", "사업자등록번호", "사업자 번호", "등록번호"),
            "storeName" to listOf("가맹점명", "상호", "상호명", "업체명", "법인명", "매장명"),
            "ownerName" to listOf("대표자", "대표자명", "성명", "대표자성명", "점주명"),
            "phone" to listOf("휴대폰", "전화번호", "연락처", "핸드폰", "휴대전화", "모바일", "대표번호"),
            "address" to listOf("주소", "소재지", "기본주소", "사업장주소", "도로명"),
            "bizType" to listOf("업태"),
            "bizItem" to listOf("종목", "업종"),
            "openDate" to listOf("개업일", "개업연월일", "개업일자"),
            "bankName" to listOf("은행", "은행명", "입금은행", "결제은행", "정산은행"),
            "accountNo" to listOf("계좌번호", "입금계좌", "정산계좌", "결제계좌"),
            "accountHolder" to listOf("예금주", "예금주명", "계좌주"),
            "terminalModel" to listOf("단말기", "모델명", "단말기명", "기종", "단말기모델"),
            "agencyCode" to listOf("대리점", "대리점코드", "관리점", "영업사원", "딜러코드")
        )
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        instance = null
    }

    fun executeUniversalAutoFill(): Int {
        val rootNode = rootInActiveWindow ?: return 0
        val currentPkg = rootNode.packageName?.toString() ?: "unknown"
        val dataMap = BizDataHolder.currentData.toMap()

        val allLabels = mutableListOf<AccessibilityNodeInfo>()
        val allEdits = mutableListOf<AccessibilityNodeInfo>()
        traverseNodes(rootNode, allLabels, allEdits)

        var filledCount = 0

        val savedProfile = MappingStorage.getProfile(this, currentPkg)
        if (savedProfile.isNotEmpty()) {
            allEdits.forEachIndexed { idx, edit ->
                val viewId = edit.viewIdResourceName ?: "index_$idx"
                val mappedFieldKey = savedProfile[viewId] ?: return@forEachIndexed
                val value = dataMap[mappedFieldKey] ?: return@forEachIndexed
                if (value.isNotBlank() && setTextToNode(edit, value)) {
                    filledCount++
                }
            }
            if (filledCount > 0) return filledCount
        }

        for ((fieldKey, keywords) in KEYWORD_DICTIONARY) {
            val value = dataMap[fieldKey] ?: continue
            if (value.isBlank()) continue

            val directEdit = allEdits.find { edit ->
                val hint = edit.hintText?.toString() ?: ""
                val desc = edit.contentDescription?.toString() ?: ""
                keywords.any { kw -> hint.contains(kw) || desc.contains(kw) }
            }
            if (directEdit != null && setTextToNode(directEdit, value)) {
                filledCount++
                continue
            }

            val matchedLabel = allLabels.find { label ->
                val txt = label.text?.toString()?.replace(" ", "") ?: ""
                keywords.any { kw -> txt.contains(kw) }
            }

            if (matchedLabel != null) {
                val nearestEdit = findNearestEditText(matchedLabel, allEdits)
                if (nearestEdit != null && setTextToNode(nearestEdit, value)) {
                    filledCount++
                }
            }
        }

        return filledCount
    }

    fun scanCurrentScreenFields(): List<ScannedField> {
        val rootNode = rootInActiveWindow ?: return emptyList()
        val pkgName = rootNode.packageName?.toString() ?: "unknown"
        val labels = mutableListOf<AccessibilityNodeInfo>()
        val edits = mutableListOf<AccessibilityNodeInfo>()

        traverseNodes(rootNode, labels, edits)

        return edits.mapIndexed { index, edit ->
            val rect = Rect()
            edit.getBoundsInScreen(rect)
            val nearbyLabel = findClosestLabelText(edit, labels)
            ScannedField(
                packageName = pkgName,
                index = index,
                viewId = edit.viewIdResourceName ?: "index_$index",
                hint = edit.hintText?.toString() ?: nearbyLabel,
                bounds = rect
            )
        }
    }

    private fun traverseNodes(
        node: AccessibilityNodeInfo?,
        labels: MutableList<AccessibilityNodeInfo>,
        edits: MutableList<AccessibilityNodeInfo>
    ) {
        if (node == null || !node.isVisibleToUser) return

        val className = node.className?.toString() ?: ""
        if (node.isEditable || className.contains("EditText")) {
            edits.add(node)
        } else if (!node.text.isNullOrBlank()) {
            labels.add(node)
        }

        for (i in 0 until node.childCount) {
            traverseNodes(node.getChild(i), labels, edits)
        }
    }

    private fun findNearestEditText(
        label: AccessibilityNodeInfo,
        edits: List<AccessibilityNodeInfo>
    ): AccessibilityNodeInfo? {
        val labelRect = Rect()
        label.getBoundsInScreen(labelRect)

        var bestEdit: AccessibilityNodeInfo? = null
        var minDistance = Int.MAX_VALUE

        for (edit in edits) {
            val editRect = Rect()
            edit.getBoundsInScreen(editRect)

            val isSameRowRight = (editRect.left >= labelRect.left - 20) &&
                    (Math.abs(editRect.centerY() - labelRect.centerY()) < 80)

            val isDirectlyBelow = (editRect.top >= labelRect.bottom - 10) &&
                    (editRect.top - labelRect.bottom < 180) &&
                    (Math.abs(editRect.left - labelRect.left) < 200)

            if (isSameRowRight || isDirectlyBelow) {
                val dist = Math.abs(editRect.left - labelRect.right) +
                        Math.abs(editRect.centerY() - labelRect.centerY())
                if (dist < minDistance) {
                    minDistance = dist
                    bestEdit = edit
                }
            }
        }
        return bestEdit
    }

    private fun findClosestLabelText(
        edit: AccessibilityNodeInfo,
        labels: List<AccessibilityNodeInfo>
    ): String {
        val editRect = Rect()
        edit.getBoundsInScreen(editRect)

        return labels.minByOrNull { label ->
            val r = Rect()
            label.getBoundsInScreen(r)
            Math.abs(r.centerY() - editRect.centerY()) * 2 + Math.abs(r.left - editRect.left)
        }?.text?.toString() ?: "입력칸"
    }

    private fun setTextToNode(node: AccessibilityNodeInfo, text: String): Boolean {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

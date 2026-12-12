package com.fides.qvanautofill

import android.content.Context

data class BizInfo(
    var bizNo: String = "",
    var storeName: String = "",
    var ownerName: String = "",
    var openDate: String = "",
    var address: String = "",
    var bizType: String = "",
    var bizItem: String = "",
    var phone: String = "",
    var bankName: String = "",
    var accountNo: String = "",
    var accountHolder: String = "",
    var terminalModel: String = "",
    var agencyCode: String = ""
) {
    fun toMap(): Map<String, String> = mapOf(
        "bizNo" to bizNo.replace("-", ""),
        "storeName" to storeName,
        "ownerName" to ownerName,
        "phone" to phone.replace("-", ""),
        "address" to address,
        "bizType" to bizType,
        "bizItem" to bizItem,
        "openDate" to openDate.replace(".", "").replace("-", ""),
        "bankName" to bankName,
        "accountNo" to accountNo.replace("-", ""),
        "accountHolder" to accountHolder.ifBlank { ownerName },
        "terminalModel" to terminalModel,
        "agencyCode" to agencyCode
    )
}

object BizDataHolder {
    private const val PREF_PRESET = "qvan_default_presets"
    var currentData: BizInfo = BizInfo()

    fun savePresets(
        context: Context,
        bankName: String,
        accountNo: String,
        accountHolder: String,
        terminalModel: String,
        agencyCode: String
    ) {
        val prefs = context.getSharedPreferences(PREF_PRESET, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("bankName", bankName)
            .putString("accountNo", accountNo)
            .putString("accountHolder", accountHolder)
            .putString("terminalModel", terminalModel)
            .putString("agencyCode", agencyCode)
            .apply()

        currentData.bankName = bankName
        currentData.accountNo = accountNo
        currentData.accountHolder = accountHolder
        currentData.terminalModel = terminalModel
        currentData.agencyCode = agencyCode
    }

    fun loadPresets(context: Context): BizInfo {
        val prefs = context.getSharedPreferences(PREF_PRESET, Context.MODE_PRIVATE)
        currentData.bankName = prefs.getString("bankName", "") ?: ""
        currentData.accountNo = prefs.getString("accountNo", "") ?: ""
        currentData.accountHolder = prefs.getString("accountHolder", "") ?: ""
        currentData.terminalModel = prefs.getString("terminalModel", "") ?: ""
        currentData.agencyCode = prefs.getString("agencyCode", "") ?: ""
        return currentData
    }
}

package com.fides.qvanautofill

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions

object BizLicenseParser {
    fun extract(image: InputImage, inputPhone: String, onComplete: (BizInfo) -> Unit) {
        val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())

        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val text = visionText.text
                val lines = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                val info = BizInfo(phone = inputPhone)

                val bizRegex = Regex("""(\d{3})\s*-\s*(\d{2})\s*-\s*(\d{5})""")
                bizRegex.find(text)?.let {
                    info.bizNo = "${it.groupValues[1]}-${it.groupValues[2]}-${it.groupValues[3]}"
                }

                val dateRegex = Regex("""(20\d{2}|19\d{2})\s*년\s*(\d{1,2})\s*월\s*(\d{1,2})\s*일""")
                dateRegex.find(text)?.let {
                    val y = it.groupValues[1]
                    val m = it.groupValues[2].padStart(2, '0')
                    val d = it.groupValues[3].padStart(2, '0')
                    info.openDate = "$y-$m-$d"
                }

                for (i in lines.indices) {
                    val clean = lines[i].replace(" ", "")
                    val nextLine = lines.getOrNull(i + 1) ?: ""

                    when {
                        (clean.startsWith("상호") || clean.startsWith("법인명")) && info.storeName.isEmpty() -> {
                            info.storeName = extractValue(lines[i], nextLine)
                        }
                        (clean.startsWith("성명") || clean.startsWith("대표자")) && info.ownerName.isEmpty() -> {
                            info.ownerName = extractValue(lines[i], nextLine)
                        }
                        (clean.contains("소재지") || clean.contains("사업장소재지")) && info.address.isEmpty() -> {
                            info.address = extractValue(lines[i], nextLine)
                        }
                        clean.contains("업태") && info.bizType.isEmpty() -> {
                            info.bizType = extractValue(lines[i], nextLine)
                        }
                        clean.contains("종목") && info.bizItem.isEmpty() -> {
                            info.bizItem = extractValue(lines[i], nextLine)
                        }
                    }
                }
                onComplete(info)
            }
    }

    private fun extractValue(currentLine: String, nextLine: String): String {
        val afterColon = currentLine.substringAfter(":", "").trim()
        return if (afterColon.isNotEmpty()) afterColon else nextLine
    }
}

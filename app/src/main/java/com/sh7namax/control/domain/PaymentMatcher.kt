package com.sh7namax.control.domain

import com.sh7namax.control.data.db.DepositsEntity
import java.security.MessageDigest
import kotlin.math.abs

data class ParsedPaymentInfo(
    val amount: Double?,
    val senderPhone: String?,
    val referenceCode: String?
)

data class MatchResult(
    val deposit: DepositsEntity,
    val confidence: Int,
    val reason: String
)

object PaymentMatcher {

    private val blockedPackagesOrSenders = listOf(
        "whatsapp", "messenger", "facebook", "instagram", "tiktok",
        "youtube", "telegram", "snapchat", "com.android.chrome",
        "com.google.android.youtube", "com.zhiliaoapp.musically",
        "com.facebook.katana", "com.facebook.orca", "com.instagram.android"
    )

    private val financialKeywords = listOf(
        "محفظة", "تحويل", "استلام", "رصيد", "جنيه", "egp", "جم",
        "فودافون كاش", "vodafone cash", "instapay", "انستا باي", "إنستا باي",
        "orange cash", "أورنج كاش", "etisalat cash", "اتصالات كاش",
        "we pay", "وي باي", "مرجع", "ref", "trx", "txn", "تم استلام"
    )

    fun isFinancialAlert(sourceOrPackage: String, body: String): Boolean {
        val lowerSrc = sourceOrPackage.lowercase()
        val lowerBody = body.lowercase()

        if (blockedPackagesOrSenders.any { lowerSrc.contains(it) }) {
            return false
        }
        return financialKeywords.any { lowerBody.contains(it) }
    }

    fun normalizeArabicDigits(input: String): String {
        val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idxAr = arabicDigits.indexOf(ch)
            val idxFa = persianDigits.indexOf(ch)
            when {
                idxAr >= 0 -> sb.append(('0' + idxAr))
                idxFa >= 0 -> sb.append(('0' + idxFa))
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun extractInfo(rawText: String): ParsedPaymentInfo {
        val clean = normalizeArabicDigits(rawText)

        // 1. Extract 11-digit Egyptian mobile number (010, 011, 012, 015)
        val phoneRegex = Regex("""\b(01[0125]\d{8})\b""")
        val senderPhone = phoneRegex.find(clean)?.groupValues?.get(1)

        // 2. Extract amount in EGP / جنيه / جم
        val amountPatterns = listOf(
            Regex("""(?:جنيه|ج\.م|جم|egp)\s*[:\-]?\s*(\d{1,6}(?:,\d{3})*(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE),
            Regex("""(\d{1,6}(?:,\d{3})*(?:\.\d{1,2})?)\s*(?:جنيه|ج\.م|جم|egp)""", RegexOption.IGNORE_CASE),
            Regex("""(?:مبلغ|بقيمة|تحويل|استلام)\s*[:\-]?\s*(\d{1,6}(?:,\d{3})*(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
        )

        var amount: Double? = null
        for (pattern in amountPatterns) {
            val match = pattern.find(clean)
            if (match != null) {
                val rawNum = match.groupValues[1].replace(",", "")
                val parsed = rawNum.toDoubleOrNull()
                if (parsed != null && parsed > 0.0) {
                    amount = parsed
                    break
                }
            }
        }

        // 3. Extract reference / transaction ID
        val refPatterns = listOf(
            Regex("""(?:مرجع|رقم المرجع|ref|reference|trx|txn|عملية)\s*(?:رقم|no\.?|#|:)?\s*([A-Za-z0-9\-_]{5,24})""", RegexOption.IGNORE_CASE)
        )
        var reference: String? = null
        for (pattern in refPatterns) {
            val match = pattern.find(clean)
            if (match != null) {
                val candidate = match.groupValues[1]
                // Avoid treating an 11-digit phone number as a reference code if no label preceded it
                if (!candidate.matches(Regex("""01[0125]\d{8}"""))) {
                    reference = candidate
                    break
                }
            }
        }

        return ParsedPaymentInfo(
            amount = amount,
            senderPhone = senderPhone,
            referenceCode = reference
        )
    }

    fun findBestMatch(
        parsed: ParsedPaymentInfo,
        pendingDeposits: List<DepositsEntity>
    ): MatchResult? {
        val amount = parsed.amount ?: return null
        val activePending = pendingDeposits.filter { it.status.equals("pending", ignoreCase = true) }
        if (activePending.isEmpty()) return null

        val amountMatches = activePending.filter { abs(it.paidAmount - amount) < 0.01 }
        if (amountMatches.isEmpty()) return null

        // Priority 1: Exact paid amount + matching 11-digit sender phone
        if (!parsed.senderPhone.isNullOrBlank()) {
            val exactPhoneAndAmount = amountMatches.filter {
                normalizeArabicDigits(it.senderWallet).trim() == parsed.senderPhone
            }
            if (exactPhoneAndAmount.size == 1) {
                return MatchResult(
                    deposit = exactPhoneAndAmount.first(),
                    confidence = 99,
                    reason = "تطابق المبلغ ورقم المحفظة المرسل"
                )
            }
        }

        // Priority 2: Exact paid amount when sender phone is absent, with no conflicting ambiguity
        if (parsed.senderPhone.isNullOrBlank() && amountMatches.size == 1) {
            return MatchResult(
                deposit = amountMatches.first(),
                confidence = 85,
                reason = "تطابق المبلغ بدقة بدون تعارض"
            )
        }

        return null
    }

    fun fingerprint(sourceType: String, senderOrPackage: String, rawText: String, timestamp: Long): String {
        val normalized = "${sourceType.trim()}|${senderOrPackage.trim()}|${normalizeArabicDigits(rawText).trim()}|${timestamp / 10000L}"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}

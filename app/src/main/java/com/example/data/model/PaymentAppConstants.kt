package com.example.data.model

data class PaymentAppOption(
    val id: String,
    val name: String,
    val shortName: String,
    val packageName: String? = null,
    val colorHex: String = "#1E88E5",
    val isInstalled: Boolean = false
)

typealias PaymentAppInfo = PaymentAppOption

object PaymentAppConstants {
    val options = listOf(
        PaymentAppOption("gpay", "Google Pay", "GPay", "com.google.android.apps.nbu.paisa.user", "#4285F4"),
        PaymentAppOption("phonepe", "PhonePe", "PhonePe", "com.phonepe.app", "#5F259F"),
        PaymentAppOption("paytm", "Paytm", "Paytm", "net.one97.paytm", "#00B9F5"),
        PaymentAppOption("bhim", "BHIM UPI", "BHIM", "in.org.npci.upiapp", "#005BAA"),
        PaymentAppOption("cred", "CRED", "CRED", "com.dreamplug.androidapp", "#1C1C1C"),
        PaymentAppOption("amazonpay", "Amazon Pay", "Amazon", "in.amazon.mShop.android.shopping", "#FF9900"),
        PaymentAppOption("netbanking", "Net Banking", "NetBank", null, "#0284C7"),
        PaymentAppOption("whatsapp", "WhatsApp Pay", "WhatsApp", "com.whatsapp", "#25D366"),
        PaymentAppOption("cash", "Cash", "Cash", null, "#10B981"),
        PaymentAppOption("other", "Other", "Other", null, "#64748B")
    )

    val popularApps: List<PaymentAppOption> get() = options

    fun getInstalledUpiApps(context: android.content.Context): List<PaymentAppOption> {
        val pm = context.packageManager
        return options.filter { it.packageName != null }.map { app ->
            val installed = try {
                pm.getPackageInfo(app.packageName!!, 0)
                true
            } catch (_: Exception) {
                false
            }
            app.copy(isInstalled = installed)
        }
    }

    fun getByName(name: String?): PaymentAppOption? {
        if (name.isNullOrBlank()) return null
        return options.find {
            it.name.equals(name, ignoreCase = true) ||
            it.id.equals(name, ignoreCase = true) ||
            it.shortName.equals(name, ignoreCase = true)
        }
    }
}

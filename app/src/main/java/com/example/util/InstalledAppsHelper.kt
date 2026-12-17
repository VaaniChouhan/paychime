package com.example.util

import android.content.Context
import android.content.pm.PackageManager
import com.example.data.local.AppCategory

data class DiscoverableApp(
    val packageName: String,
    val displayName: String,
    val category: AppCategory,
    val isInstalled: Boolean
)

object InstalledAppsHelper {

    private val curatedCatalog = listOf(
        DiscoverableApp("com.phonepe.app", "PhonePe", AppCategory.UPI, false),
        DiscoverableApp("com.phonepe.app.business", "PhonePe Business", AppCategory.UPI, false),
        DiscoverableApp("com.google.android.apps.nbu.paisa.user", "Google Pay", AppCategory.UPI, false),
        DiscoverableApp("com.google.android.apps.nbu.paisa.merchant", "GPay for Business", AppCategory.UPI, false),
        DiscoverableApp("net.one97.paytm", "Paytm", AppCategory.UPI, false),
        DiscoverableApp("com.paytm.business", "Paytm for Business", AppCategory.UPI, false),
        DiscoverableApp("com.bharatpe.app", "BharatPe", AppCategory.UPI, false),
        DiscoverableApp("in.org.npci.upiapp", "BHIM", AppCategory.UPI, false),
        DiscoverableApp("in.amazon.mShop.android.shopping", "Amazon Pay", AppCategory.UPI, false),
        DiscoverableApp("com.dreamplug.androidapp", "CRED", AppCategory.UPI, false),
        DiscoverableApp("money.super.payments", "super.money", AppCategory.UPI, false),
        DiscoverableApp("com.fampay.in", "FamPay", AppCategory.UPI, false),
        DiscoverableApp("com.freecharge.android", "Freecharge", AppCategory.UPI, false),
        DiscoverableApp("com.mobikwik_new", "MobiKwik", AppCategory.UPI, false),
        DiscoverableApp("com.sbi.upi", "BHIM SBI Pay", AppCategory.BANKING, false),
        DiscoverableApp("com.hdfcbank.payzapp", "PayZapp", AppCategory.BANKING, false),
        DiscoverableApp("com.icicibank.pockets", "iMobile / Pockets", AppCategory.BANKING, false),
        DiscoverableApp("com.axis.mobile", "Axis Mobile", AppCategory.BANKING, false),
        DiscoverableApp("com.whatsapp", "WhatsApp", AppCategory.MESSAGING, false),
        DiscoverableApp("com.whatsapp.w4b", "WhatsApp Business", AppCategory.MESSAGING, false),
        DiscoverableApp("com.google.android.apps.messaging", "Messages", AppCategory.MESSAGING, false),
        DiscoverableApp("com.samsung.android.messaging", "Samsung Messages", AppCategory.MESSAGING, false),
        DiscoverableApp("org.telegram.messenger", "Telegram", AppCategory.MESSAGING, false)
    )

    fun isAppInstalled(context: Context, packageName: String): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        }.getOrDefault(false)
    }

    fun getDiscoverableApps(context: Context): List<DiscoverableApp> {
        val pm = context.packageManager
        return curatedCatalog.map { app ->
            val installed = runCatching {
                pm.getPackageInfo(app.packageName, 0)
                true
            }.getOrDefault(false)
            app.copy(isInstalled = installed)
        }.sortedWith(compareByDescending<DiscoverableApp> { it.isInstalled }.thenBy { it.category }.thenBy { it.displayName })
    }

    fun resolveAppLabel(context: Context, packageName: String): String? {
        return runCatching {
            val info = context.packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
            context.packageManager.getApplicationLabel(info).toString()
        }.getOrNull()
    }
}

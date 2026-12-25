package com.kidsmod.tv.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.os.Build

data class AppEntry(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isBanner: Boolean
)

object InstalledAppsLoader {

    val EXCLUDED_PACKAGES = setOf(
        "com.android.tv.settings",
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller"
    )

    fun loadLaunchableApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val selfPackage = context.packageName
        val seen = LinkedHashMap<String, AppEntry>()

        val categories = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
        for (category in categories) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            val resolves = queryActivities(pm, intent)
            for (resolveInfo in resolves) {
                val appInfo = resolveInfo.activityInfo?.applicationInfo ?: continue
                val pkg = appInfo.packageName ?: continue
                if (pkg == selfPackage || pkg in EXCLUDED_PACKAGES || seen.containsKey(pkg)) {
                    continue
                }
                val label = runCatching {
                    resolveInfo.loadLabel(pm)?.toString()
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: pkg

                val banner = runCatching {
                    pm.getApplicationBanner(appInfo) ?: resolveInfo.activityInfo.loadBanner(pm)
                }.getOrNull()

                val icon = banner ?: runCatching {
                    pm.getApplicationIcon(appInfo)
                }.getOrNull()

                seen[pkg] = AppEntry(
                    packageName = pkg,
                    label = label,
                    icon = icon,
                    isBanner = banner != null
                )
            }
        }

        return seen.values.sortedBy { it.label.lowercase() }
    }

    fun loadAllowlistedApps(
        context: Context,
        allowlistedPackages: Set<String>
    ): List<AppEntry> {
        if (allowlistedPackages.isEmpty()) return emptyList()
        return loadLaunchableApps(context).filter { it.packageName in allowlistedPackages }
    }

    fun createLaunchIntent(context: Context, packageName: String): Intent? {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: return null
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun queryActivities(pm: PackageManager, intent: Intent): List<ResolveInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
        }.getOrDefault(emptyList())
    }
}

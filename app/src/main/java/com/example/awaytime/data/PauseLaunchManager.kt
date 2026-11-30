package com.example.awaytime.data

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.drawable.Drawable

data class PauseLaunchAppItem(
    val packageName: String,
    val appName: String,
    val isPausedEnabled: Boolean,
    val iconDrawable: Drawable? = null
)

object PauseLaunchManager {
    private const val PREFS_NAME = "awaytime_pause_launch_prefs"
    private const val KEY_PAUSED_PACKAGES = "paused_packages"
    const val PAUSE_DURATION_SECONDS = 10

    @Volatile
    private var passedPackage: String? = null
    @Volatile
    private var passGrantedAtMs: Long = 0L
    @Volatile
    private var hasEnteredPassedApp: Boolean = false

    @Volatile
    private var dismissedPackage: String? = null
    @Volatile
    private var dismissedAtMs: Long = 0L

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getPausedPackages(context: Context): Set<String> {
        return getPrefs(context).getStringSet(KEY_PAUSED_PACKAGES, emptySet())?.toSet() ?: emptySet()
    }

    fun isAppPaused(context: Context, packageName: String): Boolean {
        return getPausedPackages(context).contains(packageName)
    }

    fun hasAnyPausedApp(context: Context): Boolean {
        return getPausedPackages(context).isNotEmpty()
    }

    fun setPackagePaused(context: Context, packageName: String, enabled: Boolean) {
        val updated = getPausedPackages(context).toMutableSet()
        if (enabled) {
            updated.add(packageName)
        } else {
            updated.remove(packageName)
        }
        getPrefs(context).edit().putStringSet(KEY_PAUSED_PACKAGES, updated).apply()
        AppTimerManager.startOrUpdateMonitoring(context)
    }

    /**
     * Grants a launch pass after the 10-second pause timer completes so the target app
     * can open and be used without immediately re-triggering the pause screen.
     */
    fun grantPass(packageName: String) {
        dismissedPackage = null
        passedPackage = packageName
        passGrantedAtMs = System.currentTimeMillis()
        hasEnteredPassedApp = false
    }

    /**
     * Returns true if [packageName] currently has an active pass to stay open.
     * Clears the pass once the user switches to a different app.
     */
    fun checkAndUpdatePass(packageName: String): Boolean {
        val currentPass = passedPackage ?: return false
        if (currentPass == packageName) {
            hasEnteredPassedApp = true
            return true
        }
        // User opened another app: revoke the previous pass if they already entered it or grace elapsed
        if (hasEnteredPassedApp || System.currentTimeMillis() - passGrantedAtMs > 4000L) {
            passedPackage = null
            hasEnteredPassedApp = false
        }
        return false
    }

    /**
     * Called when the user returns to the home launcher so the next launch of the app
     * triggers the 10-second pause again.
     */
    fun onLauncherObserved() {
        passedPackage ?: return
        if (hasEnteredPassedApp || System.currentTimeMillis() - passGrantedAtMs > 4000L) {
            passedPackage = null
            hasEnteredPassedApp = false
        }
    }

    fun markDismissed(packageName: String) {
        passedPackage = null
        hasEnteredPassedApp = false
        dismissedPackage = packageName
        dismissedAtMs = System.currentTimeMillis()
    }

    fun isRecentlyDismissed(packageName: String): Boolean {
        val pkg = dismissedPackage ?: return false
        if (pkg != packageName) {
            dismissedPackage = null
            return false
        }
        val withinCooldown = System.currentTimeMillis() - dismissedAtMs < 1500L
        if (!withinCooldown) {
            dismissedPackage = null
        }
        return withinCooldown
    }

    fun clearDismissed() {
        dismissedPackage = null
    }

    fun getInstalledApps(context: Context): List<PauseLaunchAppItem> {
        val pm = context.packageManager
        val paused = getPausedPackages(context)

        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        val seen = mutableSetOf<String>()
        val result = mutableListOf<PauseLaunchAppItem>()

        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || pkg == "com.android.systemui") continue
            if (!seen.add(pkg)) continue

            val appName = try {
                info.loadLabel(pm).toString()
            } catch (e: Exception) {
                pkg
            }

            val icon = try {
                info.loadIcon(pm)
            } catch (e: Exception) {
                null
            }

            result.add(
                PauseLaunchAppItem(
                    packageName = pkg,
                    appName = appName,
                    isPausedEnabled = paused.contains(pkg),
                    iconDrawable = icon
                )
            )
        }

        return result.sortedWith(
            compareByDescending<PauseLaunchAppItem> { it.isPausedEnabled }
                .thenBy { it.appName.lowercase() }
        )
    }
}

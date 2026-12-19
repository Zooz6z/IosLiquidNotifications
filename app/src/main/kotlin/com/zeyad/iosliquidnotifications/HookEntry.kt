package com.zeyad.iosliquidnotifications

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodReplacement
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class HookEntry : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        when (lpparam.packageName) {
            "com.android.settings",
            "com.miui.notification" -> {
                NotificationStyleSettingsHook.install(lpparam)
            }
            "com.android.systemui" -> {
                Ios27SystemUiHook.install(lpparam)
            }
            ModulePrefs.PKG -> {
                try {
                    XposedHelpers.findAndHookMethod(
                        "com.zeyad.iosliquidnotifications.MainActivity",
                        lpparam.classLoader,
                        "isModuleActive",
                        XC_MethodReplacement.returnConstant(true)
                    )
                } catch (t: Throwable) {
                    XposedBridge.log("IosLiquidNotifications: self-check hook failed: ${t.message}")
                }
            }
        }
    }
}

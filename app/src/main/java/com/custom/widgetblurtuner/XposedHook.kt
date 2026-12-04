package com.custom.widgetblurtuner

import android.app.ActivityManager
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class XposedHook : IXposedHookLoadPackage {

    companion object {
        private const val PKG_MODULE = "com.custom.widgetblurtuner"
        private const val PKG_LAUNCHER = "com.sec.android.app.launcher"
        private const val PREFS_NAME = "blur_prefs"
    }

    private fun getPrefs(): XSharedPreferences {
        val prefs = XSharedPreferences(PKG_MODULE, PREFS_NAME)
        prefs.makeWorldReadable()
        prefs.reload()
        return prefs
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != PKG_LAUNCHER) return

        XposedBridge.log("WidgetBlurTuner: Hooking $PKG_LAUNCHER")
        val cl = lpparam.classLoader

        // 1. Bypass 4GB RAM limits inside One UI Home
        XposedHelpers.findAndHookMethod(
            ActivityManager::class.java,
            "isLowRamDevice",
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    param.result = false
                }
            }
        )

        XposedHelpers.findAndHookMethod(
            ActivityManager::class.java,
            "getMemoryInfo",
            ActivityManager.MemoryInfo::class.java,
            object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val outInfo = param.args[0] as? ActivityManager.MemoryInfo ?: return
                    if (outInfo.totalMem < 8_000_000_000L) {
                        outInfo.totalMem = 8_589_934_592L
                        outInfo.lowMemory = false
                    }
                }
            }
        )

        // 2. Unlock Samsung Floating Feature blur checks for launcher
        try {
            val floatingFeatureClass = XposedHelpers.findClass(
                "com.samsung.android.feature.SemFloatingFeature",
                cl
            )
            XposedHelpers.findAndHookMethod(
                floatingFeatureClass,
                "getBoolean",
                String::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        if (key.contains("BLUR", ignoreCase = true)) {
                            param.result = true
                        }
                    }
                }
            )
            XposedHelpers.findAndHookMethod(
                floatingFeatureClass,
                "getString",
                String::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        if (key.contains("BLUR_EFFECT", ignoreCase = true)) {
                            param.result = "HighEnd"
                        }
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("WidgetBlurTuner: SemFloatingFeature hook skipped: ${t.message}")
        }

        // 3. Override Blur Radius and Saturation in SemBlurInfo$Builder
        try {
            val builderClass = XposedHelpers.findClass(
                "android.view.SemBlurInfo\$Builder",
                cl
            )

            XposedHelpers.findAndHookMethod(
                builderClass,
                "setRadius",
                Int::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val prefs = getPrefs()
                        if (!prefs.getBoolean("enabled", true)) return
                        val customRadius = prefs.getInt("blur_radius", 85)
                        param.args[0] = customRadius
                    }
                }
            )

            XposedHelpers.findAndHookMethod(
                builderClass,
                "build",
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val prefs = getPrefs()
                        if (!prefs.getBoolean("enabled", true)) return

                        val builder = param.thisObject
                        val customRadius = prefs.getInt("blur_radius", 85)
                        val saturationPercent = prefs.getInt("saturation", 130)

                        XposedHelpers.callMethod(builder, "setRadius", customRadius)
                        applyCustomSaturation(cl, builder, saturationPercent)
                    }
                }
            )
        } catch (t: Throwable) {
            XposedBridge.log("WidgetBlurTuner: SemBlurInfo hook error: ${t.message}")
        }
    }

    private fun applyCustomSaturation(cl: ClassLoader, builder: Any, saturationPercent: Int) {
        try {
            val curveSaturation = (saturationPercent - 100).toFloat()
            val colorCurveClass = XposedHelpers.findClass(
                "android.view.SemBlurInfo\$ColorCurve",
                cl
            )
            val ctor = colorCurveClass.constructors.firstOrNull { it.parameterTypes.size == 6 }
            if (ctor != null) {
                val colorCurve = ctor.newInstance(
                    curveSaturation,
                    0f,
                    0f,
                    255f,
                    0f,
                    255f
                )
                XposedHelpers.callMethod(builder, "setColorCurve", colorCurve)
            }
        } catch (t: Throwable) {
            XposedBridge.log("WidgetBlurTuner: ColorCurve injection fallback: ${t.message}")
        }
    }
}

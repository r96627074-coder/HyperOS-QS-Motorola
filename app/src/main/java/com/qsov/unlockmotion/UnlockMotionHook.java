package com.qsov.unlockmotion;

import android.content.Context;
import android.view.animation.PathInterpolator;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Home content motion (open and close app) duration and curve for the One UI Home launcher.
 * Targets com.honeyspace.common.context.ContextExtensionKt.getSettingsLong / getSettingsInterpolator,
 * which ContentsAnimator.create uses for open_contents* and close_contents* settings.
 * Does not modify the launcher APK. NOT yet tested on a device.
 */
public class UnlockMotionHook implements IXposedHookLoadPackage {

    private static final String TAG = "UnlockMotion: ";
    private static final long DURATION_MS = 800L;          // spec: main drop about 800 ms
    private static boolean sLoggedDuration = false;
    private static boolean sLoggedCurve = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!"com.sec.android.app.launcher".equals(lpp.packageName)) return;
        XposedBridge.log(TAG + "loaded into launcher");
        ClassLoader cl = lpp.classLoader;
        hookDuration(cl);
        hookCurve(cl);
    }

    private void hookDuration(ClassLoader cl) {
        try {
            Class<?> ext = XposedHelpers.findClass("com.honeyspace.common.context.ContextExtensionKt", cl);
            XposedHelpers.findAndHookMethod(ext, "getSettingsLong", Context.class, String.class, long.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            String key = (String) p.args[1];
                            if ("open_contentsDuration".equals(key) || "close_contentsDuration".equals(key)) {
                                p.setResult(DURATION_MS);
                                if (!sLoggedDuration) {
                                    XposedBridge.log(TAG + "duration set to " + DURATION_MS + " ms for " + key);
                                    sLoggedDuration = true;
                                }
                            }
                        }
                    });
            XposedBridge.log(TAG + "duration hook installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "duration hook failed: " + t);
        }
    }

    private void hookCurve(ClassLoader cl) {
        try {
            Class<?> ext = XposedHelpers.findClass("com.honeyspace.common.context.ContextExtensionKt", cl);
            XposedHelpers.findAndHookMethod(ext, "getSettingsInterpolator", Context.class, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            String key = (String) p.args[1];
                            if ("open_contentsInterpolator".equals(key) || "close_contentsInterpolator".equals(key)) {
                                p.setResult(new PathInterpolator(0.4f, 0.85f, 0.4f, 1.0f));
                                if (!sLoggedCurve) {
                                    XposedBridge.log(TAG + "curve set for " + key);
                                    sLoggedCurve = true;
                                }
                            }
                        }
                    });
            XposedBridge.log(TAG + "curve hook installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "curve hook failed: " + t);
        }
    }
}

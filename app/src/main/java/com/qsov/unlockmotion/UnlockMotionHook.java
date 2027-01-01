package com.qsov.unlockmotion;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.animation.PathInterpolator;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Motion for the One UI Home launcher, without changing the launcher APK.
 *
 * Unlock drop (SystemUI -> launcher):
 *   H1.y.playUnlockAnimation(boolean, long duration, long startDelay) -> H1.w coroutine -> ValueAnimator.
 *   Duration is arg[1] (field g in H1.w, used for setDuration). Start delay is arg[2] (field h, used for setStartDelay).
 *   The curve is H1.z.g (static final PathInterpolator). It is replaced where ValueAnimator.setInterpolator receives it.
 *
 * App open and close (ContentsAnimator.create):
 *   ContextExtensionKt.getSettingsLong / getSettingsInterpolator for open_contents* and close_contents*.
 *
 * Does not modify the launcher APK. NOT yet tested on a device.
 */
public class UnlockMotionHook implements IXposedHookLoadPackage {

    private static final String TAG = "UnlockMotion: ";

    // Spec from the unlock video: main drop about 800 ms, ease-out with no overshoot.
    private static final long UNLOCK_DURATION_MS = 800L;
    private static final PathInterpolator UNLOCK_CURVE = new PathInterpolator(0.4f, 0.85f, 0.4f, 1.0f);

    // App open and close: same duration and curve as the unlock drop.
    private static final long APP_DURATION_MS = 800L;
    private static final PathInterpolator APP_CURVE = new PathInterpolator(0.4f, 0.85f, 0.4f, 1.0f);

    // Set to false to leave app open and close alone and change only the unlock drop.
    private static final boolean CHANGE_APP_MOTION = true;

    private static boolean sLoggedUnlockArgs = false;
    private static boolean sLoggedUnlockCurve = false;
    private static boolean sLoggedAppDuration = false;
    private static boolean sLoggedAppCurve = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!"com.sec.android.app.launcher".equals(lpp.packageName)) return;
        XposedBridge.log(TAG + "loaded into launcher");
        ClassLoader cl = lpp.classLoader;
        hookUnlockDuration(cl);
        hookUnlockCurve(cl);
        if (CHANGE_APP_MOTION) {
            hookAppDuration(cl);
            hookAppCurve(cl);
        }
    }

    /** Unlock drop duration: playUnlockAnimation(boolean, long duration, long startDelay). */
    private void hookUnlockDuration(ClassLoader cl) {
        try {
            Class<?> y = XposedHelpers.findClass("H1.y", cl);
            XposedHelpers.findAndHookMethod(y, "playUnlockAnimation",
                    boolean.class, long.class, long.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            if (!sLoggedUnlockArgs) {
                                XposedBridge.log(TAG + "unlock original duration=" + p.args[1] + " delay=" + p.args[2]);
                                sLoggedUnlockArgs = true;
                            }
                            p.args[1] = UNLOCK_DURATION_MS;
                        }
                    });
            XposedBridge.log(TAG + "unlock duration hook installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "unlock duration hook failed: " + t);
        }
    }

    /** Unlock drop curve: replace the stock H1.z.g interpolator wherever ValueAnimator receives it. */
    private void hookUnlockCurve(ClassLoader cl) {
        try {
            Class<?> z = XposedHelpers.findClass("H1.z", cl);
            final Object stock = XposedHelpers.getStaticObjectField(z, "g");
            XposedHelpers.findAndHookMethod(ValueAnimator.class, "setInterpolator", TimeInterpolator.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam p) {
                            if (p.args[0] == stock) {
                                p.args[0] = UNLOCK_CURVE;
                                if (!sLoggedUnlockCurve) {
                                    XposedBridge.log(TAG + "unlock curve replaced");
                                    sLoggedUnlockCurve = true;
                                }
                            }
                        }
                    });
            XposedBridge.log(TAG + "unlock curve hook installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "unlock curve hook failed: " + t);
        }
    }

    /** App open and close duration (ContentsAnimator.create). */
    private void hookAppDuration(ClassLoader cl) {
        try {
            Class<?> ext = XposedHelpers.findClass("com.honeyspace.common.context.ContextExtensionKt", cl);
            XposedHelpers.findAndHookMethod(ext, "getSettingsLong", Context.class, String.class, long.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            String key = (String) p.args[1];
                            if ("open_contentsDuration".equals(key) || "close_contentsDuration".equals(key)) {
                                p.setResult(APP_DURATION_MS);
                                if (!sLoggedAppDuration) {
                                    XposedBridge.log(TAG + "app duration set for " + key);
                                    sLoggedAppDuration = true;
                                }
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "app duration hook failed: " + t);
        }
    }

    /** App open and close curve (ContentsAnimator.create). */
    private void hookAppCurve(ClassLoader cl) {
        try {
            Class<?> ext = XposedHelpers.findClass("com.honeyspace.common.context.ContextExtensionKt", cl);
            XposedHelpers.findAndHookMethod(ext, "getSettingsInterpolator", Context.class, String.class,
                    new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            String key = (String) p.args[1];
                            if ("open_contentsInterpolator".equals(key) || "close_contentsInterpolator".equals(key)) {
                                p.setResult(APP_CURVE);
                                if (!sLoggedAppCurve) {
                                    XposedBridge.log(TAG + "app curve set for " + key);
                                    sLoggedAppCurve = true;
                                }
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "app curve hook failed: " + t);
        }
    }
}

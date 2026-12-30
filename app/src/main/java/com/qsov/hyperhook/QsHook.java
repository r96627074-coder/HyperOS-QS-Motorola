package com.qsov.hyperhook;

import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Lock screen frosted glass buttons only.
 * Targets the camera (start_button) and flashlight (end_button) in KeyguardBottomAreaView.
 * Two layers: apply after layout, and replace any background the button sets itself.
 * Class and view names were read from the uploaded SystemUI build. NOT yet tested on a device.
 */
public class QsHook implements IXposedHookLoadPackage {

    private static final String TAG = "LockFrost: ";
    private static final String SYSUI = "com.android.systemui";

    private static int sStartId = 0;
    private static int sEndId = 0;
    private static boolean sLoggedStart = false;
    private static boolean sLoggedEnd = false;
    private static boolean sLoggedMissing = false;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!SYSUI.equals(lpp.packageName)) return;
        XposedBridge.log(TAG + "loaded into System UI");
        hookLockScreenLayout(lpp.classLoader);
        hookButtonBackground(lpp.classLoader);
    }

    /** Apply the frosted background after the lock screen lays out its bottom area. */
    private void hookLockScreenLayout(ClassLoader cl) {
        try {
            Class<?> kb = XposedHelpers.findClass(
                    "com.android.systemui.statusbar.phone.KeyguardBottomAreaView", cl);
            XC_MethodHook hook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        applyToButtons((View) p.thisObject);
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "apply failed: " + t);
                    }
                }
            };
            XposedHelpers.findAndHookMethod(kb, "onFinishInflate", hook);
            XposedHelpers.findAndHookMethod(kb, "onLayout",
                    boolean.class, int.class, int.class, int.class, int.class, hook);
            XposedBridge.log(TAG + "layout hook installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "layout hook failed: " + t);
        }
    }

    /**
     * Replace the background whenever a camera or flashlight button sets one itself.
     * This stops SystemUI's own background from undoing the frosted circle.
     */
    private void hookButtonBackground(ClassLoader cl) {
        try {
            Class<?> btn = XposedHelpers.findClass(
                    "com.android.systemui.animation.view.LaunchableImageView", cl);
            XC_MethodHook replace = new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam p) {
                    try {
                        View v = (View) p.thisObject;
                        if (isFrostTarget(v)) {
                            p.args[0] = makeFrost(v.getResources());
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "replace failed: " + t);
                    }
                }
            };
            XposedHelpers.findAndHookMethod(btn, "setBackground", Drawable.class, replace);
            try {
                XposedHelpers.findAndHookMethod(btn, "setBackgroundDrawable", Drawable.class, replace);
            } catch (Throwable ignored) {
                // Not every Android build exposes this method on the view; setBackground is enough then.
            }
            XposedBridge.log(TAG + "background hook installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "background hook failed: " + t);
        }
    }

    private void applyToButtons(View root) {
        Resources res = root.getResources();
        resolveIds(res);
        if (sStartId == 0 && sEndId == 0) {
            if (!sLoggedMissing) {
                XposedBridge.log(TAG + "button ids not found in System UI resources");
                sLoggedMissing = true;
            }
            return;
        }
        applyTo(root, sStartId, "start_button");
        applyTo(root, sEndId, "end_button");
    }

    private void applyTo(View root, int id, String name) {
        if (id == 0) return;
        View v = root.findViewById(id);
        if (v == null) {
            if (!sLoggedMissing) {
                XposedBridge.log(TAG + name + " view not in this layout");
                sLoggedMissing = true;
            }
            return;
        }
        v.setBackground(makeFrost(v.getResources()));
        logOnce(name, v.getClass().getName());
    }

    private boolean isFrostTarget(View v) {
        Resources res = v.getResources();
        resolveIds(res);
        int id = v.getId();
        if (id == 0) return false;
        boolean target = (sStartId != 0 && id == sStartId) || (sEndId != 0 && id == sEndId);
        if (target) {
            logOnce(id == sStartId ? "start_button" : "end_button", v.getClass().getName());
        }
        return target;
    }

    private void resolveIds(Resources res) {
        if (sStartId == 0) sStartId = res.getIdentifier("start_button", "id", SYSUI);
        if (sEndId == 0) sEndId = res.getIdentifier("end_button", "id", SYSUI);
    }

    private void logOnce(String name, String cls) {
        if ("start_button".equals(name)) {
            if (!sLoggedStart) {
                XposedBridge.log(TAG + "start_button frosted, view=" + cls);
                sLoggedStart = true;
            }
        } else if (!sLoggedEnd) {
            XposedBridge.log(TAG + "end_button frosted, view=" + cls);
            sLoggedEnd = true;
        }
    }

    private GradientDrawable makeFrost(Resources res) {
        float density = res.getDisplayMetrics().density;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0x40FFFFFF);
        g.setStroke(Math.max(1, Math.round(1f * density)), 0x66FFFFFF);
        return g;
    }
}

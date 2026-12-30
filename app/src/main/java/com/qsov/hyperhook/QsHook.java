package com.qsov.hyperhook;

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
 * Class and view names were read from the uploaded SystemUI build. NOT yet tested on a device.
 */
public class QsHook implements IXposedHookLoadPackage {

    private static final String TAG = "LockFrost: ";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!"com.android.systemui".equals(lpp.packageName)) return;
        XposedBridge.log(TAG + "loaded into System UI");
        hookLockScreenButtons(lpp.classLoader);
    }

    private void hookLockScreenButtons(ClassLoader cl) {
        try {
            Class<?> kb = XposedHelpers.findClass(
                    "com.android.systemui.statusbar.phone.KeyguardBottomAreaView", cl);
            XC_MethodHook hook = new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        View root = (View) p.thisObject;
                        frost(root, "start_button");
                        frost(root, "end_button");
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "apply failed: " + t);
                    }
                }
            };
            XposedHelpers.findAndHookMethod(kb, "onFinishInflate", hook);
            XposedHelpers.findAndHookMethod(kb, "onLayout",
                    boolean.class, int.class, int.class, int.class, int.class, hook);
            XposedBridge.log(TAG + "lock buttons hook installed");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "hook failed: " + t);
        }
    }

    private void frost(View root, String name) {
        int id = root.getResources().getIdentifier(name, "id", "com.android.systemui");
        if (id == 0) return;
        View v = root.findViewById(id);
        if (v == null) return;
        float density = v.getResources().getDisplayMetrics().density;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0x40FFFFFF);
        g.setStroke(Math.max(1, Math.round(1f * density)), 0x66FFFFFF);
        v.setBackground(g);
    }
}

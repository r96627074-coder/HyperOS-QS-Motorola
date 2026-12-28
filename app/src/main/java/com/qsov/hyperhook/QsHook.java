package com.qsov.hyperhook;

import android.graphics.drawable.GradientDrawable;
import android.view.View;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * HyperQS: HyperOS-style Quick Settings for com.android.systemui.
 * Class and method names were read from the uploaded SystemUI build.
 * Each change is isolated: one failing change does not stop the others.
 * NOT yet tested on a device.
 */
public class QsHook implements IXposedHookLoadPackage {

    private static final String TAG = "HyperQS: ";

    // Measured from the HyperOS reference, screen width 387dp.
    private static final int COLUMNS = 4;
    private static final float CELL_MARGIN_H_DP = 7f;   // half of the 14dp tile gap
    private static final float CELL_MARGIN_V_DP = 7f;
    private static final int TOP_ROW_COLUMNS = 2;       // half-width Wi-Fi and Mobile data
    private static final float SLIDER_SCALE = 1.6f;     // placeholder, tune on the device

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!"com.android.systemui".equals(lpp.packageName)) return;
        XposedBridge.log(TAG + "loaded into System UI");

        ClassLoader cl = lpp.classLoader;
        hookTileLayoutGrid(cl);
        hookUnfixedCircles(cl);
        hookBrightnessSlider(cl);
        hookTopRow(cl);
    }

    /** Top toggles (Wi-Fi, Mobile data): two columns, so each card is half width. */
    private void hookTopRow(ClassLoader cl) {
        try {
            Class<?> qqs = XposedHelpers.findClass("com.android.systemui.qs.QuickQSPanel", cl);
            XposedHelpers.findAndHookMethod(qqs, "getOrCreateTileLayout", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object layout = p.getResult();
                        if (layout != null) {
                            XposedHelpers.callMethod(layout, "setMaxColumns", TOP_ROW_COLUMNS);
                            XposedBridge.log(TAG + "top row hook ran");
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "top row apply failed: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "top row hook failed: " + t);
        }
    }

    /** Four-column grid plus cell spacing for the unfixed (icon) tile layout. */
    private void hookTileLayoutGrid(ClassLoader cl) {
        try {
            Class<?> layout = XposedHelpers.findClass("com.android.systemui.qs.ModernUnfixedTileLayout", cl);
            XposedHelpers.findAndHookMethod(layout, "updateColumns", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    View v = (View) p.thisObject;
                    try {
                        XposedHelpers.setIntField(p.thisObject, "mColumns", COLUMNS);
                        XposedBridge.log(TAG + "grid columns set");
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "grid columns failed: " + t);
                    }
                    try {
                        float density = v.getResources().getDisplayMetrics().density;
                        XposedHelpers.setIntField(p.thisObject, "mCellMarginHorizontal",
                                Math.round(CELL_MARGIN_H_DP * density));
                        XposedHelpers.setIntField(p.thisObject, "mCellMarginVertical",
                                Math.round(CELL_MARGIN_V_DP * density));
                        XposedBridge.log(TAG + "grid spacing set");
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "grid spacing failed: " + t);
                    }
                    v.requestLayout();
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "grid hook failed: " + t);
        }
    }

    /**
     * Circular background for unfixed icon tiles. Active tiles get white, inactive tiles
     * get a dim fill, so the state is still visible. The colours are placeholders.
     */
    private void hookUnfixedCircles(ClassLoader cl) {
        try {
            Class<?> unfixed = XposedHelpers.findClass(
                    "com.android.systemui.qs.tileimpl.QSTileViewModernUnfixedImpl", cl);
            XposedHelpers.findAndHookMethod(unfixed, "handleStateChanged",
                    "com.android.systemui.plugins.qs.QSTile$State", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            try {
                                Object state = p.args[0];
                                int activeState = XposedHelpers.getIntField(state, "state");
                                boolean active = activeState == 2; // 2 = STATE_ACTIVE in QSTile
                                GradientDrawable oval = new GradientDrawable();
                                oval.setShape(GradientDrawable.OVAL);
                                oval.setColor(active ? 0xFFFFFFFF : 0x33FFFFFF);
                                ((View) p.thisObject).setBackground(oval);
                            } catch (Throwable t) {
                                XposedBridge.log(TAG + "circle apply failed: " + t);
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "circle hook failed: " + t);
        }
    }

    /** Taller brightness bar: raise mScale, then ask SystemUI to re-apply its scale. */
    private void hookBrightnessSlider(ClassLoader cl) {
        try {
            Class<?> slider = XposedHelpers.findClass(
                    "com.android.systemui.settings.brightness.BrightnessSliderView", cl);
            XposedHelpers.findAndHookMethod(slider, "onFinishInflate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        XposedHelpers.setFloatField(p.thisObject, "mScale", SLIDER_SCALE);
                        XposedBridge.log(TAG + "slider scale set");
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "slider scale failed: " + t);
                    }
                    try {
                        XposedHelpers.callMethod(p.thisObject, "applySliderScale$1");
                        XposedBridge.log(TAG + "slider re-applied");
                    } catch (Throwable t) {
                        XposedBridge.log(TAG + "slider re-apply failed: " + t);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "slider hook failed: " + t);
        }
    }
}

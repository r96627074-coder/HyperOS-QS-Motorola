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
 * Class, method and field names were read from the uploaded SystemUI build.
 * Numeric values (spacing, slider scale) are placeholders to tune on the device.
 * NOT yet tested on a device.
 */
public class QsHook implements IXposedHookLoadPackage {

    private static final String TAG = "HyperQS: ";
    private static final int COLUMNS = 4;
    // Reference: circle 67dp, column pitch 84dp, row pitch 116dp (circle plus label).
    // Circle size is set by the layout; these are kept for the record and the next pass.
    // Measured from the HyperOS reference, screen width 387dp.
    // Gap between tiles is 14dp, so each cell gets half of it on each side.
    private static final float CELL_MARGIN_H_DP = 7f;
    private static final float CELL_MARGIN_V_DP = 7f;
    private static final int TOP_ROW_COLUMNS = 2;     // half-width top toggles
    // Reference: sliders are 70dp wide, 155dp tall. Scale is still a placeholder; tune on the device.
    private static final float SLIDER_SCALE = 1.6f;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!"com.android.systemui".equals(lpp.packageName)) return;
        ClassLoader cl = lpp.classLoader;

        hookTileLayoutGrid(cl);
        hookUnfixedCircles(cl);
        hookBrightnessSlider(cl);
        hookTopRow(cl);
    }

    /**
     * Top toggles (Wi-Fi, Mobile data): QuickQSPanel builds its tile layout with setMaxColumns(4).
     * Two columns gives the half-width cards in the HyperOS reference.
     * Verified from the SystemUI bytecode: QuickQSPanel.getOrCreateTileLayout calls setMaxColumns(4).
     */
    private void hookTopRow(ClassLoader cl) {
        try {
            Class<?> qqs = XposedHelpers.findClass("com.android.systemui.qs.QuickQSPanel", cl);
            XposedHelpers.findAndHookMethod(qqs, "getOrCreateTileLayout", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    Object layout = p.getResult();
                    if (layout != null) {
                        XposedHelpers.callMethod(layout, "setMaxColumns", TOP_ROW_COLUMNS);
                    }
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "top row hook failed: " + t);
        }
    }

    /** 4-column grid and cell spacing for the unfixed (icon) tile layout. */
    private void hookTileLayoutGrid(ClassLoader cl) {
        try {
            Class<?> layout = XposedHelpers.findClass("com.android.systemui.qs.ModernUnfixedTileLayout", cl);
            XposedHelpers.findAndHookMethod(layout, "updateColumns", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    // Fields live on the TileLayout superclass; setIntField searches the hierarchy.
                    XposedHelpers.setIntField(p.thisObject, "mColumns", COLUMNS);
                    View v = (View) p.thisObject;
                    float density = v.getResources().getDisplayMetrics().density;
                    XposedHelpers.setIntField(p.thisObject, "mCellMarginHorizontal",
                            Math.round(CELL_MARGIN_H_DP * density));
                    XposedHelpers.setIntField(p.thisObject, "mCellMarginVertical",
                            Math.round(CELL_MARGIN_V_DP * density));
                    v.requestLayout();
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "grid hook failed: " + t);
        }
    }

    /** Circular background for unfixed icon tiles. Colour is a placeholder until the state colour is read. */
    private void hookUnfixedCircles(ClassLoader cl) {
        try {
            Class<?> unfixed = XposedHelpers.findClass(
                    "com.android.systemui.qs.tileimpl.QSTileViewModernUnfixedImpl", cl);
            XposedHelpers.findAndHookMethod(unfixed, "handleStateChanged",
                    "com.android.systemui.plugins.qs.QSTile$State", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam p) {
                            GradientDrawable oval = new GradientDrawable();
                            oval.setShape(GradientDrawable.OVAL);
                            oval.setColor(0xFFFFFFFF); // TODO: use getBackgroundColorForState(...)
                            ((View) p.thisObject).setBackground(oval);
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "circle hook failed: " + t);
        }
    }

    /** Taller brightness bar: raise mScale, then let SystemUI re-apply its scale. */
    private void hookBrightnessSlider(ClassLoader cl) {
        try {
            Class<?> slider = XposedHelpers.findClass(
                    "com.android.systemui.settings.brightness.BrightnessSliderView", cl);
            XposedHelpers.findAndHookMethod(slider, "onFinishInflate", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    XposedHelpers.setFloatField(p.thisObject, "mScale", SLIDER_SCALE);
                    XposedHelpers.callMethod(p.thisObject, "applySliderScale$1");
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(TAG + "slider hook failed: " + t);
        }
    }
}

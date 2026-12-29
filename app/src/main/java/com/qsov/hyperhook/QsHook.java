package com.qsov.hyperhook;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class QsHook implements IXposedHookLoadPackage {

    private static final String TAG = "HyperQS: ";
    private static final float CELL_MARGIN_DP = 7f;
    private static final float MEDIA_HEIGHT_DP = 155f;
    private static final float SLIDER_SCALE = 1.6f;
    private static final float SLIDER_WIDTH_DP = 70f;
    private static final float SLIDER_HEIGHT_DP = 155f;

    private final Map<View, View.OnLayoutChangeListener> layoutListeners = new WeakHashMap<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpp) {
        if (!"com.android.systemui".equals(lpp.packageName)) return;
        log("loaded into System UI");

        ClassLoader cl = lpp.classLoader;
        hookFixedTileBackground(cl);
        hookUnfixedTileBackground(cl);
        hookGrid(cl);
        hookTopRow(cl);
        hookMediaCard(cl);
        hookBrightnessSlider(cl);
    }

    private void hookFixedTileBackground(ClassLoader cl) {
        try {
            hookTileBackground(cl,
                    new String[]{"com.android.systemui.qs.tileimpl.QSTileViewImpl"},
                    "fixed tile");
        } catch (Throwable t) {
            log("fixed tile hook failed: " + t);
        }
    }

    private void hookUnfixedTileBackground(ClassLoader cl) {
        try {
            hookTileBackground(cl,
                    new String[]{"com.android.systemui.qs.tileimpl.QSTileViewModernUnfixedImpl"},
                    "unfixed tile");
        } catch (Throwable t) {
            log("unfixed tile hook failed: " + t);
        }
    }

    private void hookTileBackground(ClassLoader cl, String[] classNames, String label) {
        Class<?> stateClass = findClass(
                "com.android.systemui.plugins.qs.QSTile$State", cl, label + " state");
        if (stateClass == null) return;

        Class<?> tileClass = null;
        for (String name : classNames) {
            tileClass = findClass(name, cl, label);
            if (tileClass != null) break;
        }
        if (tileClass == null) return;

        Method stateChanged = findMethod(tileClass, "handleStateChanged", stateClass);
        if (stateChanged == null) {
            logCandidates(tileClass, label + " handleStateChanged lookup failed");
            return;
        }

        log("class found for " + label + ": " + tileClass.getName());
        XposedBridge.hookMethod(stateChanged, new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam p) {
                try {
                    Object state = p.args.length == 0 ? null : p.args[0];
                    Field stateField = findField(state == null ? null : state.getClass(), "state");
                    if (stateField == null) {
                        log("state field not found for " + label);
                        if (state != null) logCandidates(state.getClass(), label + " state lookup failed");
                        return;
                    }
                    boolean active = stateField.getInt(state) == 2;
                    View iconBackground = findIconBackgroundView(p.thisObject, label);
                    if (iconBackground == null) return;

                    logViewSize(label + " icon background before", iconBackground);
                    GradientDrawable circle = new GradientDrawable();
                    circle.setShape(GradientDrawable.OVAL);
                    circle.setColor(active ? 0xFFFFFFFF : 0x33FFFFFF);
                    iconBackground.setBackground(circle);
                    logViewSize(label + " icon background after", iconBackground);
                    log(label + " icon background circle applied; active=" + active);
                } catch (Throwable t) {
                    log(label + " icon background apply failed: " + t);
                }
            }
        });
        log(label + " handleStateChanged hook installed");
    }

    private View findIconBackgroundView(Object tile, String label) {
        if (tile == null) {
            log(label + " tile instance was null");
            return null;
        }
        Class<?> type = tile.getClass();
        Field bg = findField(type, "mBg");
        if (bg != null) {
            Object value = readField(bg, tile);
            if (value instanceof View) {
                log("view found for " + label + " icon background via " + bg.getName()
                        + ": " + value.getClass().getName());
                return (View) value;
            }
            log(label + " mBg exists but is not a View: "
                    + (value == null ? "null" : value.getClass().getName()));
        }

        for (String token : new String[]{"bg", "background", "icon"}) {
            for (Field field : getAllFields(type)) {
                if (!field.getName().toLowerCase(Locale.ROOT).contains(token)) continue;
                Object value = readField(field, tile);
                if (value instanceof View) {
                    log("view found for " + label + " icon background via " + field.getName()
                            + ": " + value.getClass().getName());
                    return (View) value;
                }
            }
        }
        log(label + " icon background View not found");
        logCandidates(type, label + " icon background lookup failed");
        return null;
    }

    private void hookGrid(ClassLoader cl) {
        try {
            Class<?> layoutClass = findClass(
                    "com.android.systemui.qs.ModernUnfixedTileLayout", cl, "unfixed grid");
            if (layoutClass == null) return;
            log("class found for unfixed grid: " + layoutClass.getName());
            List<Method> methods = findMethods(layoutClass, "updateColumns");
            if (methods.isEmpty()) {
                log("updateColumns not found on " + layoutClass.getName());
                logCandidates(layoutClass, "unfixed grid method lookup failed");
                return;
            }
            for (Method method : methods) {
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        try {
                            if (!(p.thisObject instanceof View)) {
                                log("unfixed grid is not a View: "
                                        + p.thisObject.getClass().getName());
                                return;
                            }
                            View view = (View) p.thisObject;
                            setIntField(view, "mColumns", 4, "unfixed grid columns");
                            float density = view.getResources().getDisplayMetrics().density;
                            int marginPx = Math.round(CELL_MARGIN_DP * density);
                            setIntField(view, "mCellMarginHorizontal", marginPx,
                                    "unfixed grid horizontal spacing");
                            setIntField(view, "mCellMarginVertical", marginPx,
                                    "unfixed grid vertical spacing");
                        } catch (Throwable t) {
                            log("unfixed grid apply failed: " + t);
                        }
                    }
                });
                log("unfixed grid hook installed: " + method.toGenericString());
            }
        } catch (Throwable t) {
            log("unfixed grid hook failed: " + t);
        }
    }

    private void hookTopRow(ClassLoader cl) {
        try {
            Class<?> panelClass = findClass(
                    "com.android.systemui.qs.QuickQSPanel", cl, "top row");
            if (panelClass == null) return;
            log("class found for top row: " + panelClass.getName());
            Method createLayout = findMethod(panelClass, "getOrCreateTileLayout");
            if (createLayout == null) {
                log("getOrCreateTileLayout not found on " + panelClass.getName());
                logCandidates(panelClass, "top row method lookup failed");
                return;
            }
            XposedBridge.hookMethod(createLayout, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        Object layout = p.getResult();
                        if (layout == null) {
                            log("top row layout result was null");
                            return;
                        }
                        Class<?> layoutClass = layout.getClass();
                        log("view found for top row layout: " + layoutClass.getName());
                        if (layout instanceof View) logViewSize("top row before", (View) layout);
                        Method setMaxColumns = findMethod(layoutClass, "setMaxColumns", int.class);
                        if (setMaxColumns == null) {
                            log("setMaxColumns(int) not found on " + layoutClass.getName());
                            logCandidates(layoutClass, "top row setMaxColumns lookup failed");
                            return;
                        }
                        setMaxColumns.invoke(layout, 2);
                        if (layout instanceof View) logViewSize("top row after", (View) layout);
                        log("top row setMaxColumns(2) applied");
                    } catch (Throwable t) {
                        log("top row apply failed: " + t);
                    }
                }
            });
            log("top row hook installed: " + createLayout.toGenericString());
        } catch (Throwable t) {
            log("top row hook failed: " + t);
        }
    }

    private void hookMediaCard(ClassLoader cl) {
        try {
            Class<?> controllerClass = findClass(
                    "com.android.systemui.media.controls.ui.controller.MediaCarouselController",
                    cl, "media card");
            if (controllerClass == null) return;
            log("class found for media card: " + controllerClass.getName());
            List<Method> methods = findMethods(controllerClass, "updateCarouselSize");
            if (methods.isEmpty()) {
                log("updateCarouselSize not found on " + controllerClass.getName());
                logCandidates(controllerClass, "media card method lookup failed");
                return;
            }
            for (Method method : methods) {
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam p) {
                        try {
                            View carousel = findCarouselView(p.thisObject);
                            if (carousel == null) return;
                            int heightPx = dpToPx(carousel, MEDIA_HEIGHT_DP);
                            applyHeightWithListener(carousel, heightPx, "media card");
                        } catch (Throwable t) {
                            log("media card apply failed: " + t);
                        }
                    }
                });
                log("media card hook installed: " + method.toGenericString());
            }
        } catch (Throwable t) {
            log("media card hook failed: " + t);
        }
    }

    private View findCarouselView(Object controller) {
        if (controller instanceof View) return (View) controller;
        if (controller == null) {
            log("media carousel controller instance was null");
            return null;
        }
        for (Field field : getAllFields(controller.getClass())) {
            if (!field.getName().toLowerCase(Locale.ROOT).contains("carousel")) continue;
            Object value = readField(field, controller);
            if (value instanceof View) {
                log("view found for media carousel via " + field.getName()
                        + ": " + value.getClass().getName());
                return (View) value;
            }
        }
        log("media carousel View not found on " + controller.getClass().getName());
        List<String> viewFields = new ArrayList<>();
        for (Field field : getAllFields(controller.getClass())) {
            if (View.class.isAssignableFrom(field.getType())) {
                viewFields.add(field.getDeclaringClass().getName() + "#" + field.getName());
            }
        }
        log("media carousel view field candidates=" + viewFields);
        logCandidates(controller.getClass(), "media carousel field lookup failed");
        return null;
    }

    private void hookBrightnessSlider(ClassLoader cl) {
        try {
            Class<?> sliderClass = findClass(
                    "com.android.systemui.settings.brightness.BrightnessSliderView",
                    cl, "brightness slider");
            if (sliderClass == null) return;
            log("class found for brightness slider: " + sliderClass.getName());
            Method finishInflate = findMethod(sliderClass, "onFinishInflate");
            if (finishInflate == null) {
                log("onFinishInflate not found on " + sliderClass.getName());
                logCandidates(sliderClass, "brightness slider method lookup failed");
                return;
            }
            XposedBridge.hookMethod(finishInflate, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam p) {
                    try {
                        if (!(p.thisObject instanceof View)) {
                            log("brightness slider instance is not a View: "
                                    + p.thisObject.getClass().getName());
                            return;
                        }
                        View slider = (View) p.thisObject;
                        setFloatField(slider, "mScale", SLIDER_SCALE, "brightness slider scale");
                        Method applyScale = findMethod(slider.getClass(), "applySliderScale$1");
                        if (applyScale == null) {
                            log("applySliderScale$1 not found on " + slider.getClass().getName());
                            logCandidates(slider.getClass(), "brightness slider scale lookup failed");
                        } else {
                            logViewSize("brightness slider before scale reapply", slider);
                            applyScale.invoke(slider);
                            logViewSize("brightness slider after scale reapply", slider);
                            log("brightness slider applySliderScale$1 invoked");
                        }
                        applyLayoutSizeWithListener(slider,
                                dpToPx(slider, SLIDER_WIDTH_DP),
                                dpToPx(slider, SLIDER_HEIGHT_DP), "brightness slider");
                    } catch (Throwable t) {
                        log("brightness slider apply failed: " + t);
                    }
                }
            });
            log("brightness slider hook installed: " + finishInflate.toGenericString());
        } catch (Throwable t) {
            log("brightness slider hook failed: " + t);
        }
    }

    private void applyHeightWithListener(View view, int heightPx, String label) {
        applyLayoutSize(view, null, heightPx, label);
        addLayoutListener(view, () -> applyLayoutSize(view, null, heightPx, label), label);
    }

    private void applyLayoutSizeWithListener(
            View view, int widthPx, int heightPx, String label) {
        applyLayoutSize(view, widthPx, heightPx, label);
        addLayoutListener(view,
                () -> applyLayoutSize(view, widthPx, heightPx, label), label);
    }

    private void addLayoutListener(View view, Runnable apply, String label) {
        synchronized (layoutListeners) {
            if (layoutListeners.containsKey(view)) {
                log(label + " layout reapply listener already installed");
                return;
            }
            View.OnLayoutChangeListener listener = (v, left, top, right, bottom,
                    oldLeft, oldTop, oldRight, oldBottom) -> {
                try {
                    logViewSize(label + " after layout", v);
                    apply.run();
                } catch (Throwable t) {
                    log(label + " layout reapply failed: " + t);
                }
            };
            layoutListeners.put(view, listener);
            view.addOnLayoutChangeListener(listener);
            log(label + " layout reapply listener installed");
        }
    }

    private void applyLayoutSize(View view, Integer widthPx, Integer heightPx, String label) {
        logViewSize(label + " before size change", view);
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params == null) {
            log(label + " layout params not found");
            logCandidates(view.getClass(), label + " layout params lookup failed");
            return;
        }
        boolean changed = false;
        if (widthPx != null && params.width != widthPx) {
            params.width = widthPx;
            changed = true;
        }
        if (heightPx != null && params.height != heightPx) {
            params.height = heightPx;
            changed = true;
        }
        if (changed) {
            view.setLayoutParams(params);
            logViewSize(label + " after size change", view);
            log(label + " layout params applied: width=" + params.width
                    + "px height=" + params.height + "px");
        } else {
            log(label + " layout params already have requested size: width="
                    + params.width + "px height=" + params.height + "px");
        }
    }

    private void setIntField(View view, String name, int value, String label) {
        logViewSize(label + " before", view);
        Field field = findField(view.getClass(), name);
        if (field == null || field.getType() != int.class) {
            log(label + " field not found or not int: " + name);
            logCandidates(view.getClass(), label + " field lookup failed");
            return;
        }
        try {
            field.setInt(view, value);
            logViewSize(label + " after", view);
            log(label + " applied: " + name + "=" + value);
        } catch (Throwable t) {
            log(label + " failed: " + t);
        }
    }

    private void setFloatField(View view, String name, float value, String label) {
        logViewSize(label + " before", view);
        Field field = findField(view.getClass(), name);
        if (field == null || field.getType() != float.class) {
            log(label + " field not found or not float: " + name);
            logCandidates(view.getClass(), label + " field lookup failed");
            return;
        }
        try {
            field.setFloat(view, value);
            logViewSize(label + " after", view);
            log(label + " applied: " + name + "=" + value);
        } catch (Throwable t) {
            log(label + " failed: " + t);
        }
    }

    private int dpToPx(View view, float dp) {
        return Math.round(dp * view.getResources().getDisplayMetrics().density);
    }

    private Class<?> findClass(String name, ClassLoader cl, String label) {
        Class<?> type = XposedHelpers.findClassIfExists(name, cl);
        if (type == null) {
            log(label + " class not found: " + name + "; candidates: [" + name
                    + "]; declared methods/fields unavailable without a class");
        }
        return type;
    }

    private Method findMethod(Class<?> type, String name, Class<?>... parameters) {
        if (type == null) return null;
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Method method = current.getDeclaredMethod(name, parameters);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                // Continue through the class hierarchy.
            } catch (Throwable t) {
                log("method lookup failed for " + current.getName() + "." + name + ": " + t);
                return null;
            }
        }
        return null;
    }

    private List<Method> findMethods(Class<?> type, String name) {
        List<Method> result = new ArrayList<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                for (Method method : current.getDeclaredMethods()) {
                    if (method.getName().equals(name)) {
                        result.add(method);
                    }
                }
            } catch (Throwable t) {
                log("declared method scan failed for " + current.getName() + ": " + t);
            }
        }
        return result;
    }

    private Field findField(Class<?> type, String name) {
        if (type == null) return null;
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // Continue through the class hierarchy.
            } catch (Throwable t) {
                log("field lookup failed for " + current.getName() + "." + name + ": " + t);
                return null;
            }
        }
        return null;
    }

    private List<Field> getAllFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                for (Field field : current.getDeclaredFields()) {
                    fields.add(field);
                }
            } catch (Throwable t) {
                log("declared field scan failed for " + current.getName() + ": " + t);
            }
        }
        return fields;
    }

    private Object readField(Field field, Object instance) {
        try {
            field.setAccessible(true);
            return field.get(instance);
        } catch (Throwable t) {
            log("field read failed for " + field.getDeclaringClass().getName()
                    + "." + field.getName() + ": " + t);
            return null;
        }
    }

    private void logCandidates(Class<?> type, String context) {
        if (type == null) return;
        String[] tokens = {"column", "scale", "height", "icon", "bg", "background"};
        List<String> methods = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                for (Method method : current.getDeclaredMethods()) {
                    if (containsToken(method.getName(), tokens)) {
                        methods.add(current.getName() + "#" + method.getName());
                    }
                }
            } catch (Throwable t) {
                log("candidate method scan failed for " + current.getName() + ": " + t);
            }
            try {
                for (Field field : current.getDeclaredFields()) {
                    if (containsToken(field.getName(), tokens)) {
                        fields.add(current.getName() + "#" + field.getName());
                    }
                }
            } catch (Throwable t) {
                log("candidate field scan failed for " + current.getName() + ": " + t);
            }
        }
        log(context + "; candidate methods=" + methods + "; candidate fields=" + fields);
    }

    private boolean containsToken(String name, String[] tokens) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String token : tokens) {
            if (lower.contains(token)) return true;
        }
        return false;
    }

    private void logViewSize(String label, View view) {
        log(label + ": view=" + view.getClass().getName()
                + " width=" + view.getWidth() + "px height=" + view.getHeight() + "px");
    }

    private void log(String message) {
        XposedBridge.log(TAG + message);
    }
}

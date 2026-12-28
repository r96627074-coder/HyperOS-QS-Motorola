# HyperQS LSPosed Hook (v2, untested)

Scope: com.android.systemui on Android 15 (SystemUI 15 / 35).
Hooks:
- ModernUnfixedTileLayout.updateColumns: 4 columns, cell spacing (placeholder values)
- QSTileViewModernUnfixedImpl.handleStateChanged: oval tile background (white placeholder)
- BrightnessSliderView.onFinishInflate: taller bar (mScale 1.6, placeholder)

Top row: half width via QuickQSPanel setMaxColumns(2) (verified in bytecode).
Not done: media card (height comes from the host measurement; target size not set).
Tune placeholders in app/src/main/java/com/qsov/hyperhook/QsHook.java.

Build with GitHub Actions (no computer needed):
1. Create a GitHub repository and upload every file in this folder.
2. Actions tab > "Build HyperQS APK" > Run workflow.
3. Download the HyperQS-debug-apk artifact, install it.
4. LSPosed: enable HyperQS Hook, scope to System UI, reboot.
Test in Magisk safe mode first.

Conflicts: do not run this with QSColorsOverlay or the HyperQS theme overlay active
at the same time unless you have checked their overlay priorities (55, 56).

v5 changes:
- Cell spacing set in dp (7dp each side = 14dp gap), converted at runtime with the device density.
- Top row: 2 columns (verified QuickQSPanel setMaxColumns).
- Still not applied: media card height (155dp target) and slider width/height (70dp x 155dp). The sizing path isn't confirmed yet.

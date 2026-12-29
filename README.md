# HyperQS LSPosed Hook

HyperQS is an LSPosed module for `com.android.systemui`. Its runtime hooks attempt to:

- Give fixed and unfixed tile icon backgrounds circular active/inactive fills.
- Set the unfixed tile grid to four columns with 7dp spacing on each side.
- Set the top-row layout to two columns.
- Keep the media carousel at 155dp high.
- Set the brightness slider scale to 1.6 and its layout size to 70dp by 155dp.

These are runtime candidates, not claims that every class, method, or field exists on every
SystemUI build. `QsHook` checks members before using them and logs missing names and matching
declared method/field candidates when the containing class is available. If the class itself
is missing, its declared members cannot be inspected.

## Reading the logs

Filter the LSPosed log viewer for `HyperQS:`. Look for `class found`, `hook installed`,
`applied`, `not found`, `candidate methods`, `candidate fields`, and `failed` messages.
Size logs report the view class and its measured width and height in px before and after
changes. A hook being installed does not guarantee its target was reached; the phone's
SystemUI logs and Quick Settings appearance are needed to confirm runtime behavior.

## Build and install

GitHub Actions workflow **Build HyperQS APK** builds the debug APK. Download the
`HyperQS-debug-apk` artifact from a successful run. Enable HyperQS in LSPosed with scope
limited to System UI, then reboot.

Test in Magisk safe mode first. If System UI crashes or the panel becomes unusable, disable
the module before normal use. Device testing is required; this repository cannot confirm
the target names or visual result for your phone.

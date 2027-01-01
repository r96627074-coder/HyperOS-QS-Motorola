# Unlock Motion (LSPosed module, untested)

Scope: com.sec.android.app.launcher (One UI Home) only.
Changes: home content open/close duration set to 800 ms, curve ease-out (PathInterpolator 0.4, 0.85, 0.4, 1.0).
Does not modify the launcher APK or its signature.

Logs: search LSPosed logs for "UnlockMotion:".
Not covered: the 45 px start offset.

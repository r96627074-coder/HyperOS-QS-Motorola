# Unlock Motion (LSPosed module, untested)

Scope: com.sec.android.app.launcher (One UI Home) only. Does not modify the launcher APK or its signature.

Unlock drop: playUnlockAnimation duration set to 800 ms (start delay unchanged); curve replaced with ease-out (0.4, 0.85, 0.4, 1.0).
App open and close: duration 800 ms and the same curve. Set CHANGE_APP_MOTION to false in UnlockMotionHook.java to turn this off.

Logs: search LSPosed logs for "UnlockMotion:".
Not covered: the 45 px start offset.

package `in`.testpress.testpress.util

import android.app.Activity
import android.app.Application
import android.os.Bundle
import `in`.testpress.util.applySystemBarColors

val activityLifecycleCallbacks = object : Application.ActivityLifecycleCallbacks {
    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        activity.applySystemBarColors(activity.window.decorView)
        DebugLogManager.log("Lifecycle", "onCreated: ${activity.javaClass.simpleName}")
    }

    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityResumed(activity: Activity) {
        DebugLogManager.log("Lifecycle", "onResumed: ${activity.javaClass.simpleName}")
        DebugLogOverlay.attach(activity)
    }
    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {
        DebugLogManager.log("Lifecycle", "onDestroyed: ${activity.javaClass.simpleName}")
    }

}
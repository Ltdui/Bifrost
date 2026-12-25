package com.aistra.hail.utils

/** Launcher appfilter entries identify an activity, or occasionally just an application. */
internal class IconPackIndex {
    private val activities = HashMap<String, String>()
    private val applications = HashMap<String, String>()
    private val firstByPackage = HashMap<String, String>()

    fun add(component: String, drawable: String) {
        val target = component.trim().removePrefix("ComponentInfo{").removeSuffix("}").trim()
        val name = drawable.trim().substringAfterLast('/')
        if (target.isEmpty() || name.isEmpty()) return
        val pkg = target.substringBefore('/')
        if (pkg.isEmpty()) return
        val activity = target.substringAfter('/', "")
        if (activity.isEmpty()) {
            applications.putIfAbsent(pkg, name)
        } else {
            activities.putIfAbsent(activityKey(pkg, activity), name)
            firstByPackage.putIfAbsent(pkg, name)
        }
    }

    fun candidates(pkg: String, launcherActivity: String?): List<String> =
        listOfNotNull(
            launcherActivity?.let { activities[activityKey(pkg, it)] },
            applications[pkg],
            firstByPackage[pkg],
        ).distinct()

    private fun activityKey(pkg: String, activity: String) =
        "$pkg/" + if (activity.startsWith('.')) pkg + activity else activity
}

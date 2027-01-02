package com.autoiajm.app.automation

import android.content.Context
import android.content.Intent

/** El intent que abre la app instalada cuyo nombre más se parece a [name], o null si no hay ninguna. */
fun findApp(context: Context, name: String): Intent? {
    val packages = context.packageManager
    return packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it to matchScore(it.loadLabel(packages), name) }
        .filter { it.second > 0 }
        .maxByOrNull { it.second }
        ?.let { packages.getLaunchIntentForPackage(it.first.activityInfo.packageName) }
}

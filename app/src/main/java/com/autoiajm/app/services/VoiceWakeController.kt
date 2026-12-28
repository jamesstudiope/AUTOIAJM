fun onToggleWakeWord(activity: Activity, enable: Boolean, onStateChange: (Boolean) -> Unit) {
    if (!enable) {
        VoiceWakeController.stop(activity)
        onStateChange(false)
        return
    }

    if (!VoiceWakeController.hasRequiredPermissions(activity)) {
        VoiceWakeController.requestPermissions(activity)
        onStateChange(false)
        return
    }

    try {
        VoiceWakeController.start(activity)
        onStateChange(true)
    } catch (_: Exception) {
        onStateChange(false)
    }
}

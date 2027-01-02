package com.goreecloud.appexplorer.engine

/** What a permission means for a person. Small ones that every app has are left out. */
object Words {
    private val known = listOf(
        "Your contacts" to listOf("READ_CONTACTS", "WRITE_CONTACTS", "GET_ACCOUNTS"),
        "Your calendar" to listOf("READ_CALENDAR", "WRITE_CALENDAR"),
        "Where you are" to listOf("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"),
        "Where you are, all the time" to listOf("ACCESS_BACKGROUND_LOCATION"),
        "The camera" to listOf("CAMERA"),
        "The microphone" to listOf("RECORD_AUDIO"),
        "Your text messages" to listOf("READ_SMS", "SEND_SMS", "RECEIVE_SMS", "RECEIVE_MMS", "RECEIVE_WAP_PUSH"),
        "Phone calls" to listOf("CALL_PHONE", "READ_PHONE_STATE", "READ_PHONE_NUMBERS", "ANSWER_PHONE_CALLS", "MANAGE_OWN_CALLS"),
        "Your list of calls" to listOf("READ_CALL_LOG", "WRITE_CALL_LOG", "PROCESS_OUTGOING_CALLS"),
        "All your files" to listOf("MANAGE_EXTERNAL_STORAGE"),
        "Your files" to listOf("READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE"),
        "Your photos and videos" to listOf("READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_MEDIA_VISUAL_USER_SELECTED"),
        "Your music" to listOf("READ_MEDIA_AUDIO"),
        "Body sensors" to listOf("BODY_SENSORS", "BODY_SENSORS_BACKGROUND"),
        "How you move" to listOf("ACTIVITY_RECOGNITION"),
        "Devices nearby" to listOf("BLUETOOTH_SCAN", "BLUETOOTH_CONNECT", "BLUETOOTH_ADVERTISE", "NEARBY_WIFI_DEVICES", "UWB_RANGING"),
        "Notifications" to listOf("POST_NOTIFICATIONS"),
        "Drawing over other apps" to listOf("SYSTEM_ALERT_WINDOW"),
        "Installing apps" to listOf("REQUEST_INSTALL_PACKAGES"),
        "Seeing all your apps" to listOf("QUERY_ALL_PACKAGES"),
        "Changing phone settings" to listOf("WRITE_SETTINGS"),
        "Exact alarms" to listOf("SCHEDULE_EXACT_ALARM", "USE_EXACT_ALARM"),
        "The internet" to listOf("INTERNET"),
    )
    private val byName = known.flatMap { (words, names) -> names.map { "android.permission.$it" to words } }.toMap()
    private val order = known.map { it.first }

    fun of(permissions: Collection<String>): List<String> = permissions.mapNotNull { byName[it] }.distinct().sortedBy(order::indexOf)

    /** What [next] can ask for and [before] could not. Nothing is hidden: unknown ones are counted. */
    fun added(before: Collection<String>, next: Collection<String>): List<String> {
        val fresh = next.toSet() - before.toSet()
        val told = of(before).toSet()
        val loud = of(fresh).map { if (it in told) "$it, in more ways" else it }
        val unknown = fresh.count { it !in byName && it.startsWith("android.permission.") && it.removePrefix("android.permission.") !in quiet }
        return if (unknown == 0) loud else loud + (if (unknown == 1) "1 more permission" else "$unknown more permissions")
    }

    /** Android gives these without asking, and they reach nothing private. */
    private val quiet = setOf(
        "ACCESS_NETWORK_STATE", "ACCESS_WIFI_STATE", "CHANGE_WIFI_STATE", "CHANGE_NETWORK_STATE", "WAKE_LOCK", "VIBRATE", "RECEIVE_BOOT_COMPLETED", "FOREGROUND_SERVICE",
        "FOREGROUND_SERVICE_DATA_SYNC", "FOREGROUND_SERVICE_MEDIA_PLAYBACK", "FOREGROUND_SERVICE_SPECIAL_USE", "USE_BIOMETRIC", "USE_FINGERPRINT", "BLUETOOTH", "BLUETOOTH_ADMIN",
        "MODIFY_AUDIO_SETTINGS", "SET_WALLPAPER", "NFC", "USE_FULL_SCREEN_INTENT", "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", "SET_ALARM", "REORDER_TASKS", "EXPAND_STATUS_BAR",
    )

    /** F-Droid's own warnings, in short sentences. */
    fun warning(id: String): String = when (id) {
        "Ads" -> "It shows ads"
        "Tracking" -> "It reports what you do"
        "NonFreeNet" -> "It needs a service that isn't open"
        "TetheredNet" -> "It works only with one fixed service"
        "NonFreeDep" -> "It needs another app that isn't open"
        "NonFreeAdd" -> "It suggests things that aren't open"
        "NonFreeAssets" -> "Some of its pictures or sounds aren't free to reuse"
        "NoSourceSince" -> "Its newest source code is no longer open"
        "KnownVuln" -> "It has a known security hole"
        "DisabledAlgorithm" -> "It is signed in an old, weak way"
        "NSFW" -> "It can show things that aren't for children"
        else -> "Its source has a warning: ${id.take(40)}"
    }
}

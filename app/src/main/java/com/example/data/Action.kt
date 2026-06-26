package com.example.data

import com.squareup.moshi.JsonClass

enum class ActionType {
    SHOW_NOTIFICATION,
    TEXT_TO_SPEECH,
    SET_VOLUME,
    TOGGLE_FLASHLIGHT,
    LAUNCH_APP,
    OPEN_URL,
    DELAY,
    VIBRATE,
    COPY_TO_CLIPBOARD,
    MAKE_PHONE_CALL,
    SEND_SMS_MESSAGE,
    OPEN_WIFI_SETTINGS,
    OPEN_BLUETOOTH_SETTINGS,
    LAUNCH_CAMERA,
    TOGGLE_DARK_MODE,
    SET_RINGER_MODE,
    PLAY_RINGTONE,
    TOGGLE_AIRPLANE_MODE,
    SHARE_TEXT,
    SHOW_TOAST,
    SET_BRIGHTNESS,
    SPEAK_TIME,
    GET_GPS_LOCATION,
    SET_WIFI,
    SET_BLUETOOTH,
    DISCREET_AUDIO_MEMO,
    CAMERA_CAPTURE,
    SPEAK_CLIPBOARD,
    SPEAK_SMART_GREETING,
    WAIT_FOR_SHAKE,
    WAIT_UNTIL_IDLE,
    CHECK_LIGHT_LEVEL,
    CHECK_PROXIMITY
}

@JsonClass(generateAdapter = true)
data class Action(
    val type: ActionType,
    val paramString: String = "",
    val paramInt: Int = 0
)

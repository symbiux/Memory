package com.symbiux.memory.data.settings

// Four selectable Memory icon styles matching 30-App-icon-options mockup.
enum class AppIconOption(
    val storageKey: String,
    val title: String,
    val isDefault: Boolean = false
) {
    LETTER_M("letter_m", "A. Letter M"),
    PHOTO_STACK("photo_stack", "B. Photo stack", isDefault = true),
    PRIVATE_LENS("private_lens", "C. Private lens"),
    RIBBON_M("ribbon_m", "D. Ribbon M");

    companion object {
        fun fromKey(key: String?): AppIconOption =
            entries.firstOrNull { it.storageKey == key } ?: PHOTO_STACK
    }
}

package com.looker.droidify.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.looker.droidify.R

/**
 * Groups of the repository categories, for the filter of Explore: the repositories define more
 * than a hundred categories, too many to choose from. The [categories] have the names of the
 * F-Droid and IzzyOnDroid metadata, and each belongs to one group. [OTHER] covers the names that
 * no group lists, so a new category is never lost.
 */
enum class CategoryGroup(
    @StringRes val titleResId: Int,
    @DrawableRes val iconResId: Int,
    vararg names: String,
) {
    GAMES(
        R.string.category_group_games,
        R.drawable.ic_sports_esports,
        "Action Game", "Board Game", "Card Game", "Casual Game", "Dice", "Educational Game",
        "Emulator", "Game Helper", "Games", "Party Game", "Platformer Game", "Puzzle Game",
        "Role-Playing Game", "Shooter Game", "Sport Game", "Strategy Game", "Visual Novel",
        "Word Game",
    ),
    COMMUNICATION(
        R.string.category_group_communication,
        R.drawable.ic_chat,
        "AI Chat", "Contact", "Email", "Forum", "Messaging", "Phone & SMS", "Push",
        "Social Network", "Voice & Video Chat",
    ),
    INTERNET(
        R.string.category_group_internet,
        R.drawable.ic_category_internet,
        "Bookmark", "Browser", "Cloud Storage & File Sync", "Connectivity", "DNS & Hosts",
        "Download", "File Transfer", "Internet", "Network Analyzer", "Remote Access",
        "Remote Controller", "VPN & Proxy",
    ),
    AUDIO_VIDEO(
        R.string.category_group_audio_video,
        R.drawable.ic_play_circle,
        "Ambient Sound", "Audiobook", "Cast", "Local Media Player", "Lyrics", "Multimedia",
        "Music Practice Tool", "Online Media Player", "Podcast", "Radio", "Recorder", "Volume",
    ),
    PHOTOS_GRAPHICS(
        R.string.category_group_photos_graphics,
        R.drawable.ic_photo_camera,
        "Camera", "Draw", "Gallery", "Graphics",
    ),
    PERSONALIZATION(
        R.string.category_group_personalization,
        R.drawable.ic_palette,
        "Icon Pack", "Keyboard & IME", "Launcher", "Theming", "Wallpaper",
    ),
    READING_WRITING(
        R.string.category_group_reading_writing,
        R.drawable.ic_menu_book,
        "Clipboard", "Ebook Reader", "News", "Note", "OCR", "Office", "Reading",
        "Speech Recognizer", "Text Editor", "Text to Speech", "Translation & Dictionary", "Writing",
    ),
    TIME_TASKS(
        R.string.category_group_time_tasks,
        R.drawable.ic_calendar_month,
        "Alarm Clock", "Calendar & Agenda", "Clock", "Habit Tracker", "Schedule", "Stopwatch",
        "Task", "Time", "Time Tracker", "Timer",
    ),
    HEALTH_FITNESS(
        R.string.category_group_health_fitness,
        R.drawable.ic_fitness_center,
        "Diet", "Digital Wellbeing", "Emergency Action", "Health Manager", "Medication",
        "Meditation", "Mental Health", "Sports & Health", "Workout",
    ),
    MONEY_DAILY_LIFE(
        R.string.category_group_money_daily_life,
        R.drawable.ic_account_balance_wallet,
        "Finance Manager", "Food", "Inventory", "Market & Price", "Money", "Pass Wallet",
        "Recipe Manager", "Religion", "Shopping List", "Wallet",
    ),
    SCIENCE_EDUCATION(
        R.string.category_group_science_education,
        R.drawable.ic_science,
        "Calculator", "Science & Education", "Unit Convertor",
    ),
    MAPS_TRAVEL(
        R.string.category_group_maps_travel,
        R.drawable.ic_navigation,
        "Location Tracker & Sharer", "Navigation", "Public Transport", "Weather",
    ),
    SYSTEM_TOOLS(
        R.string.category_group_system_tools,
        R.drawable.ic_category_tools,
        "App Manager", "App Store & Updater", "Automation", "Battery", "Code & Forge",
        "Development", "File Manager", "Flashlight", "Notification", "System", "Xposed",
    ),
    SECURITY_PRIVACY(
        R.string.category_group_security_privacy,
        R.drawable.ic_security,
        "File Encryption & Vault", "Firewall", "Password & 2FA", "Security", "Text Encryption",
    ),
    OTHER(R.string.other, R.drawable.ic_more_horiz),
    ;

    val categories: Set<String> = names.toSet()

    companion object {
        private val groups: Map<String, CategoryGroup> =
            entries.flatMap { group -> group.categories.map { it to group } }.toMap()

        /** Every category name that belongs to a group other than [OTHER]. */
        val knownCategories: Set<String> get() = groups.keys

        fun of(category: String): CategoryGroup = groups[category] ?: OTHER
    }
}

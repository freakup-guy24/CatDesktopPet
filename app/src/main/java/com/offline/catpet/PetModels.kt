package com.offline.catpet

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class UiTheme(
    val label: String,
    val bgHex: String,
    val surfaceHex: String,
    val surfaceAltHex: String,
    val borderHex: String,
    val inkHex: String,
    val mutedHex: String,
    val accentHex: String,
    val goodHex: String
) {
    VANTABLACK("Vantablack", "#09090C", "#111116", "#181820", "#262632", "#F4F4F6", "#8E8E9E", "#E5484D", "#30A46C"),
    TOKYO_NIGHT("Tokyo Night", "#16161E", "#1A1B26", "#24283B", "#343B58", "#C0CAF5", "#7AA2F7", "#BB9AF7", "#9ECE6A"),
    ROSE_PINE("Rose Pine", "#191724", "#1F1D2E", "#26233A", "#403D52", "#E0DEF4", "#908CAA", "#EB6F92", "#9CCFD8"),
    OSAKA_JADE("Osaka Jade", "#0D1512", "#13201B", "#1A2B24", "#2B4439", "#E6F4EE", "#7FAF9A", "#2CE59B", "#52D1A2"),
    KANAGAWA("Kanagawa", "#181616", "#1F1F28", "#2A2A37", "#363646", "#DCD7BA", "#938AA9", "#E46876", "#98BB6C"),
    LATTE("Paper Latte", "#EFF1F5", "#FFFFFF", "#E6E9EF", "#CCD0DA", "#4C4F69", "#7C7F93", "#D20F39", "#40A02B")
}

enum class AnimalType(val label: String, val defaultVariant: PetVariant) {
    CAT("Cat", PetVariant.GINGER),
    DOG("Shiba Inu", PetVariant.CORGI),
    FOX("Kitsune Fox", PetVariant.RED_FOX),
    BUNNY("Bunny", PetVariant.SNOW),
    RED_PANDA("Red Panda", PetVariant.RED_PANDA),
    DUCK("Duckling", PetVariant.GOLDEN),
    PENGUIN("Penguin", PetVariant.TUXEDO),
    CAPYBARA("Capybara", PetVariant.CAPY)
}

enum class PetVariant(
    val displayName: String,
    val c1: Int, // Primary coat
    val c2: Int, // Secondary / shading / patches
    val c3: Int, // Belly / cheeks / paws
    val c4: Int, // Nose / blush / inner ear / beak
    val c5: Int  // Eyes
) {
    GINGER("Ginger Tabby", Color.parseColor("#F59E42"), Color.parseColor("#C86418"), Color.parseColor("#FFF0DC"), Color.parseColor("#FF85A1"), Color.parseColor("#241B18")),
    TUXEDO("Tuxedo", Color.parseColor("#2B2E3A"), Color.parseColor("#161820"), Color.parseColor("#F8F9FC"), Color.parseColor("#FF85A1"), Color.parseColor("#4ADE80")),
    CALICO("Calico", Color.parseColor("#FFFDF9"), Color.parseColor("#EF8332"), Color.parseColor("#2B2730"), Color.parseColor("#FF9EB5"), Color.parseColor("#2E221D")),
    VOID("Midnight Void", Color.parseColor("#20202C"), Color.parseColor("#12121A"), Color.parseColor("#323244"), Color.parseColor("#C084FC"), Color.parseColor("#FBBF24")),
    SNOW("Snow Pearl", Color.parseColor("#F6F8FD"), Color.parseColor("#D8DFEE"), Color.parseColor("#FFFFFF"), Color.parseColor("#FF99C8"), Color.parseColor("#38BDF8")),
    SIAMESE("Siamese", Color.parseColor("#F2E4D0"), Color.parseColor("#5C3D2E"), Color.parseColor("#FCF6EC"), Color.parseColor("#DF9A92"), Color.parseColor("#3B82F6")),
    SAKURA("Sakura Mochi", Color.parseColor("#FFB3D1"), Color.parseColor("#E36D9E"), Color.parseColor("#FFF2F7"), Color.parseColor("#FF4D79"), Color.parseColor("#4A1E3D")),
    CYBER("Jade Mint", Color.parseColor("#3CE6B8"), Color.parseColor("#139E7C"), Color.parseColor("#ECFFF9"), Color.parseColor("#FF6B9D"), Color.parseColor("#102420")),
    GOLDEN("Sunny Gold", Color.parseColor("#FFD24C"), Color.parseColor("#E59300"), Color.parseColor("#FFF7D6"), Color.parseColor("#FF7700"), Color.parseColor("#241B18")),
    CORGI("Shiba Cream", Color.parseColor("#E89B4E"), Color.parseColor("#B56522"), Color.parseColor("#FFFDF7"), Color.parseColor("#FF85A1"), Color.parseColor("#241B18")),
    RED_FOX("Autumn Fox", Color.parseColor("#EA6D2B"), Color.parseColor("#402318"), Color.parseColor("#FFF9F2"), Color.parseColor("#FF8FA3"), Color.parseColor("#221713")),
    RED_PANDA("Crimson Panda", Color.parseColor("#C95127"), Color.parseColor("#35201B"), Color.parseColor("#FAF0E6"), Color.parseColor("#FF99B4"), Color.parseColor("#1E1614")),
    CAPY("Warm Cocoa", Color.parseColor("#9C7454"), Color.parseColor("#6E4E35"), Color.parseColor("#C9A382"), Color.parseColor("#FF9B71"), Color.parseColor("#221814"))
}

enum class PetAccessory(val label: String) {
    BELL_COLLAR("Bell Collar"),
    SCARF("Cozy Scarf"),
    SAKURA("Sakura Clip"),
    CROWN("Mini Crown"),
    SHADES("Cool Shades"),
    NONE("No Accessory")
}

enum class ToyType(val label: String, val isSnack: Boolean) {
    LASER("Laser Dot", false),
    YARN("Yarn Ball", false),
    FISH("Taiyaki Fish", true),
    BONE("Treat Bone", true),
    CARROT("Carrot", true),
    BERRY("Strawberry", true),
    YUZU("Yuzu Orange", true)
}

data class PetSlot(
    val id: Int,
    val animal: AnimalType,
    val variant: PetVariant,
    val accessory: PetAccessory = PetAccessory.BELL_COLLAR
)

data class PetSettings(
    val uiTheme: UiTheme = UiTheme.VANTABLACK,
    val squad: List<PetSlot> = listOf(PetSlot(1, AnimalType.CAT, PetVariant.GINGER, PetAccessory.BELL_COLLAR)),
    val sizeDp: Int = 104,
    val taskbarOffsetDp: Int = 0,
    val allowClimbing: Boolean = true,
    val allowBoxJumping: Boolean = true,
    val soundEnabled: Boolean = true
)

data class PlatformRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val isWindowTop: Boolean
)

object BoxRadar {
    @Volatile
    var isServiceConnected: Boolean = false

    @Volatile
    var boxes: List<PlatformRect> = emptyList()
}

object PetPrefs {
    private const val PREFS_NAME = "ryoku_pets_prefs"
    private const val KEY_THEME = "ui_theme"
    private const val KEY_SQUAD = "squad_json"
    private const val KEY_SIZE_DP = "size_dp"
    private const val KEY_OFFSET_DP = "offset_dp"
    private const val KEY_CLIMBING = "climbing"
    private const val KEY_BOX_JUMP = "box_jump"
    private const val KEY_SOUND = "sound_on"

    fun load(context: Context): PetSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val theme = UiTheme.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, UiTheme.VANTABLACK.name) } ?: UiTheme.VANTABLACK
        val squad = mutableListOf<PetSlot>()
        val rawJson = prefs.getString(KEY_SQUAD, null)
        if (!rawJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val animal = AnimalType.entries.firstOrNull { it.name == obj.optString("animal") } ?: AnimalType.CAT
                    val variant = PetVariant.entries.firstOrNull { it.name == obj.optString("variant") } ?: animal.defaultVariant
                    val acc = PetAccessory.entries.firstOrNull { it.name == obj.optString("acc") } ?: PetAccessory.BELL_COLLAR
                    squad.add(PetSlot(obj.optInt("id", i + 1), animal, variant, acc))
                }
            } catch (_: Exception) {
            }
        }
        if (squad.isEmpty()) {
            squad.add(PetSlot(1, AnimalType.CAT, PetVariant.GINGER, PetAccessory.BELL_COLLAR))
        }
        return PetSettings(
            uiTheme = theme,
            squad = squad.take(5),
            sizeDp = prefs.getInt(KEY_SIZE_DP, 104).coerceIn(68, 164),
            taskbarOffsetDp = prefs.getInt(KEY_OFFSET_DP, 0).coerceIn(0, 140),
            allowClimbing = prefs.getBoolean(KEY_CLIMBING, true),
            allowBoxJumping = prefs.getBoolean(KEY_BOX_JUMP, true),
            soundEnabled = prefs.getBoolean(KEY_SOUND, true)
        )
    }

    fun save(context: Context, settings: PetSettings) {
        val arr = JSONArray()
        settings.squad.take(5).forEachIndexed { idx, slot ->
            arr.put(
                JSONObject()
                    .put("id", if (slot.id > 0) slot.id else idx + 1)
                    .put("animal", slot.animal.name)
                    .put("variant", slot.variant.name)
                    .put("acc", slot.accessory.name)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, settings.uiTheme.name)
            .putString(KEY_SQUAD, arr.toString())
            .putInt(KEY_SIZE_DP, settings.sizeDp)
            .putInt(KEY_OFFSET_DP, settings.taskbarOffsetDp)
            .putBoolean(KEY_CLIMBING, settings.allowClimbing)
            .putBoolean(KEY_BOX_JUMP, settings.allowBoxJumping)
            .putBoolean(KEY_SOUND, settings.soundEnabled)
            .apply()
    }
}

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

enum class RenderStyle(val label: String) {
    HD_SMOOTH("HD Smooth"),
    PIXEL_RETRO("Pixel 16-Bit")
}

enum class HouseStyle(val label: String) {
    MINKA("Japanese Minka"),
    CABIN("Cozy Wood Cabin"),
    CYBER_POD("Cyber Dome Pod")
}

enum class AnimalType(val label: String, val defaultName: String, val defaultVariant: PetVariant) {
    CAT("Cat", "Mochi", PetVariant.GINGER),
    DOG("Shiba Inu", "Yuzu", PetVariant.CORGI),
    FOX("Kitsune Fox", "Kitsune", PetVariant.RED_FOX),
    BUNNY("Bunny", "Puff", PetVariant.SNOW),
    RED_PANDA("Red Panda", "Pabu", PetVariant.RED_PANDA),
    DUCK("Duckling", "Pip", PetVariant.GOLDEN),
    PENGUIN("Penguin", "Pingu", PetVariant.TUXEDO),
    CAPYBARA("Capybara", "Chonk", PetVariant.CAPY),
    AXOLOTL("Axolotl", "Lottie", PetVariant.SAKURA),
    FROG("Tree Frog", "Kero", PetVariant.MATCHA),
    HAMSTER("Hamster", "Peanut", PetVariant.CORGI),
    DRAGON("Mini Dragon", "Ryoku", PetVariant.CYBER)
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
    CAPY("Warm Cocoa", Color.parseColor("#9C7454"), Color.parseColor("#6E4E35"), Color.parseColor("#C9A382"), Color.parseColor("#FF9B71"), Color.parseColor("#221814")),
    MATCHA("Matcha Leaf", Color.parseColor("#7BC96F"), Color.parseColor("#3E8E41"), Color.parseColor("#E9F7CA"), Color.parseColor("#FF8FA3"), Color.parseColor("#1B3320")),
    LAVENDER("Lavender Dream", Color.parseColor("#C4B5FD"), Color.parseColor("#7C3AED"), Color.parseColor("#F5F3FF"), Color.parseColor("#F472B6"), Color.parseColor("#2E1065")),
    GHOST("Spirit Cyan", Color.parseColor("#A5F3FC"), Color.parseColor("#0891B2"), Color.parseColor("#ECFEFF"), Color.parseColor("#F472B6"), Color.parseColor("#083344"))
}

enum class PetOutfit(val label: String) {
    NONE("No Outfit"),
    HOODIE("Cozy Hoodie"),
    OVERALLS("Denim Overalls"),
    WIZARD_CAPE("Wizard Cape"),
    RIBBON_VEST("Ribbon Vest"),
    SWEATER("Striped Sweater"),
    NINJA("Ryoku Ninja")
}

enum class PetHeadwear(val label: String) {
    NONE("No Headwear"),
    BELL_COLLAR("Bell Collar"),
    SCARF("Cozy Scarf"),
    SAKURA("Sakura Clip"),
    CROWN("Mini Crown"),
    SHADES("Cool Shades"),
    WITCH_HAT("Witch Hat"),
    HEADPHONES("Headphones")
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
    val name: String,
    val animal: AnimalType,
    val variant: PetVariant,
    val outfit: PetOutfit = PetOutfit.NONE,
    val headwear: PetHeadwear = PetHeadwear.BELL_COLLAR
)

data class PetSettings(
    val uiTheme: UiTheme = UiTheme.VANTABLACK,
    val renderStyle: RenderStyle = RenderStyle.HD_SMOOTH,
    val houseEnabled: Boolean = true,
    val houseStyle: HouseStyle = HouseStyle.MINKA,
    val houseXRatio: Float = 0.90f,
    val showNameplates: Boolean = false,
    val squad: List<PetSlot> = listOf(PetSlot(1, "Mochi", AnimalType.CAT, PetVariant.GINGER, PetOutfit.NONE, PetHeadwear.BELL_COLLAR)),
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
    private const val KEY_STYLE = "render_style"
    private const val KEY_HOUSE_ON = "house_on"
    private const val KEY_HOUSE_STYLE = "house_style"
    private const val KEY_HOUSE_X = "house_x"
    private const val KEY_NAMES = "show_names"
    private const val KEY_SQUAD = "squad_json"
    private const val KEY_SIZE_DP = "size_dp"
    private const val KEY_OFFSET_DP = "offset_dp"
    private const val KEY_CLIMBING = "climbing"
    private const val KEY_BOX_JUMP = "box_jump"
    private const val KEY_SOUND = "sound_on"

    fun load(context: Context): PetSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val theme = UiTheme.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, UiTheme.VANTABLACK.name) } ?: UiTheme.VANTABLACK
        val style = RenderStyle.entries.firstOrNull { it.name == prefs.getString(KEY_STYLE, RenderStyle.HD_SMOOTH.name) } ?: RenderStyle.HD_SMOOTH
        val hStyle = HouseStyle.entries.firstOrNull { it.name == prefs.getString(KEY_HOUSE_STYLE, HouseStyle.MINKA.name) } ?: HouseStyle.MINKA

        val squad = mutableListOf<PetSlot>()
        val rawJson = prefs.getString(KEY_SQUAD, null)
        if (!rawJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val animal = AnimalType.entries.firstOrNull { it.name == obj.optString("animal") } ?: AnimalType.CAT
                    val variant = PetVariant.entries.firstOrNull { it.name == obj.optString("variant") } ?: animal.defaultVariant
                    val outfit = PetOutfit.entries.firstOrNull { it.name == obj.optString("outfit") } ?: PetOutfit.NONE
                    val hwRaw = obj.optString("headwear", obj.optString("acc"))
                    val headwear = PetHeadwear.entries.firstOrNull { it.name == hwRaw } ?: PetHeadwear.BELL_COLLAR
                    val name = obj.optString("name").ifBlank { animal.defaultName }
                    squad.add(PetSlot(obj.optInt("id", i + 1), name, animal, variant, outfit, headwear))
                }
            } catch (_: Exception) {
            }
        }
        if (squad.isEmpty()) {
            squad.add(PetSlot(1, "Mochi", AnimalType.CAT, PetVariant.GINGER, PetOutfit.NONE, PetHeadwear.BELL_COLLAR))
        }
        return PetSettings(
            uiTheme = theme,
            renderStyle = style,
            houseEnabled = prefs.getBoolean(KEY_HOUSE_ON, true),
            houseStyle = hStyle,
            houseXRatio = prefs.getFloat(KEY_HOUSE_X, 0.90f).coerceIn(0.02f, 0.98f),
            showNameplates = prefs.getBoolean(KEY_NAMES, false),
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
                    .put("name", slot.name.ifBlank { slot.animal.defaultName })
                    .put("animal", slot.animal.name)
                    .put("variant", slot.variant.name)
                    .put("outfit", slot.outfit.name)
                    .put("headwear", slot.headwear.name)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, settings.uiTheme.name)
            .putString(KEY_STYLE, settings.renderStyle.name)
            .putBoolean(KEY_HOUSE_ON, settings.houseEnabled)
            .putString(KEY_HOUSE_STYLE, settings.houseStyle.name)
            .putFloat(KEY_HOUSE_X, settings.houseXRatio)
            .putBoolean(KEY_NAMES, settings.showNameplates)
            .putString(KEY_SQUAD, arr.toString())
            .putInt(KEY_SIZE_DP, settings.sizeDp)
            .putInt(KEY_OFFSET_DP, settings.taskbarOffsetDp)
            .putBoolean(KEY_CLIMBING, settings.allowClimbing)
            .putBoolean(KEY_BOX_JUMP, settings.allowBoxJumping)
            .putBoolean(KEY_SOUND, settings.soundEnabled)
            .apply()
    }
}

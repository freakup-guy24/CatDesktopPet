package com.offline.catpet

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class AnimalType(val label: String, val defaultVariant: PetVariant) {
    CAT("Pixel Cat", PetVariant.GINGER),
    DOG("Pixel Shiba", PetVariant.CORGI),
    FOX("Pixel Fox", PetVariant.RED_FOX),
    BUNNY("Pixel Bunny", PetVariant.SNOW),
    DUCK("Pixel Duck", PetVariant.GOLDEN),
    PANDA("Pixel Panda", PetVariant.TUXEDO)
}

enum class PetVariant(
    val displayName: String,
    val c1: Int, // Primary coat
    val c2: Int, // Secondary / patches / ears / wing
    val c3: Int, // Belly / muzzle / paws
    val c4: Int, // Nose / blush / inner ear / beak
    val c5: Int  // Eyes
) {
    GINGER("Ginger Tabby", Color.parseColor("#F59E42"), Color.parseColor("#C86418"), Color.parseColor("#FFE4C4"), Color.parseColor("#FF8FA3"), Color.parseColor("#241B18")),
    TUXEDO("Tuxedo / Classic", Color.parseColor("#2B2E38"), Color.parseColor("#14161D"), Color.parseColor("#F8F9FA"), Color.parseColor("#FF8FA3"), Color.parseColor("#6EEB83")),
    CALICO("Calico", Color.parseColor("#FFFDF8"), Color.parseColor("#F08A35"), Color.parseColor("#2D2A32"), Color.parseColor("#FF9EB5"), Color.parseColor("#30241E")),
    VOID("Void Black", Color.parseColor("#1E1E28"), Color.parseColor("#101018"), Color.parseColor("#303040"), Color.parseColor("#B589D6"), Color.parseColor("#FFD166")),
    SNOW("Snow White", Color.parseColor("#F5F7FC"), Color.parseColor("#DCE2F2"), Color.parseColor("#FFFFFF"), Color.parseColor("#FF9EC4"), Color.parseColor("#4EA8DE")),
    SIAMESE("Siamese", Color.parseColor("#F2E2CE"), Color.parseColor("#5C4033"), Color.parseColor("#FAF2E6"), Color.parseColor("#E09F96"), Color.parseColor("#4DA6FF")),
    SAKURA("Sakura Pink", Color.parseColor("#FFB7D5"), Color.parseColor("#E87EA8"), Color.parseColor("#FFF0F6"), Color.parseColor("#FF5C8A"), Color.parseColor("#4A2040")),
    CYBER("Cyber Mint", Color.parseColor("#48E5C2"), Color.parseColor("#1B998B"), Color.parseColor("#E8FFF9"), Color.parseColor("#FF6B9D"), Color.parseColor("#172121")),
    GOLDEN("Golden Sunny", Color.parseColor("#FFD23F"), Color.parseColor("#EE9B00"), Color.parseColor("#FFF5CC"), Color.parseColor("#FF7B00"), Color.parseColor("#241B18")),
    CORGI("Cream & Tan", Color.parseColor("#E89B4E"), Color.parseColor("#B56522"), Color.parseColor("#FFFDF7"), Color.parseColor("#FF8FA3"), Color.parseColor("#241B18")),
    RED_FOX("Autumn Fox", Color.parseColor("#E76F2E"), Color.parseColor("#44271C"), Color.parseColor("#FFF9F2"), Color.parseColor("#FF9E9E"), Color.parseColor("#231915")),
    RED_PANDA("Red Panda", Color.parseColor("#C85528"), Color.parseColor("#3A241E"), Color.parseColor("#F7EDE2"), Color.parseColor("#FF9EB5"), Color.parseColor("#1F1715"))
}

enum class ToyType(val label: String, val isSnack: Boolean) {
    YARN("Yarn Ball", false),
    FISH("Taiyaki Fish", true),
    BONE("Pixel Bone", true),
    CARROT("Carrot", true),
    BERRY("Strawberry", true)
}

data class PetSlot(
    val id: Int,
    val animal: AnimalType,
    val variant: PetVariant
)

data class PetSettings(
    val squad: List<PetSlot> = listOf(PetSlot(1, AnimalType.CAT, PetVariant.GINGER)),
    val sizeDp: Int = 96,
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
    private const val PREFS_NAME = "pixel_pets_prefs"
    private const val KEY_SQUAD = "squad_json"
    private const val KEY_SIZE_DP = "size_dp"
    private const val KEY_OFFSET_DP = "offset_dp"
    private const val KEY_CLIMBING = "climbing"
    private const val KEY_BOX_JUMP = "box_jump"
    private const val KEY_SOUND = "sound_on"

    fun load(context: Context): PetSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val squad = mutableListOf<PetSlot>()
        val rawJson = prefs.getString(KEY_SQUAD, null)
        if (!rawJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val animal = AnimalType.entries.firstOrNull { it.name == obj.optString("animal") } ?: AnimalType.CAT
                    val variant = PetVariant.entries.firstOrNull { it.name == obj.optString("variant") } ?: animal.defaultVariant
                    squad.add(PetSlot(obj.optInt("id", i + 1), animal, variant))
                }
            } catch (_: Exception) {
            }
        }
        if (squad.isEmpty()) {
            squad.add(PetSlot(1, AnimalType.CAT, PetVariant.GINGER))
        }
        return PetSettings(
            squad = squad.take(4),
            sizeDp = prefs.getInt(KEY_SIZE_DP, 96).coerceIn(64, 152),
            taskbarOffsetDp = prefs.getInt(KEY_OFFSET_DP, 0).coerceIn(0, 140),
            allowClimbing = prefs.getBoolean(KEY_CLIMBING, true),
            allowBoxJumping = prefs.getBoolean(KEY_BOX_JUMP, true),
            soundEnabled = prefs.getBoolean(KEY_SOUND, true)
        )
    }

    fun save(context: Context, settings: PetSettings) {
        val arr = JSONArray()
        settings.squad.take(4).forEachIndexed { idx, slot ->
            arr.put(
                JSONObject()
                    .put("id", if (slot.id > 0) slot.id else idx + 1)
                    .put("animal", slot.animal.name)
                    .put("variant", slot.variant.name)
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SQUAD, arr.toString())
            .putInt(KEY_SIZE_DP, settings.sizeDp)
            .putInt(KEY_OFFSET_DP, settings.taskbarOffsetDp)
            .putBoolean(KEY_CLIMBING, settings.allowClimbing)
            .putBoolean(KEY_BOX_JUMP, settings.allowBoxJumping)
            .putBoolean(KEY_SOUND, settings.soundEnabled)
            .apply()
    }
}

package com.offline.catpet

import android.content.Context
import android.graphics.Color

enum class CatCoat(
    val displayName: String,
    val primaryColor: Int,
    val secondaryColor: Int,
    val bellyColor: Int,
    val earInnerColor: Int,
    val eyeColor: Int,
    val stripeColor: Int
) {
    GINGER(
        "Ginger Tabby",
        Color.parseColor("#F59E42"),
        Color.parseColor("#D97724"),
        Color.parseColor("#FFE4C4"),
        Color.parseColor("#FFB5C2"),
        Color.parseColor("#2B2118"),
        Color.parseColor("#C86418")
    ),
    TUXEDO(
        "Tuxedo",
        Color.parseColor("#2A2D34"),
        Color.parseColor("#181A1F"),
        Color.parseColor("#F7F7F7"),
        Color.parseColor("#F4A4B8"),
        Color.parseColor("#6EEB83"),
        Color.parseColor("#181A1F")
    ),
    CALICO(
        "Calico",
        Color.parseColor("#FFFDF9"),
        Color.parseColor("#F28C38"),
        Color.parseColor("#FFFDF9"),
        Color.parseColor("#FFAEC0"),
        Color.parseColor("#3B2B20"),
        Color.parseColor("#383434")
    ),
    VOID(
        "Void Black",
        Color.parseColor("#1E1E26"),
        Color.parseColor("#121218"),
        Color.parseColor("#2C2C38"),
        Color.parseColor("#8E6E82"),
        Color.parseColor("#FFD166"),
        Color.parseColor("#121218")
    ),
    SNOW(
        "Snow White",
        Color.parseColor("#F7F8FC"),
        Color.parseColor("#E3E6F0"),
        Color.parseColor("#FFFFFF"),
        Color.parseColor("#FFADC6"),
        Color.parseColor("#5BC0EB"),
        Color.parseColor("#E3E6F0")
    ),
    SIAMESE(
        "Siamese",
        Color.parseColor("#F3E5D0"),
        Color.parseColor("#5C4033"),
        Color.parseColor("#FAF2E6"),
        Color.parseColor("#D9A79C"),
        Color.parseColor("#4DA6FF"),
        Color.parseColor("#5C4033")
    )
}

data class CatSettings(
    val coat: CatCoat = CatCoat.GINGER,
    val sizeDp: Int = 104,
    val allowClimbing: Boolean = true,
    val taskbarOffsetDp: Int = 0
)

object CatPrefs {
    private const val PREFS_NAME = "cat_pet_prefs"
    private const val KEY_COAT = "coat"
    private const val KEY_SIZE_DP = "size_dp"
    private const val KEY_CLIMBING = "climbing"
    private const val KEY_OFFSET_DP = "offset_dp"

    fun load(context: Context): CatSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val coatName = prefs.getString(KEY_COAT, CatCoat.GINGER.name) ?: CatCoat.GINGER.name
        val coat = CatCoat.entries.firstOrNull { it.name == coatName } ?: CatCoat.GINGER
        return CatSettings(
            coat = coat,
            sizeDp = prefs.getInt(KEY_SIZE_DP, 104).coerceIn(72, 160),
            allowClimbing = prefs.getBoolean(KEY_CLIMBING, true),
            taskbarOffsetDp = prefs.getInt(KEY_OFFSET_DP, 0).coerceIn(0, 120)
        )
    }

    fun save(context: Context, settings: CatSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COAT, settings.coat.name)
            .putInt(KEY_SIZE_DP, settings.sizeDp)
            .putBoolean(KEY_CLIMBING, settings.allowClimbing)
            .putInt(KEY_OFFSET_DP, settings.taskbarOffsetDp)
            .apply()
    }
}

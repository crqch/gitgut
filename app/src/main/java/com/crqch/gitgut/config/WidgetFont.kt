package com.crqch.gitgut.config

import androidx.annotation.FontRes
import androidx.annotation.LayoutRes
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.crqch.gitgut.R

/**
 * Bundled, offline fonts (SIL Open Font License 1.1). Each family ships Regular + Bold static
 * instances subset to Latin-1 + common punctuation (~22–50 KB per file) so the APK stays lean.
 * Every font has a matching `widget_text_<id>.xml` layout used by RemoteViews text.
 */
enum class WidgetFont(
    val id: String,
    val displayName: String,
    val licenseName: String,
    val licenseAsset: String,
    @param:FontRes val regularRes: Int,
    @param:FontRes val boldRes: Int,
    @param:FontRes val familyRes: Int,
    @param:LayoutRes val layoutRes: Int,
) {
    PLUS_JAKARTA_SANS(
        id = "plus_jakarta_sans",
        displayName = "Plus Jakarta Sans",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/plus_jakarta_sans_OFL.txt",
        regularRes = R.font.plus_jakarta_sans_regular,
        boldRes = R.font.plus_jakarta_sans_bold,
        familyRes = R.font.plus_jakarta_sans,
        layoutRes = R.layout.widget_text_plus_jakarta_sans,
    ),
    INTER_TIGHT(
        id = "inter_tight",
        displayName = "Inter Tight",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/inter_tight_OFL.txt",
        regularRes = R.font.inter_tight_regular,
        boldRes = R.font.inter_tight_bold,
        familyRes = R.font.inter_tight,
        layoutRes = R.layout.widget_text_inter_tight,
    ),
    INTER(
        id = "inter",
        displayName = "Inter",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/inter_OFL.txt",
        regularRes = R.font.inter_regular,
        boldRes = R.font.inter_bold,
        familyRes = R.font.inter,
        layoutRes = R.layout.widget_text_inter,
    ),
    DM_SANS(
        id = "dm_sans",
        displayName = "DM Sans",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/dm_sans_OFL.txt",
        regularRes = R.font.dm_sans_regular,
        boldRes = R.font.dm_sans_bold,
        familyRes = R.font.dm_sans,
        layoutRes = R.layout.widget_text_dm_sans,
    ),
    MANROPE(
        id = "manrope",
        displayName = "Manrope",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/manrope_OFL.txt",
        regularRes = R.font.manrope_regular,
        boldRes = R.font.manrope_bold,
        familyRes = R.font.manrope,
        layoutRes = R.layout.widget_text_manrope,
    ),
    JETBRAINS_MONO(
        id = "jetbrains_mono",
        displayName = "JetBrains Mono",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/jetbrains_mono_OFL.txt",
        regularRes = R.font.jetbrains_mono_regular,
        boldRes = R.font.jetbrains_mono_bold,
        familyRes = R.font.jetbrains_mono,
        layoutRes = R.layout.widget_text_jetbrains_mono,
    ),
    IBM_PLEX_MONO(
        id = "ibm_plex_mono",
        displayName = "IBM Plex Mono",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/ibm_plex_mono_OFL.txt",
        regularRes = R.font.ibm_plex_mono_regular,
        boldRes = R.font.ibm_plex_mono_bold,
        familyRes = R.font.ibm_plex_mono,
        layoutRes = R.layout.widget_text_ibm_plex_mono,
    ),
    SPACE_MONO(
        id = "space_mono",
        displayName = "Space Mono",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/space_mono_OFL.txt",
        regularRes = R.font.space_mono_regular,
        boldRes = R.font.space_mono_bold,
        familyRes = R.font.space_mono,
        layoutRes = R.layout.widget_text_space_mono,
    ),
    FIRA_CODE(
        id = "fira_code",
        displayName = "Fira Code",
        licenseName = "SIL Open Font License 1.1",
        licenseAsset = "licenses/fira_code_OFL.txt",
        regularRes = R.font.fira_code_regular,
        boldRes = R.font.fira_code_bold,
        familyRes = R.font.fira_code,
        layoutRes = R.layout.widget_text_fira_code,
    ),
}

object WidgetFonts {

    private val composeFamilies: Map<WidgetFont, FontFamily> by lazy {
        WidgetFont.entries.associateWith { font ->
            FontFamily(
                Font(font.regularRes, FontWeight.Normal),
                Font(font.boldRes, FontWeight.Bold),
            )
        }
    }

    fun composeFamily(font: WidgetFont): FontFamily = composeFamilies.getValue(font)

    fun fromIdOrNull(id: String): WidgetFont? = WidgetFont.entries.firstOrNull { it.id == id }
}

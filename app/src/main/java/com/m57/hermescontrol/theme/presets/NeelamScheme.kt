package com.m57.hermescontrol.theme.presets

import androidx.compose.ui.graphics.Color
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.theme.PaletteColors
import com.m57.hermescontrol.theme.buildThemeDarkOnly
import com.m57.hermescontrol.theme.NeelamBg
import com.m57.hermescontrol.theme.NeelamBlue
import com.m57.hermescontrol.theme.NeelamCallBorder
import com.m57.hermescontrol.theme.NeelamCyan
import com.m57.hermescontrol.theme.NeelamEmerald
import com.m57.hermescontrol.theme.NeelamGridLine
import com.m57.hermescontrol.theme.NeelamPink
import com.m57.hermescontrol.theme.NeelamRadialGlow
import com.m57.hermescontrol.theme.NeelamSilver
import com.m57.hermescontrol.theme.NeelamStatusConnected
import com.m57.hermescontrol.theme.NeelamStatusOffline
import com.m57.hermescontrol.theme.NeelamStatusReconnecting
import com.m57.hermescontrol.theme.NeelamSurface
import com.m57.hermescontrol.theme.NeelamSurfaceBorder
import com.m57.hermescontrol.theme.NeelamText
import com.m57.hermescontrol.theme.NeelamTextMuted

// ---------------------------------------------------------------------
// NEELAM — dark cybernetic HUD surface.
// Built entirely from the semantic tokens in theme/Color.kt; no literals.
// Dark-only by design: the HUD is a neon overlay, so light mode falls back
// to the default palette (same contract as AMOLED).
// ---------------------------------------------------------------------

private val NeelamSurfaceLow = NeelamSurface
private val NeelamSurfaceHigh = NeelamSurfaceBorder
private val NeelamGlow = NeelamRadialGlow

private val NeelamStatus = HermesStatusColors(
    success = NeelamStatusConnected,
    successContainer = NeelamSurface,
    onSuccess = NeelamBg,
    warning = NeelamStatusReconnecting,
    warningContainer = NeelamSurface,
    onWarning = NeelamBg,
    error = NeelamStatusOffline,
    errorContainer = NeelamSurface,
    onError = NeelamBg,
    onErrorContainer = NeelamStatusOffline,
    info = NeelamBlue,
    infoContainer = NeelamSurface,
    onInfo = NeelamBg,
)

/** NEELAM dark palette — cyan primary, emerald secondary, pink tertiary. */
val NeelamTheme =
    buildThemeDarkOnly(
        dark =
            PaletteColors(
                primary = NeelamCyan,
                onPrimary = NeelamBg,
                primaryContainer = NeelamSurface,
                onPrimaryContainer = NeelamCyan,
                secondary = NeelamEmerald,
                onSecondary = NeelamBg,
                secondaryContainer = NeelamSurface,
                onSecondaryContainer = NeelamEmerald,
                tertiary = NeelamPink,
                onTertiary = NeelamBg,
                tertiaryContainer = NeelamSurface,
                onTertiaryContainer = NeelamPink,
                background = NeelamBg,
                onBackground = NeelamText,
                surface = NeelamBg,
                onSurface = NeelamText,
                surfaceVariant = NeelamSurface,
                onSurfaceVariant = NeelamTextMuted,
                surfaceDim = NeelamBg,
                surfaceBright = NeelamSurfaceHigh,
                primaryFixed = NeelamCyan,
                primaryFixedDim = NeelamCyan,
                onPrimaryFixed = NeelamBg,
                onPrimaryFixedVariant = NeelamBg,
                secondaryFixed = NeelamEmerald,
                secondaryFixedDim = NeelamEmerald,
                onSecondaryFixed = NeelamBg,
                onSecondaryFixedVariant = NeelamBg,
                tertiaryFixed = NeelamPink,
                tertiaryFixedDim = NeelamPink,
                onTertiaryFixed = NeelamBg,
                onTertiaryFixedVariant = NeelamBg,
                surfaceContainerLowest = NeelamBg,
                surfaceContainerLow = NeelamSurfaceLow,
                surfaceContainer = NeelamSurface,
                surfaceContainerHigh = NeelamSurface,
                surfaceContainerHighest = NeelamSurfaceHigh,
                inverseSurface = NeelamText,
                inverseOnSurface = NeelamBg,
                inversePrimary = NeelamEmerald,
                outline = NeelamSurfaceBorder,
                outlineVariant = NeelamGridLine,
                scrim = NeelamBg,
                status = NeelamStatus,
            ),
    )
package dev.mjplants

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.mjbase.ui.*
import java.io.File

val palette @Composable get() = MaterialTheme.colorScheme
val type @Composable get() = MaterialTheme.typography
val shapes @Composable get() = MaterialTheme.shapes

internal fun plantsColors(dark: Boolean, sprout: Color, olive: Color): ColorScheme {
    val base = if (dark) MjDefaults.darkColorScheme else MjDefaults.lightColorScheme
    val bg = if (dark) Color(0xFF131710) else Color(0xFFF7F9F0)
    val paper = if (dark) Color(0xFF20261C) else Color.White
    val raised = if (dark) Color(0xFF2B3426) else Color(0xFFE5ECD9)
    val ink = if (dark) Color(0xFFF4F7ED) else Color(0xFF1B2512)
    val primary = if (dark) sprout else olive
    val tonal = if (dark) Color(0xFF354C19) else Color(0xFFDCF4AC)
    val muted = if (dark) Color(0xFFB9C3AE) else Color(0xFF4D5A42)
    val onPrimary = if (dark) Color(0xFF1B3006) else Color.White
    val water = if (dark) Color(0xFFA9CBFF) else Color(0xFF315B90)
    return base.copy(
        background = bg, onBackground = ink, surface = paper, onSurface = ink,
        surfaceContainer = paper, surfaceContainerLow = paper, surfaceContainerLowest = bg,
        surfaceContainerHigh = raised, surfaceContainerHighest = raised, surfaceVariant = raised,
        onSurfaceVariant = muted, primary = primary, primaryContainer = tonal,
        onPrimaryContainer = primary, onPrimary = onPrimary, secondary = primary,
        onSecondary = onPrimary, secondaryContainer = tonal, onSecondaryContainer = primary,
        tertiary = water, onTertiary = if (dark) Color(0xFF122842) else Color.White,
        tertiaryContainer = if (dark) Color(0xFF213953) else Color(0xFFD9E8FF),
        onTertiaryContainer = water,
        outline = if (dark) Color(0xFF85947B) else Color(0xFF717E65),
        outlineVariant = if (dark) Color(0xFF404A39) else Color(0xFFC5CEB8),
        surfaceTint = primary, inverseSurface = ink, inverseOnSurface = bg,
        inversePrimary = if (dark) olive else sprout,
        surfaceDim = if (dark) bg else Color(0xFFDCE3D1),
        surfaceBright = if (dark) Color(0xFF353F2F) else paper,
        error = if (dark) Color(0xFFFFB2A6) else Color(0xFFA93628),
    )
}

@Composable
fun PlantsTheme(theme: Theme, content: @Composable () -> Unit) {
    val sprout = colorResource(R.color.sprout)
    val olive = colorResource(R.color.olive)
    val lightColors = remember(sprout, olive) { plantsColors(false, sprout, olive) }
    val darkColors = remember(sprout, olive) { plantsColors(true, sprout, olive) }
    MjTheme(MjThemeMode.valueOf(theme.name), lightColors, darkColors, content)
}

@Composable
fun pickerContext(): ContextThemeWrapper {
    val context = LocalContext.current
    val style = if (palette.background.luminance() < .5f) R.style.PlantsPickerDark else R.style.PlantsPickerLight
    return remember(context, style) { ContextThemeWrapper(context, style) }
}

@Composable
fun Gap(dp: Int) = Spacer(Modifier.height(dp.dp))

@Composable
fun Heading(text: String, subtitle: String? = null, add: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = type.headlineLarge)
        if (add != null) MjIconAction(Icons.Outlined.Add, "Добавить растение", add,
            Modifier.background(palette.primaryContainer, shapes.medium))
    }
    if (subtitle != null) {
        Gap(6)
        Text(subtitle, style = type.bodyLarge, color = palette.onSurfaceVariant)
    }
}

@Composable
fun Section(text: String) {
    Gap(28)
    Text(text, Modifier.semantics { heading() }, style = type.titleLarge, fontWeight = FontWeight.Medium)
    Gap(12)
}

@Composable
fun Page(
    title: String, back: () -> Unit,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            MjIconAction(Icons.AutoMirrored.Outlined.ArrowBack, "Назад", back)
            Text(title, Modifier.weight(1f).padding(horizontal = 8.dp).semantics { heading() },
                style = type.titleLarge, fontWeight = FontWeight.Medium)
            action?.invoke()
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 28.dp), content = content)
    }
}

// Decorative artwork remains available for plants saved before online lookup.
internal fun Context.loadArtwork(): Map<String, Int> = listOf(
    R.drawable.monstera_deliciosa, R.drawable.ficus_elastica, R.drawable.epipremnum_aureum,
    R.drawable.dracaena_trifasciata, R.drawable.zamioculcas_zamiifolia, R.drawable.aloe_vera,
    R.drawable.crassula_ovata, R.drawable.chlorophytum_comosum, R.drawable.spathiphyllum,
    R.drawable.phalaenopsis, R.drawable.pilea_peperomioides, R.drawable.nephrolepis_exaltata,
    R.drawable.ficus_lyrata, R.drawable.maranta_leuconeura, R.drawable.tradescantia_zebrina,
    R.drawable.anthurium_andraeanum,
).associateBy(resources::getResourceEntryName)

enum class PortraitUse { Garden, Card, Soil, Article, Thumbnail }

private fun Species.artwork(use: PortraitUse): Int? {
    if (use == PortraitUse.Thumbnail) return null
    if (use == PortraitUse.Article) {
        return if (id == "anthurium_andraeanum") R.drawable.anthurium_banner else null
    }
    return when (id) {
        "monstera_deliciosa" -> if (use == PortraitUse.Soil) R.drawable.soil_banner else R.drawable.pot_monstera
        "phalaenopsis" -> R.drawable.pot_orchid
        "ficus_elastica" -> R.drawable.pot_ficus
        "aloe_vera" -> R.drawable.pot_aloe
        else -> null
    }
}

@Composable
fun Portrait(
    species: Species?, photo: String?, modifier: Modifier, pending: Boolean = false, fit: Boolean = false,
    use: PortraitUse = PortraitUse.Garden,
    placeholder: (@Composable (Modifier) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val artwork = (ctx.applicationContext as PlantsApp).botanicalArt
    val local = species?.artwork(use)
    val illustration = artwork[species?.id]
    val personal = photo?.takeIf { it.isNotBlank() }?.let { File(if (pending) ctx.cacheDir else ctx.filesDir, it) }
    val remote = species?.photoUrl
    val failedPhoto = remember(personal) { mutableStateOf(false) }
    val failedRemote = remember(remote) { mutableStateOf(false) }
    val model = personal?.takeUnless { failedPhoto.value } ?: remote?.takeUnless { failedRemote.value }
    val bounds = when (use) {
        PortraitUse.Card -> modifier
        PortraitUse.Article, PortraitUse.Soil -> modifier.clip(shapes.extraLarge)
        else -> modifier.clip(shapes.large)
    }
    when {
        model != null -> Box(bounds) {
            val pendingImage = remember(model) { mutableStateOf(true) }
            AsyncImage(
                model = model, contentDescription = null, modifier = Modifier.matchParentSize(),
                contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
                onLoading = { pendingImage.value = true },
                onSuccess = { pendingImage.value = false },
                onError = { if (model is File) failedPhoto.value = true else failedRemote.value = true },
            )
            if (pendingImage.value) PhotoSkeleton(Modifier.matchParentSize())
        }
        local != null -> Image(painterResource(local), null, bounds, contentScale = ContentScale.Crop)
        illustration != null -> Image(painterResource(illustration), null, bounds, contentScale = ContentScale.Fit)
        use == PortraitUse.Article -> Unit
        placeholder != null -> placeholder(bounds)
        else -> Box(bounds.background(palette.primaryContainer), contentAlignment = Alignment.Center) {
            if (species != null && species.name.isNotBlank()) {
                Text(species.name.take(1).uppercase(), style = type.headlineLarge, color = palette.onPrimaryContainer)
            } else Icon(Icons.Outlined.Spa, null, Modifier.fillMaxSize(.55f), tint = palette.primary)
        }
    }
}

@Composable
fun ListRow(
    title: String, subtitle: String, onClick: (() -> Unit)? = null,
    trailing: ImageVector? = if (onClick == null) null else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
    tint: Color = palette.onSurfaceVariant, selected: Boolean? = null, leading: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 80.dp)
        .then(if (selected == null) Modifier else Modifier.semantics { this.selected = selected })
        .then(if (onClick == null) Modifier else Modifier.clip(shapes.medium).clickable(onClick = onClick)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        leading()
        Column(Modifier.weight(1f).padding(vertical = 14.dp)) {
            Text(title, style = type.titleMedium)
            if (subtitle.isNotBlank()) {
                Gap(4)
                Text(subtitle, color = palette.onSurfaceVariant, style = type.bodyMedium)
            }
        }
        if (trailing != null) Icon(if (selected == true) Icons.Outlined.Check else trailing, null, tint = tint)
    }
    HorizontalDivider(color = palette.outlineVariant)
}

@Composable
fun TextBlock(icon: ImageVector, title: String, body: String) {
    Gap(24)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Icon(icon, null, tint = palette.primary)
        Column {
            Text(title, style = type.titleMedium)
            Gap(6)
            Text(body, style = type.bodyLarge, color = palette.onSurfaceVariant)
        }
    }
}

@Composable
fun SecondaryAction(text: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = palette.copy(surface = palette.primaryContainer, onSurface = palette.onPrimaryContainer)
    MaterialTheme(colorScheme = colors) {
        MjAction(text, onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp), secondary = true, enabled = enabled, icon = icon)
    }
}

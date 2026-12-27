package dev.mjplants

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.mjbase.ui.MjBoundedPane
import dev.mjbase.ui.MjSkeleton
import dev.mjbase.ui.MjSkeletonBlock
import dev.mjbase.ui.MjSkeletonScope
import dev.mjbase.ui.updates.MjUpdatesOverview
import dev.mjbase.ui.updates.MjUpdatesPage

@Composable
private fun Line(fraction: Float, height: Int = 14, strong: Boolean = false) {
    MjSkeletonBlock(Modifier.fillMaxWidth(fraction).height(height.dp), highlight = strong)
}

@Composable
private fun Rows(count: Int, portraits: Boolean) {
    repeat(count) { index ->
        Row(Modifier.fillMaxWidth().height(80.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val size = if (portraits) 64.dp else 24.dp
            MjSkeletonBlock(Modifier.size(size), if (portraits) shapes.large else shapes.small)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Line(if (index % 2 == 0) .72f else .55f, 16, true)
                Line(if (index % 2 == 0) .48f else .66f, 12)
            }
        }
    }
}

@Composable
internal fun GardenSkeleton() {
    MjBoundedPane(maxWidth = 640.dp) {
        MjSkeleton("Открываем сад", Modifier.padding(20.dp), gap = 12.dp) {
            Line(.45f, 32, true)
            Line(.59f)
            MjSkeletonBlock(Modifier.fillMaxWidth().height(172.dp), shapes.extraLarge)
            Line(.45f, 22, true)
            Rows(3, portraits = true)
        }
    }
}

@Composable
internal fun CatalogSkeleton(count: Int) {
    MjSkeleton("Загружаем растения", gap = 0.dp) { Rows(count, portraits = true) }
}

@Composable
internal fun RecognitionSkeleton() {
    MjSkeleton("Определяем растение по фото", gap = 10.dp) {
        Line(.63f, 26, true)
        Line(.95f)
        Line(.37f)
        Rows(2, portraits = false)
    }
}

@Composable
internal fun PhotoSkeleton(modifier: Modifier) {
    MjSkeletonScope { MjSkeletonBlock(modifier, shapes.large, highlight = true) }
}

@Composable
internal fun ParagraphSkeleton(label: String) {
    MjSkeleton(label, gap = 9.dp) {
        Line(.94f)
        Line(.78f)
        Line(.46f)
    }
}

@Composable
internal fun ArticleSkeleton(header: Boolean) {
    MjSkeleton("Загружаем условия ухода", gap = 12.dp) {
        if (header) {
            MjSkeletonBlock(Modifier.fillMaxWidth().height(210.dp), shapes.extraLarge)
            Line(.73f, 30, true)
            Line(.46f)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(3) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Line(.72f)
                    Line(.88f, 18, true)
                }
            }
        }
        Gap(16)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MjSkeletonBlock(Modifier.size(40.dp), shapes.extraLarge)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Line(.55f, 18, true)
                Line(.95f)
                Line(.76f)
            }
        }
        Gap(4)
        MjSkeletonBlock(Modifier.fillMaxWidth().height(56.dp), shapes.medium)
    }
}

@Composable
internal fun ActionSkeleton(label: String, modifier: Modifier = Modifier) {
    MjSkeleton(label, modifier) {
        MjSkeletonBlock(Modifier.fillMaxWidth().height(56.dp), shapes.medium, highlight = true)
    }
}

@Composable
internal fun Updates(vm: GardenModel) {
    val session = vm.updates
    val state by session.state.collectAsStateWithLifecycle()
    if (state.checking) {
        MjUpdatesPage(
            MjUpdatesOverview(session.installedVersion, session.installedCode, state.release,
                state.automatic, session.backgroundEnabled, session.releasesUrl),
            vm::back, "К настройкам", session::setAutomatic,
        ) { width -> ActionSkeleton("Проверяем обновления", width) }
    } else {
        // Keep MJ Base's actual byte count, time remaining and cancel button while downloading.
        MjUpdatesPage(session, vm::back, "К настройкам")
    }
}

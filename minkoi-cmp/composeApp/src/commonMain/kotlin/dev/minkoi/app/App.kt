package dev.minkoi.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.minkoi.app.physics.MotionProfile
import dev.minkoi.app.physics.rememberMinkoiSpring2D
import dev.minkoi.app.theme.LocalMinkoiColors
import dev.minkoi.app.theme.LocalMinkoiSettings
import dev.minkoi.app.theme.LocalMotionProfile
import dev.minkoi.app.theme.LocalRenderMode
import dev.minkoi.app.theme.MinkoiRootTheme
import dev.minkoi.app.theme.RenderMode
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.roundToInt

@Composable
fun MinkoiApp(
    initialMotionProfile: MotionProfile,
    initialRenderMode: RenderMode,
    powHashPreview: String,
    onPersistMotionProfile: (MotionProfile) -> Unit,
    onPersistRenderMode: (RenderMode) -> Unit,
    onFirstFrameRendered: () -> Unit
) {
    var motionProfile by remember { mutableStateOf(initialMotionProfile) }
    var renderMode by remember { mutableStateOf(initialRenderMode) }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        onFirstFrameRendered()
    }

    MinkoiRootTheme(
        motionProfile = motionProfile,
        renderMode = renderMode,
        onSelectMotionProfile = { next ->
            motionProfile = next
            onPersistMotionProfile(next)
        },
        onSelectRenderMode = { next ->
            renderMode = next
            onPersistRenderMode(next)
        }
    ) {
        Phase2Workspace(powHashPreview = powHashPreview)
    }
}

@Composable
private fun Phase2Workspace(powHashPreview: String) {
    val colors = LocalMinkoiColors.current
    val motion = LocalMotionProfile.current
    val renderMode = LocalRenderMode.current
    val settings = LocalMinkoiSettings.current

    val springState = rememberMinkoiSpring2D(profile = motion)
    val density = LocalDensity.current
    val maxDragPx = with(density) { 125.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.backgroundTop, colors.backgroundBottom)
                )
            )
    ) {
        // Nền hào quang Skiko đa lớp làm tiền đề trực quan cho Phase 3 Liquid Glass
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.accentPrimary.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.22f, size.height * 0.22f),
                    radius = size.minDimension * 0.55f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.accentSecondary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.80f, size.height * 0.78f),
                    radius = size.minDimension * 0.60f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header trạng thái Runtime
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(colors.cardCornerRadius))
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(colors.cardCornerRadius))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "MINKOI · NATIVE WASM (PHASE 2)",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "PoW Verified: $powHashPreview · Skiko Canvas Active",
                            color = colors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.success.copy(alpha = 0.16f))
                            .border(1.dp, colors.success.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${motion.displayName.uppercase()} · ${renderMode.id.uppercase()}",
                            color = colors.success,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Khối chuyển đổi cấu hình Lò xo (Miuix vs COUI) & Chế độ hiển thị (Glass vs Blur)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsCard(
                        modifier = Modifier.weight(1f),
                        title = "VẬT LÝ LÒ XO (4.2)",
                        subtitle = "${motion.tagline} (k=${motion.stiffness.toInt()}, c=${motion.damping.toInt()})"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TogglePillButton(
                                label = "Miuix",
                                selected = motion == MotionProfile.MIUIX,
                                onClick = { settings.onSelectMotionProfile(MotionProfile.MIUIX) },
                                modifier = Modifier.weight(1f)
                            )
                            TogglePillButton(
                                label = "COUI",
                                selected = motion == MotionProfile.COUI,
                                onClick = { settings.onSelectMotionProfile(MotionProfile.COUI) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    SettingsCard(
                        modifier = Modifier.weight(1f),
                        title = "CHẾ ĐỘ ĐỒ HỌA (4.3)",
                        subtitle = renderMode.description
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TogglePillButton(
                                label = "Glass",
                                selected = renderMode == RenderMode.GLASS,
                                onClick = { settings.onSelectRenderMode(RenderMode.GLASS) },
                                modifier = Modifier.weight(1f)
                            )
                            TogglePillButton(
                                label = "Blur",
                                selected = renderMode == RenderMode.BLUR,
                                onClick = { settings.onSelectRenderMode(RenderMode.BLUR) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Sân thử nghiệm Hooke's Law Spring kéo thả trực tiếp
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(colors.cardCornerRadius))
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(colors.cardCornerRadius))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "PHÒNG THÍ NGHIỆM HOOKE SPRING SOLVER",
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Kéo khối tròn bên dưới theo mọi hướng rồi thả tay, hoặc nhấn Xung lực để so sánh Miuix vs COUI.",
                                color = colors.textMuted,
                                fontSize = 12.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(colors.pillCornerRadius))
                                .background(colors.accentPrimary.copy(alpha = 0.22f))
                                .border(1.dp, colors.accentPrimary.copy(alpha = 0.65f), RoundedCornerShape(colors.pillCornerRadius))
                                .clickable { springState.impulse(vx = 2400f, vy = -1100f) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Bắn xung lực",
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Vùng tương tác kéo thả 2D
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0x66050812))
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val knobCenter = center + springState.offset

                            drawCircle(
                                color = colors.borderSubtle,
                                radius = 14.dp.toPx(),
                                center = center
                            )
                            drawLine(
                                color = colors.accentPrimary.copy(alpha = 0.65f),
                                start = center,
                                end = knobCenter,
                                strokeWidth = 2.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = springState.offset.x.roundToInt(),
                                        y = springState.offset.y.roundToInt()
                                    )
                                }
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(colors.accentPrimary, colors.accentSecondary)
                                    )
                                )
                                .border(2.dp, colors.borderSpecular, CircleShape)
                                .pointerInput(maxDragPx) {
                                    detectDragGestures(
                                        onDragStart = { springState.startDrag() },
                                        onDragEnd = { springState.releaseTo(Offset.Zero) },
                                        onDragCancel = { springState.releaseTo(Offset.Zero) },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            springState.dragBy(dragAmount, maxDragPx)
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "KÉO THẢ",
                                    color = Color(0xFF060913),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = motion.displayName,
                                    color = Color(0xCC060913),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Thông số vật lý theo thời gian thực
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x55060A14))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TelemetryItem("Độ lệch X/Y", "${springState.offset.x.roundToInt()} / ${springState.offset.y.roundToInt()} px")
                        TelemetryItem("Vận tốc Vx", "${springState.velocityX.roundToInt()} px/s")
                        TelemetryItem("Lực hồi phục |F|", "${springState.lastForceMagnitude.roundToInt()}")
                        TelemetryItem("Thông số", "k=${motion.stiffness.toInt()} · c=${motion.damping.toInt()}")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Phase 1 & 2 đã sẵn sàng — Phase 3 sẽ gắn thanh Tab Liquid Glass (io.github.kyant0:backdrop) ngay trên cây đồ họa Skiko này.",
                    color = colors.textMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalMinkoiColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(colors.cardCornerRadius))
            .background(colors.surfaceCard)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(colors.cardCornerRadius))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = subtitle,
                color = colors.textMuted,
                fontSize = 11.sp
            )
        }
        content()
    }
}

@Composable
private fun TogglePillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMinkoiColors.current
    val shape = RoundedCornerShape(colors.pillCornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.accentPrimary.copy(alpha = 0.24f) else Color(0x33FFFFFF))
            .border(
                width = 1.dp,
                color = if (selected) colors.accentPrimary else colors.borderSubtle,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TelemetryItem(label: String, value: String) {
    val colors = LocalMinkoiColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, color = colors.textMuted, fontSize = 10.sp)
        Text(text = value, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

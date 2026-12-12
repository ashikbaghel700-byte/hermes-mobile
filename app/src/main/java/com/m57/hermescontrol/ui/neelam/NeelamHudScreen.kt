package com.m57.hermescontrol.ui.neelam

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m57.hermescontrol.theme.NeelamBg
import com.m57.hermescontrol.theme.NeelamBlue
import com.m57.hermescontrol.theme.NeelamCallBorder
import com.m57.hermescontrol.theme.NeelamCyan
import com.m57.hermescontrol.theme.NeelamEmerald
import com.m57.hermescontrol.theme.NeelamGridLine
import com.m57.hermescontrol.theme.NeelamPink
import com.m57.hermescontrol.theme.NeelamRadialGlow
import com.m57.hermescontrol.theme.NeelamSilver
import com.m57.hermescontrol.theme.NeelamStatusOffline
import com.m57.hermescontrol.theme.NeelamSurface
import com.m57.hermescontrol.theme.NeelamSurfaceBorder
import com.m57.hermescontrol.theme.NeelamText
import com.m57.hermescontrol.theme.NeelamTextMuted
import kotlinx.coroutines.launch

private val HudShape = RoundedCornerShape(16.dp)
private val PillShape = RoundedCornerShape(20.dp)

@Composable
fun NeelamHudScreen(hermesConnected: Boolean = true) {
    val vm: NeelamHudViewModel = viewModel()
    val connected by vm.hermesConnected.collectAsStateWithLifecycle()
    val companionState by vm.companionState.collectAsStateWithLifecycle()
    val transcript by vm.transcript.collectAsStateWithLifecycle()
    val voiceState by vm.voiceState.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val aiBrief by vm.aiBrief.collectAsStateWithLifecycle()
    val aiBriefLoading by vm.aiBriefLoading.collectAsStateWithLifecycle()
    val report = remember(tasks) { NeelamDailyReport.buildLocalReport(tasks) }
    var showAddTask by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    val isConnected = connected && hermesConnected
    val context = LocalContext.current
    val micPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) vm.onMicClick() else vm.onPermissionDenied()
        }
    val onMicClick = {
        val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        if (granted) vm.onMicClick() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    val onPetTap = {
        if (vm.hasMicPermission()) vm.onPetTap() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openDrawer: () -> Unit = { scope.launch { drawerState.animateTo(DrawerValue.Open, anim = tween(250)) } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "BUSINESS DASHBOARD",
                        color = NeelamText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.2.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    DrawerItem(Icons.Filled.AccountBalance, "Finance & Invoices") { openDrawer() }
                    DrawerItem(Icons.Filled.Work, "Career & Jobs") { openDrawer() }
                    DrawerItem(Icons.Filled.Insights, "Daily Report") {
                        showReport = true
                        scope.launch { drawerState.animateTo(DrawerValue.Closed, anim = tween(250)) }
                    }
                    DrawerItem(Icons.Filled.Add, "Task Queue") { openDrawer() }
                }
            }
        },
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .background(NeelamBg),
        ) {
            Canvas(Modifier.fillMaxSize()) { drawHudGrid() }

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TopBar(onMenu = openDrawer)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AgentsCard(Modifier.weight(1f))
                    HermesStatusCard(Modifier.weight(1f), connected = isConnected)
                }

                MiddleBand()

                VoiceControlBar(
                    transcript = transcript,
                    state = voiceState,
                    connected = isConnected,
                    onMic = onMicClick,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TodoCard(
                        modifier = Modifier.weight(1f),
                        tasks = tasks,
                        onAdd = { showAddTask = true },
                        onRun = vm::runTask,
                        onRetry = vm::retryTask,
                        onDelete = vm::deleteTask,
                    )
                    NotesCard(Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
            }

            if (showAddTask) {
                TaskAddDialog(
                    onDismiss = { showAddTask = false },
                    onAdd = { title, agent ->
                        vm.addTask(title, agent)
                        showAddTask = false
                    },
                )
            }

            if (showReport) {
                DailyReportDialog(
                    report = report,
                    aiBrief = aiBrief,
                    loading = aiBriefLoading,
                    onGenerateAi = vm::generateAiBrief,
                    onReadAloud = vm::readAloud,
                    onCopy = { copyToClipboard(context, report.markdown) },
                    onShare = { shareReport(context, report.markdown) },
                    onDismiss = { showReport = false },
                )
            }

            NeelamCompanionPet(
                state = companionState,
                hermesConnected = isConnected,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                onTap = onPetTap,
            )
        }
    }
}

@Composable
private fun TopBar(onMenu: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Menu,
                contentDescription = "Business Dashboard",
                tint = NeelamText,
                modifier = Modifier.size(22.dp).clickable { onMenu() },
            )
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = "Neelam",
                tint = NeelamCyan,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "NEELAM AI ASSISTANT",
                color = NeelamText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.2.sp,
            )
        }
    }
}

@Composable
private fun AgentsCard(modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(NeelamSurface, HudShape)
                .border(1.dp, NeelamSurfaceBorder, HudShape)
                .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "AI AGENTS & WORKFLOWS",
                color = NeelamText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
            )
            MiniAgent("Chief of Staff", "Task queue & daily brief", NeelamCyan)
            MiniAgent("Business & Career", "Leads, jobs & workflows", NeelamEmerald)
        }
    }
}

@Composable
private fun MiniAgent(
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier =
                Modifier
                    .size(24.dp)
                    .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, color = NeelamText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = NeelamTextMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun HermesStatusCard(
    modifier: Modifier = Modifier,
    connected: Boolean = true,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(NeelamSurface, HudShape)
                .border(1.dp, NeelamSurfaceBorder, HudShape)
                .padding(14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RadarBadge()
            Text(
                text = if (connected) "Hermes is online" else "Hermes is offline",
                color = NeelamText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (connected) "Connected • Local Gateway" else "Reconnecting to gateway...",
                color = NeelamTextMuted,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RadarBadge() {
    Canvas(Modifier.size(58.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val base = 22f
        drawCircle(NeelamCyan.copy(alpha = 0.18f), radius = base, center = Offset(cx, cy))
        drawCircle(NeelamCyan.copy(alpha = 0.32f), radius = base * 1.7f, center = Offset(cx, cy))
        drawCircle(NeelamCyan.copy(alpha = 0.45f), radius = base * 2.4f, center = Offset(cx, cy))
        drawCircle(NeelamEmerald, radius = 4f, center = Offset(cx, cy))
    }
}

@Composable
private fun MiddleBand() {
    val transition = rememberInfiniteTransition(label = "neelam")
    val breath by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "breath",
    )
    val glow by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "glow",
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1.15f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircuitPill("CHARACTER", NeelamPink, Modifier.animateGlow(glow))
            CircuitPill("SETTINGS", NeelamSilver, Modifier)
            CircuitPill("SESSIONS", NeelamEmerald, Modifier)
        }
        Canvas(
            modifier =
                Modifier
                    .weight(0.55f)
                    .fillMaxHeight(),
        ) {
            val y1 = size.height * 0.22f
            val y2 = size.height * 0.5f
            val y3 = size.height * 0.78f
            drawTrace(Offset(0f, y1), Offset(size.width * 0.9f, y2), NeelamPink)
            drawTrace(Offset(0f, y2), Offset(size.width, y2), NeelamSilver)
            drawTrace(Offset(0f, y3), Offset(size.width * 0.8f, y2), NeelamEmerald)
        }
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .offset(y = -(breath * 4).dp),
            contentAlignment = Alignment.Center,
        ) {
            HologramCanvas(alpha = glow)
            Spacer(Modifier.height(10.dp))
            Box(
                modifier =
                    Modifier
                        .border(1.5.dp, NeelamCallBorder, PillShape)
                        .background(NeelamSurface, PillShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Filled.Call,
                        contentDescription = null,
                        tint = NeelamCyan,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "CALL NEELAM",
                        color = NeelamText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun CircuitPill(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(NeelamSurface, PillShape)
                .border(1.dp, NeelamSurfaceBorder, PillShape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
        )
        Text(
            text = label,
            color = NeelamText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
        )
    }
}

@Composable
private fun HologramCanvas(alpha: Float) {
    Canvas(Modifier.fillMaxSize()) {
        val s = size.minDimension / 240f
        val cx = size.width / 2f
        val cy = size.height / 2f + 12f * s
        drawCircle(
            brush =
                Brush.radialGradient(
                    colors = listOf(NeelamCyan.copy(alpha = 0.22f * alpha), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = 120f * s,
                ),
            radius = 130f * s,
            center = Offset(cx, cy),
        )
        drawCircle(NeelamCyan.copy(alpha = 0.10f * alpha), radius = 78f * s, center = Offset(cx, cy))
        drawCircle(NeelamCyan.copy(alpha = 0.08f * alpha), radius = 112f * s, center = Offset(cx, cy))

        val shoulderPath =
            Path().apply {
                moveTo(-72f * s, 128f * s)
                quadraticTo(-74f * s, 48f * s, -30f * s, 24f * s)
                quadraticTo(0f, 10f * s, 30f * s, 24f * s)
                quadraticTo(74f * s, 48f * s, 72f * s, 128f * s)
                close()
            }
        drawPath(shoulderPath, NeelamCyan.copy(alpha = 0.10f * alpha))
        drawPath(
            shoulderPath,
            NeelamCyan.copy(alpha = 0.28f * alpha),
            style = Stroke(width = 1.4f * s),
        )
        drawCircle(NeelamCyan.copy(alpha = 0.20f * alpha), radius = 26f * s, center = Offset(cx, 42f * s))
        drawCircle(NeelamCyan.copy(alpha = 0.55f * alpha), radius = 3f * s, center = Offset(cx, 42f * s))
        drawArc(
            color = NeelamCyan.copy(alpha = 0.25f * alpha),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - 42f * s, 12f * s),
            size = Size(84f * s, 84f * s),
            style = Stroke(width = 1.1f * s),
        )
    }
}

private fun DrawScope.drawTrace(
    from: Offset,
    to: Offset,
    color: androidx.compose.ui.graphics.Color,
) {
    val mid = Offset((from.x + to.x) / 2f, from.y)
    val path =
        Path().apply {
            moveTo(from.x, from.y)
            quadraticTo(mid.x, mid.y, to.x, to.y)
        }
    drawPath(path, color.copy(alpha = 0.55f), style = Stroke(width = 1.4f))
    drawCircle(color.copy(alpha = 0.9f), radius = 2.2f, center = to)
}

private fun Modifier.animateGlow(alpha: Float): Modifier = this

@Composable
private fun NotesCard(modifier: Modifier = Modifier) {
    NeelamCard(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("NOTES", color = NeelamText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "New note",
                    tint = NeelamCyan,
                    modifier = Modifier.size(14.dp),
                )
                Text("New", color = NeelamCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier =
                    Modifier
                        .size(20.dp)
                        .background(NeelamEmerald.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("0", color = NeelamEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Text("notes", color = NeelamTextMuted, fontSize = 10.sp)
        }
        Spacer(Modifier.height(14.dp))
        Text("Your notebook", color = NeelamText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text("Tap New to write an idea", color = NeelamTextMuted, fontSize = 10.sp)
    }
}

@Composable
private fun DrawerItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = NeelamCyan, modifier = Modifier.size(20.dp))
        Text(label, color = NeelamText, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = NeelamTextMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
internal fun NeelamCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(NeelamSurface, HudShape)
                .border(1.dp, NeelamSurfaceBorder, HudShape)
                .padding(14.dp),
        content = content,
    )
}

@Composable
private fun VoiceControlBar(
    transcript: String,
    state: CompanionState,
    connected: Boolean,
    onMic: () -> Unit,
) {
    val label =
        when {
            !connected -> "Hermes offline"
            transcript.isNotBlank() -> transcript
            state == CompanionState.LISTENING -> "Listening..."
            state == CompanionState.THINKING -> "Thinking..."
            state == CompanionState.SPEAKING -> "Speaking..."
            else -> "Voice ready"
        }
    val tint = if (connected) state.aura else NeelamStatusOffline

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(NeelamSurface)
                    .border(1.dp, tint.copy(alpha = 0.8f), CircleShape)
                    .clickable(onClick = onMic),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (state == CompanionState.SPEAKING) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (state == CompanionState.SPEAKING) "Barge-in" else "Start listening",
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            color = NeelamTextMuted,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun DrawScope.drawHudGrid() {
    val step = 24f
    var x = step % size.width
    while (x < size.width) {
        drawLine(NeelamGridLine, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step % size.height
    while (y < size.height) {
        drawLine(NeelamGridLine, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
    val glowBrush =
        Brush.radialGradient(
            colors = listOf(NeelamRadialGlow, NeelamBg),
            center = Offset(size.width * 0.5f, size.height * 0.38f),
            radius = size.minDimension * 0.75f,
        )
    drawRect(brush = glowBrush)
}

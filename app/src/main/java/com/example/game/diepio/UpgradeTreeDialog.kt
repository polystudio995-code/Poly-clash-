package com.example.game.diepio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FredokaFont
import com.example.ui.theme.TitanOneFont

private enum class TreeBranchFilter(val label: String) {
    ALL("ALL"),
    CLASSIC("CLASSIC"),
    ORIGINAL("NEW 20")
}

/**
 * Interactive Evolution Tree dialog displaying all 73 tanks (53 classic/Apex + 20 new original tanks)
 * across left-to-right tier columns (Lv 1 -> Lv 15 -> Lv 30 -> Lv 45 -> Lv 60 Apex).
 *
 * Clicking any tank node dynamically:
 * 1. Highlights the active lineage path from base Tank through the selected tank to its future evolutions.
 * 2. Dims unrelated branches (or hides them in PATH ONLY mode) to eliminate clutter.
 * 3. Displays tappable chips for direct parent(s) and direct next-tier upgrades in the inspector panel.
 */
@Composable
fun UpgradeTreeDialog(
    currentTank: TankClass,
    fillColor: Int,
    strokeColor: Int,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var inspectedTank by remember(currentTank) { mutableStateOf(currentTank) }
    var pathOnlyMode by remember { mutableStateOf(false) }
    var branchFilter by remember { mutableStateOf(TreeBranchFilter.ALL) }

    val pathInfo = remember(inspectedTank) { TankRegistry.getEvolutionPath(inspectedTank.id) }
    val inspectedParents = remember(inspectedTank) { inspectedTank.parents() }
    val inspectedChildren = remember(inspectedTank) { inspectedTank.directChildren() }

    val lineageOrder = remember {
        mapOf(
            TankLineage.STARTER to 0,
            TankLineage.CLASSIC to 1,
            TankLineage.GRAVITY to 2,
            TankLineage.CHRONO to 3,
            TankLineage.PHASE to 4,
            TankLineage.CONSTRUCTOR to 5,
            TankLineage.ANCHOR to 6
        )
    }

    val tierColumns = remember(pathOnlyMode, branchFilter, pathInfo) {
        val visibleBase = TankClass.entries.filter { cls ->
            val matchesFilter = when (branchFilter) {
                TreeBranchFilter.ALL -> true
                TreeBranchFilter.CLASSIC -> !cls.lineage.isOriginal
                TreeBranchFilter.ORIGINAL -> cls.tier == 1 || cls.lineage.isOriginal
            }
            val matchesPath = !pathOnlyMode || pathInfo.contains(cls.id)
            matchesFilter && matchesPath
        }
        val visibleIds = visibleBase.map { it.id }.toSet()
        val columns = listOf(
            Triple(1, "LV 1", "BASE"),
            Triple(15, "LV 15", "CORE"),
            Triple(30, "LV 30", "SPEC"),
            Triple(45, "LV 45", "MASTER"),
            Triple(60, "LV 60", "APEX")
        ).map { (tier, title, subtitle) ->
            val nodes = visibleBase
                .filter { it.tier == tier }
                .sortedWith(
                    compareBy<TankClass> {
                        if (pathOnlyMode) 0 else if (pathInfo.contains(it.id)) 0 else 1
                    }.thenBy { lineageOrder[it.lineage] ?: 99 }
                )
            TierColumnData(tier, title, subtitle, nodes)
        }.filter { it.nodes.isNotEmpty() }
        columns to visibleIds
    }

    val columns = tierColumns.first
    val visibleIdSet = tierColumns.second

    val nodeBounds = remember { mutableStateMapOf<String, Rect>() }
    var boardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA0A0D12))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF181D26),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.5.dp, Color(0xFF3A4457)),
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ── Top Header + View Controls ──────────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF222936))
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "EVOLUTION TREE (${TankClass.entries.size})",
                            fontFamily = TitanOneFont,
                            fontSize = 15.sp,
                            color = Color(0xFF43FF91),
                            maxLines = 1
                        )
                        TreeFilterChip(
                            label = if (pathOnlyMode) "PATH ONLY" else "SHOW ALL",
                            active = pathOnlyMode,
                            activeColor = Color(0xFFFFE869),
                            testTag = "tree_mode_toggle",
                            onClick = { pathOnlyMode = !pathOnlyMode }
                        )
                        for (filter in TreeBranchFilter.entries) {
                            TreeFilterChip(
                                label = filter.label,
                                active = branchFilter == filter,
                                activeColor = when (filter) {
                                    TreeBranchFilter.ORIGINAL -> Color(0xFFE040FB)
                                    TreeBranchFilter.CLASSIC -> Color(0xFF00E5FF)
                                    TreeBranchFilter.ALL -> Color(0xFF43FF91)
                                },
                                testTag = "tree_filter_${filter.name.lowercase()}",
                                onClick = { branchFilter = filter }
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("tree_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close evolution tree",
                            tint = Color.White
                        )
                    }
                }

                // ── Selected Tank Inspector & Tappable Direct Next-Tier Chips ───
                InspectorHeaderPanel(
                    inspectedTank = inspectedTank,
                    currentTank = currentTank,
                    parents = inspectedParents,
                    children = inspectedChildren,
                    fillColor = fillColor,
                    strokeColor = strokeColor,
                    onSelectTank = { inspectedTank = it }
                )

                // ── Compact Legend Row ──────────────────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF141820))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LegendDot(Color(0xFFFFFFFF), "YOU")
                    LegendDot(Color(0xFFFFE869), "SELECTED")
                    LegendDot(Color(0xFF00E5FF), "ACTIVE PATH")
                    LegendDot(Color(0xFF43FF91), "NEXT UPGRADE")
                    LegendDot(Color(0xFFE040FB), "NEW 20 LINEAGE")
                }

                // ── Interactive Layered Evolution Graph (Horizontal + Vertical) ─
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF11151C))
                ) {
                    val isCompact = maxWidth < 600.dp
                    val nodeWidth: Dp = if (isCompact) 88.dp else 102.dp
                    val nodeHeight: Dp = if (isCompact) 72.dp else 78.dp
                    val colGap: Dp = if (isCompact) 36.dp else 48.dp

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(hScroll)
                            .verticalScroll(vScroll)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .onGloballyPositioned { boardCoords = it }
                    ) {
                        // Curved Bezier connector arrows behind all tank nodes
                        Canvas(
                            modifier = Modifier.matchParentSize()
                        ) {
                            val edges = TankRegistry.allEdges.filter {
                                it.fromId in visibleIdSet && it.toId in visibleIdSet
                            }
                            val path = Path()

                            // First pass: dimmed unrelated edges
                            for (edge in edges) {
                                if (pathInfo.isEdgeHighlighted(edge.fromId, edge.toId)) continue
                                if (pathOnlyMode) continue
                                val fromRect = nodeBounds[edge.fromId] ?: continue
                                val toRect = nodeBounds[edge.toId] ?: continue
                                val sx = fromRect.right
                                val sy = fromRect.center.y
                                val ex = toRect.left
                                val ey = toRect.center.y
                                val cx = (sx + ex) * 0.5f
                                path.reset()
                                path.moveTo(sx, sy)
                                path.cubicTo(cx, sy, cx, ey, ex, ey)
                                drawPath(
                                    path = path,
                                    color = Color(0xFF607089).copy(alpha = 0.14f),
                                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }

                            // Second pass: glowing highlighted evolution path edges
                            for (edge in edges) {
                                if (!pathInfo.isEdgeHighlighted(edge.fromId, edge.toId)) continue
                                val fromRect = nodeBounds[edge.fromId] ?: continue
                                val toRect = nodeBounds[edge.toId] ?: continue
                                val sx = fromRect.right
                                val sy = fromRect.center.y
                                val ex = toRect.left
                                val ey = toRect.center.y
                                val cx = (sx + ex) * 0.5f
                                val edgeColor = when {
                                    edge.fromId == inspectedTank.id -> Color(0xFF43FF91)
                                    edge.toId == inspectedTank.id -> Color(0xFFFFE869)
                                    edge.toId in pathInfo.descendantIds -> Color(0xFF69F0AE).copy(alpha = 0.85f)
                                    else -> Color(0xFF00E5FF).copy(alpha = 0.9f)
                                }
                                path.reset()
                                path.moveTo(sx, sy)
                                path.cubicTo(cx, sy, cx, ey, ex, ey)
                                // Subtle outer glow
                                drawPath(
                                    path = path,
                                    color = edgeColor.copy(alpha = 0.25f),
                                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawPath(
                                    path = path,
                                    color = edgeColor,
                                    style = Stroke(
                                        width = if (edge.isPrimary) 2.8.dp.toPx() else 2.0.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                )
                            }
                        }

                        // Tier columns laid out left-to-right
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(colGap),
                            verticalAlignment = Alignment.Top
                        ) {
                            for (col in columns) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Sticky-look tier pill header
                                    Surface(
                                        color = if (col.tier == 60) Color(0xFF3E2F10) else Color(0xFF232B3A),
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (col.tier == 60) Color(0xFFFFD54F) else Color(0xFF3D4B63)
                                        ),
                                        modifier = Modifier.width(nodeWidth)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "${col.title} · ${col.subtitle}",
                                                fontFamily = FredokaFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 8.5.sp,
                                                color = if (col.tier == 60) Color(0xFFFFE869) else Color(0xFFE2E8F0),
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "${col.nodes.size} tank${if (col.nodes.size == 1) "" else "s"}",
                                                fontFamily = FredokaFont,
                                                fontSize = 7.5.sp,
                                                color = Color(0xFF94A3B8),
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // Tank nodes in this tier
                                    for (cls in col.nodes) {
                                        val isSelected = cls == inspectedTank
                                        val isCurrent = cls == currentTank
                                        val isDirectParent = cls.id in pathInfo.directParentIds
                                        val isDirectChild = cls.id in pathInfo.directChildIds
                                        val isAncestor = cls.id in pathInfo.ancestorIds
                                        val isDescendant = cls.id in pathInfo.descendantIds
                                        val isOnPath = isSelected || isAncestor || isDescendant
                                        val targetAlpha = if (isOnPath || pathOnlyMode) 1f else 0.19f
                                        val animatedAlpha by animateFloatAsState(
                                            targetValue = targetAlpha,
                                            animationSpec = tween(durationMillis = 180),
                                            label = "node_alpha"
                                        )

                                        TreeTankNode(
                                            tankClass = cls,
                                            width = nodeWidth,
                                            height = nodeHeight,
                                            fillColor = fillColor,
                                            strokeColor = strokeColor,
                                            isSelected = isSelected,
                                            isCurrent = isCurrent,
                                            isDirectParent = isDirectParent,
                                            isDirectChild = isDirectChild,
                                            isAncestor = isAncestor,
                                            isDescendant = isDescendant,
                                            nodeAlpha = animatedAlpha,
                                            onPositioned = { coords ->
                                                val root = boardCoords
                                                if (root != null && coords.isAttached && root.isAttached) {
                                                    nodeBounds[cls.id] = root.localBoundingBoxOf(coords, clipBounds = false)
                                                }
                                            },
                                            onClick = { inspectedTank = cls }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class TierColumnData(
    val tier: Int,
    val title: String,
    val subtitle: String,
    val nodes: List<TankClass>
)

@Composable
private fun TreeTankNode(
    tankClass: TankClass,
    width: Dp,
    height: Dp,
    fillColor: Int,
    strokeColor: Int,
    isSelected: Boolean,
    isCurrent: Boolean,
    isDirectParent: Boolean,
    isDirectChild: Boolean,
    isAncestor: Boolean,
    isDescendant: Boolean,
    nodeAlpha: Float,
    onPositioned: (LayoutCoordinates) -> Unit,
    onClick: () -> Unit
) {
    val badgeText = when {
        isSelected && isCurrent -> "YOU · SEL"
        isSelected -> "SELECTED"
        isCurrent -> "YOU"
        isDirectChild -> "NEXT"
        isDirectParent -> "FROM"
        isAncestor -> "PATH"
        isDescendant -> if (tankClass.tier == 60) "APEX" else "FUTURE"
        tankClass.lineage.isOriginal -> tankClass.lineage.label.uppercase()
        else -> tankClass.roleTag
    }

    val borderColor = when {
        isSelected -> Color(0xFFFFE869)
        isCurrent -> Color.White
        isDirectChild -> Color(0xFF43FF91)
        isDirectParent -> Color(0xFF00E5FF)
        isDescendant -> Color(0xFF69F0AE).copy(alpha = 0.8f)
        isAncestor -> Color(0xFF4DD0E1).copy(alpha = 0.8f)
        tankClass.lineage.isOriginal -> Color(tankClass.lineage.accentHex).copy(alpha = 0.7f)
        else -> Color(0xFF475569)
    }

    val borderWidth = when {
        isSelected -> 3.dp
        isDirectChild || isDirectParent || isCurrent -> 2.4.dp
        else -> 1.4.dp
    }

    Column(
        modifier = Modifier
            .width(width)
            .height(height)
            .graphicsLayer { alpha = nodeAlpha }
            .onGloballyPositioned(onPositioned)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(tankClass.cardColor))
            .border(borderWidth, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 3.dp)
            .testTag("tree_tank_${tankClass.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (tankClass.lineage.isOriginal) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(tankClass.lineage.accentHex))
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = badgeText,
                fontSize = 6.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FredokaFont,
                color = Color(0xFF1A202C),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Canvas(modifier = Modifier.size(34.dp)) {
            drawIntoCanvas { c ->
                drawTankPreviewOnCompose(
                    canvas = c.nativeCanvas,
                    cx = size.width * 0.48f,
                    cy = size.height * 0.50f,
                    radius = size.minDimension * 0.24f,
                    tankClass = tankClass,
                    angleDeg = -20f,
                    tankColor = fillColor,
                    strokeColor = strokeColor
                )
            }
        }
        Text(
            text = tankClass.displayName,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FredokaFont,
            color = Color(0xFF111827),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun InspectorHeaderPanel(
    inspectedTank: TankClass,
    currentTank: TankClass,
    parents: List<TankClass>,
    children: List<TankClass>,
    fillColor: Int,
    strokeColor: Int,
    onSelectTank: (TankClass) -> Unit
) {
    Surface(
        color = Color(0xFF1D2430),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(inspectedTank.cardColor))
                        .border(2.dp, Color(inspectedTank.lineage.accentHex), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(36.dp)) {
                        drawIntoCanvas { c ->
                            drawTankPreviewOnCompose(
                                canvas = c.nativeCanvas,
                                cx = size.width * 0.48f,
                                cy = size.height * 0.5f,
                                radius = size.minDimension * 0.25f,
                                tankClass = inspectedTank,
                                angleDeg = -18f,
                                tankColor = fillColor,
                                strokeColor = strokeColor
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(inspectedTank.lineage.accentHex))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = if (inspectedTank.lineage.isOriginal) "NEW · ${inspectedTank.lineage.label.uppercase()}" else inspectedTank.lineage.label.uppercase(),
                                fontFamily = FredokaFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 7.5.sp,
                                color = if (inspectedTank.lineage == TankLineage.CLASSIC) Color.White else Color(0xFF101318)
                            )
                        }
                        Text(
                            text = "${inspectedTank.displayName}  ·  Lv ${inspectedTank.tier}${if (inspectedTank == currentTank) "  (YOU)" else ""}",
                            fontFamily = FredokaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${inspectedTank.primarySummary}  •  ${inspectedTank.secondarySummary}",
                        fontFamily = FredokaFont,
                        fontSize = 8.4.sp,
                        color = Color(0xFFFFE869),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Move: ${inspectedTank.movementSummary}  •  DMG ${"%.1f".format(inspectedTank.stats.bulletDamage)}x · SPD ${"%.1f".format(inspectedTank.stats.bulletSpeed)}x · RLD ${"%.1f".format(inspectedTank.stats.reloadRatio)}x · FOV ${"%.2f".format(inspectedTank.stats.fovMultiplier)}x",
                        fontFamily = FredokaFont,
                        fontSize = 8.sp,
                        color = Color(0xFF6CF0EC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Tappable quick-jump chips for Direct Parents and Direct Next-Tier Upgrades
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (parents.isNotEmpty()) {
                    Text(
                        text = "FROM:",
                        fontFamily = FredokaFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        color = Color(0xFF00E5FF)
                    )
                    for (p in parents) {
                        JumpChip(label = p.displayName, borderColor = Color(0xFF00E5FF)) {
                            onSelectTank(p)
                        }
                    }
                }
                if (parents.isNotEmpty() && children.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color(0xFF64748B),
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = if (children.isEmpty()) "MAX APEX TIER" else "NEXT (LV ${children.first().tier}):",
                    fontFamily = FredokaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    color = if (children.isEmpty()) Color(0xFFFFD54F) else Color(0xFF43FF91)
                )
                for (c in children) {
                    JumpChip(
                        label = c.displayName,
                        borderColor = if (c.lineage.isOriginal) Color(c.lineage.accentHex) else Color(0xFF43FF91)
                    ) {
                        onSelectTank(c)
                    }
                }
            }
        }
    }
}

@Composable
private fun JumpChip(label: String, borderColor: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF2B3445))
            .border(1.2.dp, borderColor, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun TreeFilterChip(
    label: String,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) activeColor else Color(0xFF333D4F))
            .border(1.dp, if (active) Color.White else Color(0xFF4C5970), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            color = if (active) Color(0xFF101318) else Color(0xFFE2E8F0),
            maxLines = 1
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontFamily = FredokaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 8.sp,
            color = Color(0xFFCBD5E1),
            maxLines = 1
        )
    }
}

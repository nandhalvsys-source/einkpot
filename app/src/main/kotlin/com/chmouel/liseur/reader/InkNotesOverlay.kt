package com.chmouel.liseur.reader

import android.content.Context
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

internal data class InkStroke(
    val colorArgb: Int,
    val widthPx: Float,
    val points: List<Offset>,
)

private object InkNoteStore {
    private const val PREFS = "ink_notes"

    fun load(context: Context, key: String): List<InkStroke> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val color = obj.getInt("c")
                    val width = obj.getDouble("w").toFloat()
                    val ptsArr = obj.getJSONArray("p")
                    val pts = buildList {
                        for (j in 0 until ptsArr.length() step 2) {
                            add(Offset(ptsArr.getDouble(j).toFloat(), ptsArr.getDouble(j + 1).toFloat()))
                        }
                    }
                    if (pts.isNotEmpty()) add(InkStroke(color, width, pts))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, key: String, strokes: List<InkStroke>) {
        val arr = JSONArray()
        strokes.forEach { stroke ->
            val pts = JSONArray()
            stroke.points.forEach {
                pts.put(it.x.toDouble())
                pts.put(it.y.toDouble())
            }
            arr.put(
                JSONObject().apply {
                    put("c", stroke.colorArgb)
                    put("w", stroke.widthPx.toDouble())
                    put("p", pts)
                },
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(key, arr.toString())
            .apply()
    }
}

private val INK_COLORS = listOf(
    Color(0xFF111111),
    Color(0xFFE11D48),
    Color(0xFF2563EB),
    Color(0xFF10B981),
    Color(0xFFFFFFFF),
)

/**
 * Full-screen handwriting / stylus sketch note overlay keyed to [noteKey].
 * Saves strokes automatically via standard Android SharedPreferences + JSON.
 */
@Composable
internal fun InkNotesOverlay(
    noteKey: String,
    subtitle: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val strokes = remember(noteKey) {
        mutableStateListOf<InkStroke>().apply {
            addAll(InkNoteStore.load(context, noteKey))
        }
    }
    var activePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var penColor by remember { mutableStateOf(INK_COLORS[1]) }
    var penWidth by remember { mutableFloatStateOf(6f) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.88f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Toolbar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Handwriting Note", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        if (strokes.isNotEmpty()) {
                            strokes.removeAt(strokes.lastIndex)
                            InkNoteStore.save(context, noteKey, strokes)
                        }
                    },
                    enabled = strokes.isNotEmpty(),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = {
                        strokes.clear()
                        InkNoteStore.save(context, noteKey, strokes)
                    },
                    enabled = strokes.isNotEmpty(),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear")
                }
                Spacer(Modifier.size(4.dp))
                Button(onClick = {
                    InkNoteStore.save(context, noteKey, strokes)
                    onDismiss()
                }) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Done")
                }
            }

            // Pen Colors & Widths
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    INK_COLORS.forEach { c ->
                        val selected = c == penColor
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .background(c, CircleShape)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable { penColor = c },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(4f to "S", 8f to "M", 14f to "L").forEach { (w, label) ->
                        val selected = penWidth == w
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                                    MaterialTheme.shapes.small,
                                )
                                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
                                .clickable { penWidth = w },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Drawing Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(penColor, penWidth) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePoints = listOf(start)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activePoints = activePoints + change.position
                            },
                            onDragEnd = {
                                if (activePoints.isNotEmpty()) {
                                    strokes.add(InkStroke(penColor.toArgb(), penWidth, activePoints))
                                    InkNoteStore.save(context, noteKey, strokes)
                                }
                                activePoints = emptyList()
                            },
                            onDragCancel = { activePoints = emptyList() },
                        )
                    },
            ) {
                fun drawStroke(color: Color, width: Float, pts: List<Offset>) {
                    if (pts.isEmpty()) return
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) {
                            lineTo(pts[i].x, pts[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                strokes.forEach { s -> drawStroke(Color(s.colorArgb), s.widthPx, s.points) }
                if (activePoints.isNotEmpty()) {
                    drawStroke(penColor, penWidth, activePoints)
                }
            }
        }
    }
}

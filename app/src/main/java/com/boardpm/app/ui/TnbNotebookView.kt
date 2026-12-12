package com.boardpm.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boardpm.app.tnb.NoteDuration
import com.boardpm.app.tnb.ScoreBeat
import com.boardpm.app.tnb.ScoreMeasure
import com.boardpm.app.tnb.TabBeat
import com.boardpm.app.tnb.TabMeasure
import com.boardpm.app.tnb.TnbBlock
import com.boardpm.app.tnb.TnbClef
import com.boardpm.app.tnb.TnbDocument
import com.boardpm.app.tnb.TnbInstrument
import java.io.File
import kotlin.math.max

private val NbCardBg = Color(0xFF141414)
private val NbCardBorder = Color(0xFF333333)
private val NbTextPrimary = Color(0xFFF2F2F2)
private val NbTextMuted = Color(0xFF9E9E9E)
private val NbAccent = Color(0xFFE67E22)
private val NbError = Color(0xFFFF5252)
private val NbErrorBg = Color(0xFF1E1212)
private val NbStaffLine = Color(0xFF5A5A5A)

@Composable
fun TnbNotebookView(
    document: TnbDocument,
    songDirectory: File,
    modifier: Modifier = Modifier
) {
    var activeAudioPath by remember { mutableStateOf<String?>(null) }
    var audioError by remember { mutableStateOf<String?>(null) }
    val mediaPlayer = remember { MediaPlayer() }

    DisposableEffect(songDirectory.absolutePath) {
        onDispose {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
            }
            runCatching { mediaPlayer.release() }
        }
    }

    fun toggleAudio(relativePath: String) {
        val file = resolveSafeSongAsset(songDirectory, relativePath)
        if (file == null || !file.isFile) {
            audioError = "No se encontró el audio: $relativePath"
            return
        }
        audioError = null
        if (activeAudioPath == relativePath) {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.reset()
            }
            activeAudioPath = null
        } else {
            runCatching {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.reset()
                mediaPlayer.setDataSource(file.absolutePath)
                mediaPlayer.setOnCompletionListener {
                    activeAudioPath = null
                }
                mediaPlayer.prepare()
                mediaPlayer.start()
                activeAudioPath = relativePath
            }.onFailure { err ->
                activeAudioPath = null
                audioError = "Error reproduciendo audio: ${err.message ?: "formato inválido"}"
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        itemsIndexed(
            items = document.blocks,
            key = { index, _ -> "tnb_block_$index" }
        ) { _, block ->
            when (block) {
                is TnbBlock.TextBlock -> FormattedTextBlockView(block.text)
                is TnbBlock.TabsBlock -> TabsBlockView(block)
                is TnbBlock.PartBlock -> PartBlockView(block)
                is TnbBlock.ImageBlock -> ImageBlockView(songDirectory, block)
                is TnbBlock.AudioBlock -> AudioBlockView(
                    block = block,
                    isPlaying = activeAudioPath == block.relativePath,
                    errorText = if (audioError?.contains(block.relativePath) == true) audioError else null,
                    onToggle = { toggleAudio(block.relativePath) }
                )
                is TnbBlock.ErrorBlock -> ErrorBlockView(block)
            }
        }
    }
}

@Composable
private fun FormattedTextBlockView(rawText: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rawText.split('\n').forEach { line ->
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseInlineFormatting(trimmed.removePrefix("## ")),
                        color = NbTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseInlineFormatting(trimmed.removePrefix("# ")),
                        color = NbAccent,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                else -> {
                    Text(
                        text = parseInlineFormatting(line),
                        color = NbTextPrimary,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}

private fun parseInlineFormatting(line: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < line.length) {
            if (line.startsWith("**", i)) {
                val end = line.indexOf("**", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(line.substring(i + 2, end))
                    pop()
                    i = end + 2
                    continue
                }
            }
            if (line[i] == '*') {
                val end = line.indexOf('*', i + 1)
                if (end > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(line.substring(i + 1, end))
                    pop()
                    i = end + 1
                    continue
                }
            }
            append(line[i])
            i++
        }
    }
}

@Composable
private fun TabsBlockView(block: TnbBlock.TabsBlock) {
    val textMeasurer = rememberTextMeasurer()
    val strings = block.instrument.stringsTopToBottom
    val stringCount = strings.size

    val beatSlotPx = 38.dp
    val measurePadPx = 18.dp
    val leftHeaderWidth = 42.dp
    val stringSpacing = 22.dp
    val topPad = 16.dp
    val bottomPad = 16.dp
    val canvasHeight = topPad + stringSpacing * (stringCount - 1) + bottomPad

    val totalSlots = block.measures.sumOf { max(1, it.beats.size) }
    val contentWidth = leftHeaderWidth +
        beatSlotPx * totalSlots +
        measurePadPx * block.measures.size +
        16.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NbCardBg)
            .border(1.dp, NbCardBorder)
            .padding(12.dp)
    ) {
        BlockHeaderRow(
            title = "\$${block.variableName}",
            meta = "${block.instrument.displayName} · ${block.rhythm}"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Canvas(
                modifier = Modifier
                    .width(contentWidth.coerceAtLeast(280.dp))
                    .height(canvasHeight)
            ) {
                val leftPx = leftHeaderWidth.toPx()
                val slotPx = beatSlotPx.toPx()
                val padMeasurePx = measurePadPx.toPx()
                val topPx = topPad.toPx()
                val spacingPx = stringSpacing.toPx()
                val bottomLineY = topPx + spacingPx * (stringCount - 1)

                // String labels & horizontal string lines
                strings.forEachIndexed { rowIdx, label ->
                    val y = topPx + rowIdx * spacingPx
                    drawLine(
                        color = NbStaffLine,
                        start = Offset(leftPx - 8.dp.toPx(), y),
                        end = Offset(size.width - 8.dp.toPx(), y),
                        strokeWidth = 1.2.dp.toPx()
                    )
                    val measured = textMeasurer.measure(
                        text = label,
                        style = TextStyle(
                            color = NbAccent,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            4.dp.toPx(),
                            y - measured.size.height / 2f
                        )
                    )
                }

                // Opening bar line
                drawLine(
                    color = NbTextPrimary,
                    start = Offset(leftPx - 8.dp.toPx(), topPx),
                    end = Offset(leftPx - 8.dp.toPx(), bottomLineY),
                    strokeWidth = 2.dp.toPx()
                )

                var cursorX = leftPx + 4.dp.toPx()
                block.measures.forEach { measure: TabMeasure ->
                    measure.beats.forEach { beat ->
                        val centerX = cursorX + slotPx / 2f
                        when (beat) {
                            TabBeat.Rest -> {
                                val midY = (topPx + bottomLineY) / 2f
                                drawLine(
                                    color = NbTextMuted,
                                    start = Offset(centerX - 5.dp.toPx(), midY),
                                    end = Offset(centerX + 5.dp.toPx(), midY),
                                    strokeWidth = 2.dp.toPx()
                                )
                            }
                            is TabBeat.Notes -> {
                                beat.plucks.forEach { pluck ->
                                    val stringIdx = strings.indexOf(pluck.stringLabel)
                                    if (stringIdx >= 0) {
                                        val y = topPx + stringIdx * spacingPx
                                        val text = if (pluck.letRing) "(${pluck.fretDisplay})" else pluck.fretDisplay
                                        val color = when {
                                            pluck.isDead -> NbTextMuted
                                            pluck.letRing -> NbAccent
                                            else -> NbTextPrimary
                                        }
                                        val measured = textMeasurer.measure(
                                            text = text,
                                            style = TextStyle(
                                                color = color,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        val pillW = measured.size.width + 6.dp.toPx()
                                        val pillH = measured.size.height + 2.dp.toPx()
                                        drawRect(
                                            color = NbCardBg,
                                            topLeft = Offset(centerX - pillW / 2f, y - pillH / 2f),
                                            size = Size(pillW, pillH)
                                        )
                                        drawText(
                                            textLayoutResult = measured,
                                            topLeft = Offset(
                                                centerX - measured.size.width / 2f,
                                                y - measured.size.height / 2f
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        cursorX += slotPx
                    }

                    // Measure closing bar line
                    val barX = cursorX + padMeasurePx * 0.4f
                    drawLine(
                        color = NbStaffLine,
                        start = Offset(barX, topPx),
                        end = Offset(barX, bottomLineY),
                        strokeWidth = 1.6.dp.toPx()
                    )
                    cursorX += padMeasurePx
                }
            }
        }
    }
}

@Composable
private fun PartBlockView(block: TnbBlock.PartBlock) {
    val textMeasurer = rememberTextMeasurer()

    val beatSlotPx = 42.dp
    val measurePadPx = 18.dp
    val clefAreaWidth = 54.dp
    val stepPx = 6.dp // Half-space between adjacent diatonic notes
    val staffTopOffset = 46.dp // Room for ledger lines above top staff line
    val staffBottomOffset = 46.dp // Room for ledger lines below bottom staff line
    val canvasHeight = staffTopOffset + stepPx * 8 + staffBottomOffset

    val totalSlots = block.measures.sumOf { max(1, it.beats.size) }
    val contentWidth = clefAreaWidth +
        beatSlotPx * totalSlots +
        measurePadPx * block.measures.size +
        16.dp

    // Reference bottom line diatonicStep: E4 (30) for Treble, G2 (18) for Bass
    val bottomLineStep = when (block.clef) {
        TnbClef.TREBLE -> 4 * 7 + 2 // E4
        TnbClef.BASS -> 2 * 7 + 4   // G2
    }
    val topLineStep = bottomLineStep + 8
    val middleLineStep = bottomLineStep + 4

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NbCardBg)
            .border(1.dp, NbCardBorder)
            .padding(12.dp)
    ) {
        BlockHeaderRow(
            title = "\$${block.variableName}",
            meta = "${block.clef.label} · ${block.rhythm}"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Canvas(
                modifier = Modifier
                    .width(contentWidth.coerceAtLeast(280.dp))
                    .height(canvasHeight)
            ) {
                val halfStep = stepPx.toPx()
                val bottomLineY = staffTopOffset.toPx() + 8f * halfStep
                val topLineY = staffTopOffset.toPx()
                val leftStart = 6.dp.toPx()
                val clefRight = clefAreaWidth.toPx()

                fun stepToY(diatonicStep: Int): Float {
                    return bottomLineY - (diatonicStep - bottomLineStep) * halfStep
                }

                // Draw the 5 staff lines (offsets 0, 2, 4, 6, 8 from bottomLineStep)
                for (lineIndex in 0..4) {
                    val y = stepToY(bottomLineStep + lineIndex * 2)
                    drawLine(
                        color = NbStaffLine,
                        start = Offset(leftStart, y),
                        end = Offset(size.width - 8.dp.toPx(), y),
                        strokeWidth = 1.2.dp.toPx()
                    )
                }

                // Opening bar line
                drawLine(
                    color = NbTextPrimary,
                    start = Offset(leftStart, topLineY),
                    end = Offset(leftStart, bottomLineY),
                    strokeWidth = 2.dp.toPx()
                )

                // Draw custom clef glyph so it never depends on Android font Unicode musical coverage
                drawClefGlyph(
                    clef = block.clef,
                    textMeasurer = textMeasurer,
                    x = leftStart + 8.dp.toPx(),
                    topLineY = topLineY,
                    bottomLineY = bottomLineY,
                    halfStep = halfStep
                )

                var cursorX = clefRight + 6.dp.toPx()
                val slotPx = beatSlotPx.toPx()
                val padMeasurePx = measurePadPx.toPx()

                block.measures.forEach { measure: ScoreMeasure ->
                    val duration = measure.deducedDuration
                    measure.beats.forEach { beat ->
                        val centerX = cursorX + slotPx / 2f
                        when (beat) {
                            ScoreBeat.Rest -> {
                                val midY = stepToY(middleLineStep)
                                drawRect(
                                    color = NbTextMuted,
                                    topLeft = Offset(centerX - 6.dp.toPx(), midY - 3.dp.toPx()),
                                    size = Size(12.dp.toPx(), 6.dp.toPx())
                                )
                            }
                            is ScoreBeat.Notes -> {
                                val rx = 6.5.dp.toPx()
                                val ry = 4.6.dp.toPx()
                                val isHollow = duration == NoteDuration.WHOLE ||
                                    duration == NoteDuration.DOTTED_HALF ||
                                    duration == NoteDuration.HALF
                                val hasStem = duration != NoteDuration.WHOLE

                                // Draw ledger lines for notes above or below the 5 staff lines
                                val minStep = beat.pitches.minOf { it.diatonicStep }
                                val maxStep = beat.pitches.maxOf { it.diatonicStep }
                                if (minStep <= bottomLineStep - 2) {
                                    var s = bottomLineStep - 2
                                    while (s >= minStep) {
                                        val ly = stepToY(s)
                                        drawLine(
                                            color = NbTextMuted,
                                            start = Offset(centerX - rx - 4.dp.toPx(), ly),
                                            end = Offset(centerX + rx + 4.dp.toPx(), ly),
                                            strokeWidth = 1.2.dp.toPx()
                                        )
                                        s -= 2
                                    }
                                }
                                if (maxStep >= topLineStep + 2) {
                                    var s = topLineStep + 2
                                    while (s <= maxStep) {
                                        val ly = stepToY(s)
                                        drawLine(
                                            color = NbTextMuted,
                                            start = Offset(centerX - rx - 4.dp.toPx(), ly),
                                            end = Offset(centerX + rx + 4.dp.toPx(), ly),
                                            strokeWidth = 1.2.dp.toPx()
                                        )
                                        s += 2
                                    }
                                }

                                // Draw stem connecting noteheads in chord
                                if (hasStem) {
                                    val avgStep = (minStep + maxStep) / 2f
                                    val stemDown = avgStep >= middleLineStep
                                    val stemLen = 28.dp.toPx()
                                    if (stemDown) {
                                        val stemX = centerX - rx + 1.dp.toPx()
                                        val startY = stepToY(maxStep)
                                        val endY = stepToY(minStep) + stemLen
                                        drawLine(
                                            color = NbTextPrimary,
                                            start = Offset(stemX, startY),
                                            end = Offset(stemX, endY),
                                            strokeWidth = 1.6.dp.toPx()
                                        )
                                        drawFlagsIfNeeded(duration, stemX, endY, stemDown = true)
                                    } else {
                                        val stemX = centerX + rx - 1.dp.toPx()
                                        val startY = stepToY(minStep)
                                        val endY = stepToY(maxStep) - stemLen
                                        drawLine(
                                            color = NbTextPrimary,
                                            start = Offset(stemX, startY),
                                            end = Offset(stemX, endY),
                                            strokeWidth = 1.6.dp.toPx()
                                        )
                                        drawFlagsIfNeeded(duration, stemX, endY, stemDown = false)
                                    }
                                }

                                // Draw noteheads, accidentals, dots, and let-ring ties
                                beat.pitches.forEach { pitch ->
                                    val y = stepToY(pitch.diatonicStep)
                                    val headColor = if (pitch.letRing) NbAccent else NbTextPrimary

                                    if (isHollow) {
                                        drawOval(
                                            color = NbCardBg,
                                            topLeft = Offset(centerX - rx, y - ry),
                                            size = Size(rx * 2f, ry * 2f)
                                        )
                                        drawOval(
                                            color = headColor,
                                            topLeft = Offset(centerX - rx, y - ry),
                                            size = Size(rx * 2f, ry * 2f),
                                            style = Stroke(width = 2.dp.toPx())
                                        )
                                    } else {
                                        drawOval(
                                            color = headColor,
                                            topLeft = Offset(centerX - rx, y - ry),
                                            size = Size(rx * 2f, ry * 2f)
                                        )
                                    }

                                    if (duration == NoteDuration.DOTTED_HALF) {
                                        drawCircle(
                                            color = headColor,
                                            radius = 2.2.dp.toPx(),
                                            center = Offset(centerX + rx + 5.dp.toPx(), y)
                                        )
                                    }

                                    if (pitch.accidental != null) {
                                        val accMeasured = textMeasurer.measure(
                                            text = pitch.accidental.toString(),
                                            style = TextStyle(
                                                color = NbAccent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        drawText(
                                            textLayoutResult = accMeasured,
                                            topLeft = Offset(
                                                centerX - rx - accMeasured.size.width - 2.dp.toPx(),
                                                y - accMeasured.size.height / 2f
                                            )
                                        )
                                    }

                                    if (pitch.letRing) {
                                        val tie = Path().apply {
                                            moveTo(centerX + rx + 1.dp.toPx(), y + 2.dp.toPx())
                                            quadraticTo(
                                                centerX + rx + 8.dp.toPx(),
                                                y + 9.dp.toPx(),
                                                centerX + rx + 15.dp.toPx(),
                                                y + 2.dp.toPx()
                                            )
                                        }
                                        drawPath(tie, color = NbAccent, style = Stroke(width = 1.6.dp.toPx()))
                                    }
                                }
                            }
                        }
                        cursorX += slotPx
                    }

                    // Measure closing bar line
                    val barX = cursorX + padMeasurePx * 0.4f
                    drawLine(
                        color = NbStaffLine,
                        start = Offset(barX, topLineY),
                        end = Offset(barX, bottomLineY),
                        strokeWidth = 1.6.dp.toPx()
                    )
                    cursorX += padMeasurePx
                }
            }
        }
    }
}

private fun DrawScope.drawClefGlyph(
    clef: TnbClef,
    textMeasurer: TextMeasurer,
    x: Float,
    topLineY: Float,
    bottomLineY: Float,
    halfStep: Float
) {
    val label = if (clef == TnbClef.TREBLE) "G" else "F"
    val badgeTop = if (clef == TnbClef.TREBLE) {
        topLineY + halfStep * 0.5f
    } else {
        topLineY
    }
    val measured = textMeasurer.measure(
        text = label,
        style = TextStyle(
            color = NbAccent,
            fontFamily = FontFamily.Serif,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(x, (topLineY + bottomLineY) / 2f - measured.size.height / 2f)
    )
    if (clef == TnbClef.BASS) {
        val dotX = x + measured.size.width + 3.dp.toPx()
        drawCircle(
            color = NbAccent,
            radius = 2.dp.toPx(),
            center = Offset(dotX, badgeTop + halfStep)
        )
        drawCircle(
            color = NbAccent,
            radius = 2.dp.toPx(),
            center = Offset(dotX, badgeTop + halfStep * 3f)
        )
    }
}

private fun DrawScope.drawFlagsIfNeeded(
    duration: NoteDuration,
    stemX: Float,
    stemTipY: Float,
    stemDown: Boolean
) {
    val flagCount = when (duration) {
        NoteDuration.EIGHTH -> 1
        NoteDuration.SIXTEENTH -> 2
        else -> 0
    }
    if (flagCount == 0) return

    val dir = if (stemDown) -1f else 1f
    val flagLen = 8.dp.toPx()
    repeat(flagCount) { idx ->
        val y = stemTipY + dir * (idx * 5.dp.toPx())
        drawLine(
            color = NbTextPrimary,
            start = Offset(stemX, y),
            end = Offset(stemX + flagLen, y + dir * 6.dp.toPx()),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun ImageBlockView(songDirectory: File, block: TnbBlock.ImageBlock) {
    val imageFile = remember(songDirectory.absolutePath, block.relativePath) {
        resolveSafeSongAsset(songDirectory, block.relativePath)
    }
    val bitmap = remember(imageFile?.absolutePath, imageFile?.lastModified()) {
        imageFile?.let { decodeSampledAssetBitmap(it, reqWidthPx = 1024) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NbCardBg)
            .border(1.dp, NbCardBorder)
            .padding(12.dp)
    ) {
        BlockHeaderRow(title = "\$${block.variableName}", meta = block.relativePath)
        Spacer(modifier = Modifier.height(8.dp))
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = block.variableName,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text(
                text = "Imagen no encontrada: ${block.relativePath}",
                color = NbError,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun AudioBlockView(
    block: TnbBlock.AudioBlock,
    isPlaying: Boolean,
    errorText: String?,
    onToggle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NbCardBg)
            .border(1.dp, NbCardBorder)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(if (isPlaying) Color(0xFF1F1610) else Color(0xFF0E0E0E))
                    .border(1.dp, if (isPlaying) NbAccent else NbCardBorder)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isPlaying) "STOP" else "PLAY",
                    color = if (isPlaying) NbAccent else NbTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "\$${block.variableName}",
                    color = NbTextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = block.relativePath,
                    color = NbTextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (errorText != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = errorText, color = NbError, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ErrorBlockView(block: TnbBlock.ErrorBlock) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(NbErrorBg)
            .border(1.dp, NbError)
            .padding(12.dp)
    ) {
        Text(
            text = "Error línea ${block.line}: ${block.message}",
            color = NbError,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        if (block.rawSource.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = block.rawSource,
                color = NbTextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun BlockHeaderRow(title: String, meta: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = NbAccent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = meta,
            color = NbTextMuted,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

private fun resolveSafeSongAsset(songDir: File, relativePath: String): File? {
    val cleanRel = relativePath.trim().trimStart('/', '\\')
    if (cleanRel.isEmpty()) return null
    val baseCanonical = runCatching { songDir.canonicalFile }.getOrNull() ?: return null
    val candidate = runCatching { File(baseCanonical, cleanRel).canonicalFile }.getOrNull() ?: return null
    return if (candidate.path.startsWith(baseCanonical.path + File.separator)) candidate else null
}

private fun decodeSampledAssetBitmap(file: File, reqWidthPx: Int): Bitmap? {
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var inSampleSize = 1
    while (bounds.outWidth / inSampleSize > reqWidthPx * 2) {
        inSampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
    return BitmapFactory.decodeFile(file.absolutePath, options)
}

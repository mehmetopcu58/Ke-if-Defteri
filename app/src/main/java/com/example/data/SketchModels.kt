package com.example.data

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject

enum class SketchTool(val label: String) {
    PEN("Kalem"),
    LINE("Çizgi"),
    ARROW("Ok"),
    RECT("Dikdörtgen"),
    TEXT("Metin"),
    ERASER("Silgi"),
    ;

    companion object {
        fun fromLabel(label: String): SketchTool {
            return entries.firstOrNull {
                it.label.equals(label, ignoreCase = true) || it.name.equals(label, ignoreCase = true)
            } ?: PEN
        }
    }
}

data class DrawStroke(
    val points: List<Offset>,
    val colorArgb: Int,
    val tool: SketchTool,
    val strokeWidth: Float = if (tool == SketchTool.ERASER) 28f else 5f,
    val text: String? = null,
    val textSizePx: Float = 38f,
) {
    val color: Color get() = Color(colorArgb)

    fun toJsonObject(): JSONObject {
        val arr = JSONArray()
        points.forEach { pt ->
            val pair = JSONArray()
            pair.put(pt.x.toDouble())
            pair.put(pt.y.toDouble())
            arr.put(pair)
        }
        return JSONObject().apply {
            put("points", arr)
            put("color", colorArgb)
            put("tool", tool.label)
            put("width", strokeWidth.toDouble())
            if (!text.isNullOrBlank()) {
                put("text", text)
                put("textSize", textSizePx.toDouble())
            }
        }
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): DrawStroke {
            val ptsArr = obj.optJSONArray("points") ?: JSONArray()
            val pts = buildList {
                for (i in 0 until ptsArr.length()) {
                    val pair = ptsArr.optJSONArray(i) ?: continue
                    if (pair.length() >= 2) {
                        add(Offset(pair.optDouble(0).toFloat(), pair.optDouble(1).toFloat()))
                    }
                }
            }
            val colorArgb = obj.optInt("color", Color.Red.toArgb())
            val toolLabel = obj.optString("tool", SketchTool.PEN.label)
            val tool = SketchTool.fromLabel(toolLabel)
            val width = obj.optDouble("width", if (tool == SketchTool.ERASER) 28.0 else 5.0).toFloat()
            val text = if (obj.has("text") && !obj.isNull("text")) obj.optString("text") else null
            val textSize = obj.optDouble("textSize", 38.0).toFloat()
            return DrawStroke(
                points = pts,
                colorArgb = colorArgb,
                tool = tool,
                strokeWidth = width,
                text = text,
                textSizePx = textSize,
            )
        }
    }
}

object SketchSerializer {
    fun encode(strokes: List<DrawStroke>): String {
        val root = JSONArray()
        strokes.forEach { root.put(it.toJsonObject()) }
        return root.toString()
    }

    fun decode(json: String): List<DrawStroke> {
        return runCatching {
            val root = JSONArray(json)
            buildList {
                for (i in 0 until root.length()) {
                    val obj = root.optJSONObject(i) ?: continue
                    val stroke = DrawStroke.fromJsonObject(obj)
                    if (stroke.points.isNotEmpty()) add(stroke)
                }
            }
        }.getOrDefault(emptyList())
    }
}

package com.cronicas.imperiales

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.cronicas.imperiales.core.Card
import com.cronicas.imperiales.core.Rarity
import com.cronicas.imperiales.core.Race
import com.cronicas.imperiales.core.Type
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Dibuja cartas completamente por código (marco, arte procedural, textos). Sustituible por imágenes propias. */
class CardRenderer {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val path = Path()
    private val cache = HashMap<String, List<String>>()

    companion object {
        fun hf(seed: Int, i: Int): Float {
            var x = seed * 374761393 + i * 668265263
            x = (x xor (x ushr 13)) * 1274126177
            x = x xor (x ushr 16)
            return (x and 0xFFFF) / 65535f
        }
        fun mix(a: Int, b: Int, t: Float): Int {
            val r = ((a shr 16 and 255) + ((b shr 16 and 255) - (a shr 16 and 255)) * t).toInt()
            val g = ((a shr 8 and 255) + ((b shr 8 and 255) - (a shr 8 and 255)) * t).toInt()
            val bl = ((a and 255) + ((b and 255) - (a and 255)) * t).toInt()
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
        }
        fun alpha(c: Int, a: Int) = (a.coerceIn(0, 255) shl 24) or (c and 0xFFFFFF)
    }

    fun wrap(s: String, maxW: Float, size: Float): List<String> {
        val key = "$s|${maxW.toInt()}|${(size * 10).toInt()}"
        cache[key]?.let { return it }
        tp.textSize = size
        val out = ArrayList<String>()
        for (para in s.split("\n")) {
            var line = ""
            for (word in para.split(" ")) {
                val t = if (line.isEmpty()) word else "$line $word"
                if (tp.measureText(t) <= maxW || line.isEmpty()) line = t else { out.add(line); line = word }
            }
            if (line.isNotEmpty()) out.add(line)
        }
        if (cache.size > 800) cache.clear()
        cache[key] = out
        return out
    }

    private fun txt(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.CENTER, maxW: Float = 0f) {
        tp.textSize = size
        var sz = size
        if (maxW > 0f) { val w = tp.measureText(s); if (w > maxW) sz = size * maxW / w }
        tp.textSize = sz; tp.textAlign = align; tp.color = color
        c.drawText(s, x, y, tp)
    }

    /** owned: -1 = sin insignia, >=INF = ∞. strOverride: Fuerza efectiva en el tablero. */
    fun draw(c: Canvas, card: Card, x: Float, y: Float, w: Float, owned: Int = -1, dim: Boolean = false,
             mini: Boolean = false, tm: Float = 0f, strOverride: Int = -1) {
        val h = w * 1.4f; val rr = w * 0.06f
        p.style = Paint.Style.FILL
        p.color = 0x55000000; c.drawRoundRect(x + w * 0.02f, y + w * 0.03f, x + w * 1.02f, y + h + w * 0.03f, rr, rr, p)
        val rc = card.rarity.color
        p.color = rc; c.drawRoundRect(x, y, x + w, y + h, rr, rr, p)
        p.color = mix(card.race.color, 0xFF14181F.toInt(), 0.72f)
        c.drawRoundRect(x + w * 0.025f, y + w * 0.025f, x + w * 0.975f, y + h - w * 0.025f, rr * 0.8f, rr * 0.8f, p)
        if (mini) drawMini(c, card, x, y, w, strOverride, tm) else drawFull(c, card, x, y, w, owned, tm)
        if (card.rarity.ordinal >= Rarity.EPICA.ordinal) {
            val pulse = 0.5f + 0.5f * sin(tm * 3f)
            p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.025f; p.color = alpha(rc, (110 + 120 * pulse).toInt())
            c.drawRoundRect(x - w * 0.01f, y - w * 0.01f, x + w * 1.01f, y + h + w * 0.01f, rr, rr, p)
            p.style = Paint.Style.FILL
        }
        if (dim) { p.color = 0x99000000.toInt(); c.drawRoundRect(x, y, x + w, y + h, rr, rr, p) }
    }

    private fun costText(card: Card) = if (card.type == Type.ORO) "+${card.gold}" else "${card.cost}"

    private fun drawMini(c: Canvas, card: Card, x: Float, y: Float, w: Float, strOv: Int, tm: Float) {
        p.color = card.race.color; c.drawCircle(x + w * 0.82f, y + w * 0.17f, w * 0.15f, p)
        txt(c, costText(card), x + w * 0.82f, y + w * 0.225f, w * 0.17f, 0xFFFFFFFF.toInt())
        val lines = wrap(card.name, w * 0.56f, w * 0.1f)
        for ((i, l) in lines.take(3).withIndex()) txt(c, l, x + w * 0.08f, y + w * (0.15f + 0.115f * i), w * 0.1f, 0xFFFFFFFF.toInt(), Paint.Align.LEFT, w * 0.56f)
        art(c, card, x + w * 0.06f, y + w * 0.42f, x + w * 0.94f, y + w * 1.12f, tm)
        if (card.type == Type.ALIADO || card.type == Type.ARMA) {
            p.color = 0xFF0B0F14.toInt(); c.drawCircle(x + w * 0.82f, y + w * 1.27f, w * 0.13f, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = w * 0.015f; p.color = 0xFFFFC107.toInt(); c.drawCircle(x + w * 0.82f, y + w * 1.27f, w * 0.13f, p); p.style = Paint.Style.FILL
            val v = if (strOv >= 0) strOv else card.str
            txt(c, if (card.type == Type.ARMA) "+$v" else "$v", x + w * 0.82f, y + w * 1.31f, w * 0.14f, 0xFFFFFFFF.toInt())
        }
        val k = (if (card.haste) "I " else "") + (if (card.flying) "V " else "") + (if (card.first) "P " else "") + (if (card.siege) "A" else "")
        if (k.isNotEmpty()) txt(c, k.trim(), x + w * 0.08f, y + w * 1.32f, w * 0.1f, 0xFFFFE082.toInt(), Paint.Align.LEFT)
    }

    private fun drawFull(c: Canvas, card: Card, x: Float, y: Float, w: Float, owned: Int, tm: Float) {
        val u = w; val rc = card.rarity.color
        txt(c, "${card.type.label} · ${card.race.label}", x + 0.5f * u, y + 0.125f * u, 0.056f * u, 0xCCFFFFFF.toInt(), Paint.Align.CENTER, 0.44f * u)
        if (owned >= 0) {
            p.color = 0xFF0B0F14.toInt(); c.drawCircle(x + 0.14f * u, y + 0.14f * u, 0.115f * u, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 0.014f * u; p.color = 0xFFFFC107.toInt(); c.drawCircle(x + 0.14f * u, y + 0.14f * u, 0.115f * u, p)
            p.style = Paint.Style.FILL
            txt(c, if (owned >= Store.INF) "∞" else "x$owned", x + 0.14f * u, y + 0.175f * u, 0.105f * u, 0xFFFFE082.toInt(), Paint.Align.CENTER, 0.19f * u)
        }
        p.color = card.race.color; c.drawCircle(x + 0.86f * u, y + 0.14f * u, 0.115f * u, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.014f * u; p.color = 0xCCFFFFFF.toInt(); c.drawCircle(x + 0.86f * u, y + 0.14f * u, 0.115f * u, p); p.style = Paint.Style.FILL
        txt(c, costText(card), x + 0.86f * u, y + 0.185f * u, 0.13f * u, 0xFFFFFFFF.toInt())
        p.color = 0x99000000.toInt(); c.drawRoundRect(x + 0.05f * u, y + 0.26f * u, x + 0.95f * u, y + 0.42f * u, 0.03f * u, 0.03f * u, p)
        val nl = wrap(card.name, 0.86f * u, 0.066f * u)
        if (nl.size <= 1) txt(c, nl.firstOrNull() ?: "", x + 0.5f * u, y + 0.355f * u, 0.066f * u, 0xFFFFFFFF.toInt(), Paint.Align.CENTER, 0.86f * u)
        else { txt(c, nl[0], x + 0.5f * u, y + 0.325f * u, 0.062f * u, 0xFFFFFFFF.toInt(), Paint.Align.CENTER, 0.86f * u)
               txt(c, nl[1], x + 0.5f * u, y + 0.395f * u, 0.062f * u, 0xFFFFFFFF.toInt(), Paint.Align.CENTER, 0.86f * u) }
        art(c, card, x + 0.05f * u, y + 0.43f * u, x + 0.95f * u, y + 0.82f * u, tm)
        val ed = if (card.edition < 0) card.editionName() else "${card.editionName()} · ${card.number}/80"
        txt(c, ed, x + 0.06f * u, y + 0.875f * u, 0.045f * u, 0xFFB0BAC5.toInt(), Paint.Align.LEFT, 0.55f * u)
        txt(c, card.rarity.label, x + 0.94f * u, y + 0.875f * u, 0.052f * u, rc, Paint.Align.RIGHT, 0.3f * u)
        p.color = 0x77000000; c.drawRoundRect(x + 0.05f * u, y + 0.9f * u, x + 0.95f * u, y + 1.25f * u, 0.03f * u, 0.03f * u, p)
        var fs = 0.056f * u
        var lines = wrap(card.text, 0.84f * u, fs)
        if (lines.size > 5) { fs = 0.047f * u; lines = wrap(card.text, 0.84f * u, fs) }
        for ((i, l) in lines.take(6).withIndex()) txt(c, l, x + 0.09f * u, y + 0.965f * u + i * fs * 1.18f, fs, 0xFFF1F3F5.toInt(), Paint.Align.LEFT)
        if (card.type == Type.ALIADO || card.type == Type.ARMA) {
            p.color = 0xFF0B0F14.toInt(); c.drawCircle(x + 0.86f * u, y + 1.31f * u, 0.085f * u, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 0.012f * u; p.color = 0xFFFFC107.toInt(); c.drawCircle(x + 0.86f * u, y + 1.31f * u, 0.085f * u, p); p.style = Paint.Style.FILL
            txt(c, if (card.type == Type.ARMA) "+${card.str}" else "${card.str}", x + 0.86f * u, y + 1.345f * u, 0.1f * u, 0xFFFFFFFF.toInt())
            txt(c, "FUERZA", x + 0.62f * u, y + 1.335f * u, 0.05f * u, 0xFFB0BAC5.toInt(), Paint.Align.RIGHT)
        }
    }

    /** Arte procedural determinista según la carta. */
    private fun art(c: Canvas, card: Card, l: Float, t: Float, r: Float, b: Float, tm: Float) {
        val w = r - l; val h = b - t; val sd = card.id.hashCode()
        val col = card.race.color
        c.save(); c.clipRect(l, t, r, b)
        for (i in 0 until 5) { p.color = mix(mix(col, 0xFFFFFFFF.toInt(), 0.5f), mix(col, 0xFF000000.toInt(), 0.65f), i / 4f); c.drawRect(l, t + h * i / 5f, r, t + h * (i + 1) / 5f + 1f, p) }
        p.color = alpha(0xFFFFFFFF.toInt(), 130); c.drawCircle(l + w * (0.2f + 0.6f * hf(sd, 1)), t + h * 0.3f, h * 0.15f, p)
        p.color = alpha(mix(col, 0xFF000000.toInt(), 0.75f), 200)
        path.reset(); path.moveTo(l, b); path.lineTo(l + w * 0.25f, t + h * (0.5f + 0.2f * hf(sd, 2))); path.lineTo(l + w * 0.5f, b); path.lineTo(l + w * 0.75f, t + h * (0.55f + 0.2f * hf(sd, 3))); path.lineTo(r, b); path.close(); c.drawPath(path, p)
        val cx = l + w * 0.5f; val cy = t + h * 0.58f
        when (card.type) {
            Type.ALIADO -> {
                if (card.flying) { p.color = alpha(0xFFFFFFFF.toInt(), 200); for (s in intArrayOf(-1, 1)) { path.reset(); path.moveTo(cx, cy - h * 0.1f); path.lineTo(cx + s * w * 0.42f, cy - h * 0.38f); path.lineTo(cx + s * w * 0.3f, cy + h * 0.05f); path.close(); c.drawPath(path, p) } }
                p.color = 0xFF10141A.toInt(); path.reset(); path.moveTo(cx - w * 0.16f, cy + h * 0.42f); path.lineTo(cx - w * 0.1f, cy - h * 0.05f); path.lineTo(cx + w * 0.1f, cy - h * 0.05f); path.lineTo(cx + w * 0.16f, cy + h * 0.42f); path.close(); c.drawPath(path, p)
                p.color = mix(col, 0xFFFFFFFF.toInt(), 0.55f); c.drawCircle(cx, cy - h * 0.16f, h * 0.12f, p)
                p.color = 0xFF10141A.toInt()
                when (card.race) {
                    Race.OCASO -> for (s in intArrayOf(-1, 1)) { path.reset(); path.moveTo(cx + s * h * 0.07f, cy - h * 0.24f); path.lineTo(cx + s * h * 0.18f, cy - h * 0.42f); path.lineTo(cx + s * h * 0.12f, cy - h * 0.2f); path.close(); c.drawPath(path, p) }
                    Race.ALBA -> { p.style = Paint.Style.STROKE; p.strokeWidth = h * 0.025f; p.color = 0xFFFFE082.toInt(); c.drawOval(cx - h * 0.13f, cy - h * 0.4f, cx + h * 0.13f, cy - h * 0.32f, p); p.style = Paint.Style.FILL }
                    Race.BOSQUE -> { p.style = Paint.Style.STROKE; p.strokeWidth = h * 0.02f; for (s in intArrayOf(-1, 1)) { c.drawLine(cx + s * h * 0.07f, cy - h * 0.25f, cx + s * h * 0.2f, cy - h * 0.42f, p); c.drawLine(cx + s * h * 0.14f, cy - h * 0.33f, cx + s * h * 0.26f, cy - h * 0.33f, p) }; p.style = Paint.Style.FILL }
                    else -> c.drawRect(cx - h * 0.12f, cy - h * 0.24f, cx + h * 0.12f, cy - h * 0.2f, p)
                }
                if (card.first) { p.color = 0xFFE0E6EE.toInt(); c.save(); c.rotate(35f, cx + w * 0.2f, cy); c.drawRect(cx + w * 0.19f, cy - h * 0.35f, cx + w * 0.22f, cy + h * 0.3f, p); c.restore() }
                if (card.haste) { p.color = alpha(0xFFFFFFFF.toInt(), 150); for (i in 0..2) c.drawRect(l + w * 0.05f, cy - h * 0.1f + i * h * 0.1f, l + w * (0.25f + 0.05f * i), cy - h * 0.08f + i * h * 0.1f, p) }
                if (card.siege) { p.color = 0xFF2A2F37.toInt(); c.drawRect(r - w * 0.28f, cy - h * 0.1f, r - w * 0.1f, b, p); for (i in 0..2) c.drawRect(r - w * 0.28f + i * w * 0.07f, cy - h * 0.16f, r - w * 0.25f + i * w * 0.07f, cy - h * 0.1f, p) }
            }
            Type.ARMA -> { c.save(); c.rotate(-40f, cx, cy); p.color = 0xFFDDE3EA.toInt(); c.drawRoundRect(cx - w * 0.04f, cy - h * 0.42f, cx + w * 0.04f, cy + h * 0.15f, 6f, 6f, p); p.color = 0xFF8D6E3F.toInt(); c.drawRect(cx - w * 0.14f, cy + h * 0.12f, cx + w * 0.14f, cy + h * 0.18f, p); c.drawRect(cx - w * 0.03f, cy + h * 0.18f, cx + w * 0.03f, cy + h * 0.38f, p); c.restore() }
            Type.TOTEM -> { for (i in 0..2) { p.color = mix(0xFF3A3F47.toInt(), col, 0.2f * i); c.drawRoundRect(cx - w * (0.16f - 0.02f * i), t + h * (0.78f - 0.27f * i) - h * 0.2f, cx + w * (0.16f - 0.02f * i), t + h * (0.78f - 0.27f * i), 8f, 8f, p); p.color = 0xFFFFE082.toInt(); c.drawCircle(cx - w * 0.05f, t + h * (0.78f - 0.27f * i) - h * 0.12f, h * 0.025f, p); c.drawCircle(cx + w * 0.05f, t + h * (0.78f - 0.27f * i) - h * 0.12f, h * 0.025f, p) } }
            Type.TALISMAN -> { p.color = alpha(0xFFFFFFFF.toInt(), 70); c.drawCircle(cx, cy - h * 0.05f, h * 0.36f, p); path.reset()
                for (i in 0 until 10) { val a = (i * PI / 5 - PI / 2).toFloat(); val rad = if (i % 2 == 0) h * 0.34f else h * 0.15f; if (i == 0) path.moveTo(cx + cos(a) * rad, cy - h * 0.05f + sin(a) * rad) else path.lineTo(cx + cos(a) * rad, cy - h * 0.05f + sin(a) * rad) }
                path.close(); p.color = mix(col, 0xFFFFFFFF.toInt(), 0.7f); c.drawPath(path, p) }
            Type.ORO -> { val n = card.gold; for (i in 0 until n) { val ox = cx + (i - (n - 1) / 2f) * w * 0.28f; p.color = 0xFFB8860B.toInt(); c.drawCircle(ox, cy, h * 0.26f, p); p.color = 0xFFFFC107.toInt(); c.drawCircle(ox, cy, h * 0.22f, p); p.color = 0xFFFFE082.toInt(); c.drawCircle(ox - h * 0.05f, cy - h * 0.05f, h * 0.08f, p) } }
        }
        if (card.rarity.ordinal >= Rarity.RARA.ordinal) {
            val n = 3 + card.rarity.ordinal * 2
            for (i in 0 until n) { val a = 0.5f + 0.5f * sin(tm * 2f + i * 1.7f); p.color = alpha(0xFFFFFFFF.toInt(), (a * 220).toInt()); c.drawCircle(l + w * hf(sd, 10 + i), t + h * hf(sd, 40 + i), 1.5f + 2.5f * a, p) }
        }
        c.restore()
    }

    fun drawBack(c: Canvas, x: Float, y: Float, w: Float, tm: Float) {
        val h = w * 1.4f; val rr = w * 0.06f
        p.style = Paint.Style.FILL; p.color = 0x55000000; c.drawRoundRect(x + w * 0.02f, y + w * 0.03f, x + w * 1.02f, y + h + w * 0.03f, rr, rr, p)
        p.color = 0xFFC9A227.toInt(); c.drawRoundRect(x, y, x + w, y + h, rr, rr, p)
        p.color = 0xFF1A2238.toInt(); c.drawRoundRect(x + w * 0.03f, y + w * 0.03f, x + w * 0.97f, y + h - w * 0.03f, rr, rr, p)
        p.color = 0xFF2B3A67.toInt(); c.drawCircle(x + w / 2, y + h / 2, w * 0.33f, p)
        p.color = 0xFFC9A227.toInt(); path.reset()
        for (i in 0 until 10) { val a = (i * PI / 5 - PI / 2 + tm * 0.2f).toFloat(); val rad = if (i % 2 == 0) w * 0.3f else w * 0.13f; if (i == 0) path.moveTo(x + w / 2 + cos(a) * rad, y + h / 2 + sin(a) * rad) else path.lineTo(x + w / 2 + cos(a) * rad, y + h / 2 + sin(a) * rad) }
        path.close(); c.drawPath(path, p)
    }
}

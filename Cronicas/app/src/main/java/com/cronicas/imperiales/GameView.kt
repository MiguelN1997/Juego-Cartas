package com.cronicas.imperiales

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import com.cronicas.imperiales.core.*
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
class GameView(private val act: MainActivity) : View(act), Choreographer.FrameCallback {

    private enum class Screen { MENU, SETUP, BATTLE, COLLECTION, PACKS, OPEN, HOWTO }
    private class Btn(val r: RectF, val onClick: () -> Unit)
    private class Hit(val r: RectF, val kind: Int, val a: Int)
    private class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val max: Float, val color: Int, val size: Float)

    companion object {
        const val H_HAND = 1; const val H_MYALLY = 2; const val H_OPPALLY = 3; const val H_CARD = 4
        const val H_CLOSE = 5; const val H_SUMMARY = 6; const val H_MYTOTEM = 7; const val H_OPPTOTEM = 8
        const val P_MAIN = 0; const val P_ATTACK = 1; const val P_TARGET = 2; const val P_AI = 3; const val P_BLOCK = 4; const val P_OVER = 5
        val DIFF_NAMES = arrayOf("Fácil", "Normal", "Difícil")
        val ED_SHORT = arrayOf("Albor", "Furia", "Arenas", "Bosque", "Crisol")
        val ED_RACES = arrayOf(arrayOf(Race.ALBA, Race.OCASO), arrayOf(Race.TORMENTA, Race.BOSQUE), arrayOf(Race.ARENA, Race.OCASO), arrayOf(Race.BOSQUE, Race.ALBA), arrayOf(Race.TORMENTA, Race.ARENA))
    }

    private val store = act.store
    private val rnd = Random()
    private val rr = CardRenderer()

    private var screen = Screen.MENU
    private var sc = 1f
    private var W = 1280f
    private val H = 720f
    private var safeL = 0f
    private var safeR = 0f
    private var time = 0f
    private var last = 0L
    private var running = false
    private lateinit var cv: Canvas
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    private val path = Path()
    private val btns = ArrayList<Btn>()
    private val hits = ArrayList<Hit>()
    private var downBtn: Btn? = null
    private val particles = ArrayList<Particle>()
    private var toastText = ""
    private var toastT = 0f
    private var startX = 0f
    private var startY = 0f
    private var tone: ToneGenerator? = null
    private var flash = 0f
    private var flashColor = 0xFFFFC107.toInt()

    private val ACCENT = 0xFFE8A33B.toInt()
    private val GREY = 0xFF3A4654.toInt()
    private val BLUE = 0xFF2F6FDE.toInt()
    private val GREEN = 0xFF2FA37A.toInt()
    private val RED = 0xFFC0392B.toInt()
    private val GOLD = 0xFFFFC107.toInt()

    // ---- estado: menú / setup
    private var giftDialog = false
    private var level = 1
    private var howPage = 0
    private val fanCards: List<Card> by lazy { CardDB.ALL.filter { it.rarity == Rarity.LEGENDARIA }.take(5) }

    // ---- estado: colección
    private var colEdition = -2
    private var colRarity = -1
    private var colMissing = false
    private var page = 0
    private var binderT = 1f
    private var pageAnim = 0f
    private var colList: List<Card> = emptyList()
    private var detail: Card? = null

    // ---- estado: sobres
    private var packSel = 0
    private var openEd = 0
    private var openCards: List<Card> = emptyList()
    private var openCounts = IntArray(0)
    private var openStage = 0
    private var openT = 0f
    private var cur = -1
    private var flipT = 1f

    // ---- estado: batalla
    private var game: Game? = null
    private var ai: AI? = null
    private var bPhase = P_MAIN
    private var selHand = -1
    private var preview: Card? = null
    private val attackSel = ArrayList<Ally>()
    private var pending: Card? = null
    private var blockAttackers: List<Ally> = emptyList()
    private val blockMap = LinkedHashMap<Ally, Ally>()
    private var selBlocker: Ally? = null
    private var attacked = false
    private var aiStage = 0
    private var aiTimer = 0f
    private var quitDialog = false
    private val allyPos = HashMap<Ally, RectF>()

    init {
        if (!store.starterGiven) { store.giveStarter(rnd); giftDialog = true }
        level = store.difficulty
    }

    // ------------------------------------------------------------------ ciclo de vida
    fun resume() { if (!running) { running = true; last = 0L; Choreographer.getInstance().postFrameCallback(this) } }
    fun pause() { running = false; Choreographer.getInstance().removeFrameCallback(this) }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        val dt = if (last == 0L) 0.016f else ((frameTimeNanos - last) / 1e9f).coerceIn(0f, 0.05f)
        last = frameTimeNanos
        step(dt); invalidate()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { sc = h / H; W = w / sc }

    override fun onApplyWindowInsets(ins: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= 28) { val dc = ins.displayCutout; safeL = (dc?.safeInsetLeft ?: 0) / sc; safeR = (dc?.safeInsetRight ?: 0) / sc }
        return super.onApplyWindowInsets(ins)
    }

    fun onBack(): Boolean {
        if (giftDialog) { giftDialog = false; return true }
        if (detail != null) { detail = null; return true }
        when (screen) {
            Screen.MENU -> return false
            Screen.BATTLE -> {
                if (bPhase == P_OVER) screen = Screen.MENU
                else if (bPhase == P_ATTACK || bPhase == P_TARGET) { pending = null; attackSel.clear(); bPhase = P_MAIN }
                else quitDialog = !quitDialog
            }
            Screen.OPEN -> screen = Screen.PACKS
            else -> screen = Screen.MENU
        }
        return true
    }

    private fun toast(s: String) { toastText = s; toastT = 2f }
    private fun beep(t: Int, ms: Int) {
        try { if (tone == null) tone = ToneGenerator(AudioManager.STREAM_MUSIC, 55); tone?.startTone(t, ms) } catch (e: Exception) { }
    }
    private fun burst(x: Float, y: Float, n: Int, color: Int) {
        for (i in 0 until n) {
            val a = rnd.nextFloat() * 2f * PI.toFloat(); val s = 80f + rnd.nextFloat() * 320f
            particles.add(Particle(x, y, cos(a) * s, sin(a) * s - 100f, 0.6f + rnd.nextFloat() * 0.7f, 1.3f, color, 3f + rnd.nextFloat() * 5f))
        }
        while (particles.size > 300) particles.removeAt(0)
    }

    // ------------------------------------------------------------------ actualización
    private fun step(dt: Float) {
        time += dt
        toastT -= dt
        flash = max(0f, flash - dt * 1.5f)
        if (binderT < 1f) binderT = min(1f, binderT + dt / 1.9f)
        if (pageAnim != 0f) { pageAnim *= (1f - min(1f, dt * 9f)); if (abs(pageAnim) < 0.01f) pageAnim = 0f }
        val pi = particles.iterator()
        while (pi.hasNext()) { val p = pi.next(); p.life -= dt; if (p.life <= 0f) { pi.remove(); continue }; p.x += p.vx * dt; p.y += p.vy * dt; p.vy += 500f * dt }
        if (screen == Screen.OPEN) stepOpen(dt)
        if (screen == Screen.BATTLE && bPhase == P_AI) { aiTimer -= dt; if (aiTimer <= 0f) aiAct() }
    }

    private fun stepOpen(dt: Float) {
        openT += dt
        when (openStage) {
            1 -> if (openT > 0.9f) { openStage = 2; openT = 0f; burst(W / 2, 300f, 30, 0xFFFFE082.toInt()); beep(ToneGenerator.TONE_PROP_BEEP, 80) }
            2 -> if (openT > 0.7f) { openStage = 3; openT = 0f; cur = -1; flipT = 1f }
            3 -> if (flipT < 1f) {
                flipT = min(1f, flipT + dt / 0.5f)
                if (flipT >= 1f && cur in openCards.indices) revealEffect(openCards[cur])
            }
        }
    }

    private fun revealEffect(c: Card) {
        val col = c.rarity.color
        when (c.rarity) {
            Rarity.NORMAL -> beep(ToneGenerator.TONE_PROP_BEEP, 60)
            Rarity.POCO_COMUN -> { beep(ToneGenerator.TONE_PROP_BEEP2, 90); burst(W / 2 - 150f, 330f, 12, col) }
            Rarity.RARA -> { beep(ToneGenerator.TONE_PROP_ACK, 140); burst(W / 2 - 150f, 330f, 30, col) }
            Rarity.EPICA -> { beep(ToneGenerator.TONE_PROP_PROMPT, 250); burst(W / 2 - 150f, 330f, 60, col); flash = 0.6f; flashColor = col }
            Rarity.LEGENDARIA -> { beep(ToneGenerator.TONE_CDMA_CONFIRM, 500); burst(W / 2 - 150f, 330f, 120, col); flash = 1f; flashColor = col }
        }
    }

    // ------------------------------------------------------------------ entrada táctil
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val idx = e.actionIndex
        val x = e.getX(idx) / sc; val y = e.getY(idx) / sc
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { startX = x; startY = y; down(x, y) }
            MotionEvent.ACTION_UP -> up(x, y)
            MotionEvent.ACTION_CANCEL -> downBtn = null
        }
        return true
    }

    private fun down(x: Float, y: Float) { downBtn = btns.lastOrNull { it.r.contains(x, y) } }

    private fun up(x: Float, y: Float) {
        val b = downBtn
        if (b != null) { downBtn = null; if (b.r.contains(x, y)) b.onClick(); return }
        val dx = x - startX; val dy = y - startY
        if (screen == Screen.COLLECTION && detail == null && abs(dx) > 120f && abs(dx) > abs(dy) * 1.5f) { turnPage(if (dx < 0) 1 else -1); return }
        if (abs(dx) < 25f && abs(dy) < 25f) tapAt(x, y)
    }

    private fun tapAt(x: Float, y: Float) {
        val h = hits.lastOrNull { it.r.contains(x, y) }
        if (screen == Screen.OPEN && h == null) { openTap(); return }
        if (h == null) return
        val gm = game
        when (h.kind) {
            H_CLOSE -> detail = null
            H_CARD -> if (binderT >= 1f) detail = colList.getOrNull(h.a)
            H_SUMMARY -> detail = openCards.getOrNull(h.a)
            H_HAND -> tapHand(h.a)
            H_MYALLY -> tapMyAlly(h.a)
            H_OPPALLY -> tapOppAlly(h.a)
            H_MYTOTEM -> preview = gm?.s?.get(0)?.totems?.getOrNull(h.a)
            H_OPPTOTEM -> preview = gm?.s?.get(1)?.totems?.getOrNull(h.a)
        }
    }

    // ------------------------------------------------------------------ helpers de UI
    private fun text(s: String, x: Float, y: Float, size: Float, color: Int = Color.WHITE, align: Paint.Align = Paint.Align.CENTER, shadow: Boolean = true) {
        textPaint.textSize = size; textPaint.textAlign = align
        if (shadow) { textPaint.color = 0x99000000.toInt(); cv.drawText(s, x + 2f, y + 3f, textPaint) }
        textPaint.color = color; cv.drawText(s, x, y, textPaint)
    }

    private fun shade(c: Int, f: Float) = Color.rgb((Color.red(c) * f).toInt().coerceIn(0, 255), (Color.green(c) * f).toInt().coerceIn(0, 255), (Color.blue(c) * f).toInt().coerceIn(0, 255))

    private fun button(r: RectF, label: String, enabled: Boolean = true, color: Int = ACCENT, size: Float = 30f, onClick: () -> Unit) {
        val pressed = enabled && downBtn?.r == r
        val base = if (enabled) color else 0xFF4A5560.toInt()
        paint.style = Paint.Style.FILL
        paint.color = shade(base, 0.55f); cv.drawRoundRect(r.left, r.top + 5f, r.right, r.bottom + 5f, 16f, 16f, paint)
        val dy = if (pressed) 4f else 0f
        paint.color = if (pressed) shade(base, 0.85f) else base; cv.drawRoundRect(r.left, r.top + dy, r.right, r.bottom + dy, 16f, 16f, paint)
        paint.color = 0x33FFFFFF; cv.drawRoundRect(r.left + 6f, r.top + dy + 4f, r.right - 6f, r.top + dy + r.height() * 0.4f, 12f, 12f, paint)
        textPaint.textSize = size
        val tw = textPaint.measureText(label)
        val s = if (tw > r.width() - 20f) size * (r.width() - 20f) / tw else size
        text(label, r.centerX(), r.centerY() + dy + s * 0.35f, s, if (enabled) Color.WHITE else 0xFFA0AAB4.toInt())
        if (enabled) btns.add(Btn(RectF(r), onClick))
    }

    private fun panel(r: RectF, color: Int = 0xEE1B2430.toInt()) {
        paint.style = Paint.Style.FILL; paint.color = color; cv.drawRoundRect(r, 22f, 22f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; paint.color = 0x33FFFFFF; cv.drawRoundRect(r, 22f, 22f, paint); paint.style = Paint.Style.FILL
    }

    private fun backBtn(label: String = "Menú", onClick: () -> Unit = { screen = Screen.MENU }) =
        button(RectF(safeL + 20f, 18f, safeL + 170f, 70f), label, color = GREY, size = 26f, onClick = onClick)

    private fun paragraph(s: String, x: Float, y: Float, maxW: Float, size: Float, color: Int = 0xFFE0E6EE.toInt(), lh: Float = 1.25f): Float {
        var yy = y
        for (l in rr.wrap(s, maxW, size)) { text(l, x, yy, size, color, Paint.Align.LEFT, false); yy += size * lh }
        return yy
    }

    // ------------------------------------------------------------------ dibujo principal
    override fun onDraw(canvas: Canvas) {
        cv = canvas; btns.clear(); hits.clear()
        paint.isAntiAlias = true
        canvas.save(); canvas.scale(sc, sc)
        when (screen) {
            Screen.MENU -> drawMenu()
            Screen.SETUP -> drawSetup()
            Screen.BATTLE -> drawBattle()
            Screen.COLLECTION -> drawCollection()
            Screen.PACKS -> drawPacks()
            Screen.OPEN -> drawOpen()
            Screen.HOWTO -> drawHowTo()
        }
        if (detail != null) drawDetail()
        if (giftDialog && screen == Screen.MENU) drawGift()
        for (p in particles) { paint.color = CardRenderer.alpha(p.color, (255 * (p.life / p.max).coerceIn(0f, 1f)).toInt()); cv.drawCircle(p.x, p.y, p.size, paint) }
        if (flash > 0f) { paint.color = CardRenderer.alpha(flashColor, (flash * 130).toInt()); cv.drawRect(0f, 0f, W, H, paint) }
        if (toastT > 0f) { panel(RectF(W / 2 - 300f, 640f, W / 2 + 300f, 696f), 0xEE000000.toInt()); text(toastText, W / 2, 677f, 24f) }
        canvas.restore()
    }

    private fun background() {
        paint.style = Paint.Style.FILL
        for (i in 0 until 12) { paint.color = CardRenderer.mix(0xFF0E1530.toInt(), 0xFF241A3A.toInt(), i / 11f); cv.drawRect(0f, H * i / 12f, W, H * (i + 1) / 12f + 1f, paint) }
        for (i in 0 until 50) {
            val a = 0.3f + 0.7f * (0.5f + 0.5f * sin(time * (0.8f + CardRenderer.hf(3, i) * 2f) + i))
            paint.color = CardRenderer.alpha(0xFFFFFFFF.toInt(), (a * 200).toInt())
            cv.drawCircle(CardRenderer.hf(5, i) * W, CardRenderer.hf(6, i) * H, 1f + 1.6f * CardRenderer.hf(7, i), paint)
        }
    }

    // ---------------------------------------------------------------- MENÚ
    private fun drawMenu() {
        background()
        textPaint.textSize = 76f; textPaint.textAlign = Paint.Align.LEFT
        text("CRÓNICAS", safeL + 70f, 130f, 84f, Color.WHITE, Paint.Align.LEFT)
        text("IMPERIALES", safeL + 70f, 210f, 84f, GOLD, Paint.Align.LEFT)
        text("Juego de cartas de mitos y leyendas", safeL + 74f, 252f, 26f, 0xFFB8C4E0.toInt(), Paint.Align.LEFT)
        val bx = safeL + 70f; val bw = 380f
        button(RectF(bx, 290f, bx + bw, 366f), "JUGAR vs IA") { screen = Screen.SETUP }
        button(RectF(bx, 380f, bx + bw, 456f), "COLECCIÓN", color = BLUE) { openCollection() }
        button(RectF(bx, 470f, bx + bw, 546f), "ABRIR SOBRES", color = GREEN) { screen = Screen.PACKS }
        button(RectF(bx, 560f, bx + bw, 626f), "CÓMO JUGAR", color = GREY, size = 26f) { howPage = 0; screen = Screen.HOWTO }
        text("Únicas ${store.uniqueOwned()}/${CardDB.ALL.size - 1}  ·  Cartas ${store.totalOwned()}  ·  Sobres ${store.packsOpened}  ·  Victorias ${store.wins}", safeL + 70f, 690f, 22f, 0xFF9FB0D0.toInt(), Paint.Align.LEFT, false)
        for ((i, c) in fanCards.withIndex()) {
            val k = i - 2
            cv.save(); cv.rotate(k * 9f, W * 0.72f, H + 120f)
            rr.draw(cv, c, W * 0.72f - 85f + k * 4f, 150f + abs(k) * 6f + sin(time + i) * 4f, 170f, -1, false, false, time)
            cv.restore()
        }
    }

    private fun drawGift() {
        btns.clear(); hits.clear()
        paint.color = 0xCC000000.toInt(); cv.drawRect(0f, 0f, W, H, paint)
        panel(RectF(W / 2 - 360f, 180f, W / 2 + 360f, 540f))
        text("¡Bienvenido a Crónicas Imperiales!", W / 2, 250f, 38f, GOLD)
        var y = 305f
        for (l in rr.wrap("Te regalamos un mazo de ${Game.DECK_SIZE} cartas al azar, ya armado y listo para jugar contra la IA. Todas tus cartas están en la Colección y puedes abrir sobres sin límite para conseguir más.", 620f, 24f)) { text(l, W / 2, y, 24f, Color.WHITE, Paint.Align.CENTER, false); y += 32f }
        button(RectF(W / 2 - 300f, 450f, W / 2 - 10f, 516f), "Ver mi mazo", color = BLUE, size = 26f) { giftDialog = false; openCollection() }
        button(RectF(W / 2 + 10f, 450f, W / 2 + 300f, 516f), "¡A jugar!", size = 26f) { giftDialog = false; screen = Screen.SETUP }
    }

    // ---------------------------------------------------------------- CÓMO JUGAR
    private val howPages = arrayOf(
        "OBJETIVO\nTu castillo es tu mazo de 40 cartas. Cada vez que te hieren o debes robar, pierdes cartas del castillo. Pierde quien se quede sin cartas.\n\nTURNO\n1) Despiertas todo y robas 1 carta (el primer jugador no roba en su primer turno).\n2) Juegas 1 Oro por turno y las cartas que puedas pagar con tu oro disponible.\n3) Puedes atacar una vez con tus aliados.\n4) Terminas el turno.",
        "TIPOS DE CARTA\nOro: produce oro para pagar cartas. Aliado: criatura con Fuerza. Arma: se equipa a un aliado y le da Fuerza (y a veces habilidades). Tótem: efecto permanente. Talismán: efecto inmediato de un solo uso.\n\nRAZAS\nAlba, Ocaso, Bosque, Arena y Tormenta. Algunos tótems potencian a los aliados de una raza.",
        "COMBATE\nLos aliados nuevos no atacan hasta tu próximo turno (salvo Ímpetu). Los atacantes quedan cansados y no pueden bloquear en el turno rival.\nEl rival bloquea con aliados despiertos. Gana la mayor Fuerza; si empatan mueren ambos (Primer golpe gana los empates). Sin bloqueo, el aliado daña tu castillo: la mitad de su Fuerza redondeada hacia arriba (+1 con Asedio).\nHabilidades: Ímpetu (ataca al entrar), Vuelo (solo lo bloquean aliados con Vuelo), Primer golpe, Asedio.",
        "SOBRES Y COLECCIÓN\nAbre sobres ilimitados de cualquiera de las 5 ediciones. Cada sobre trae 11 cartas y la última es Rara o mejor. Rarezas: Normal, Poco común, Rara, Épica y Legendaria.\nTodas las cartas se guardan sin límite. En la Colección toca una carta para verla grande y añadirla a tu mazo (máx. 3 copias; el Oro Básico es ilimitado). Tu mazo debe tener 40 cartas para jugar.")

    private fun drawHowTo() {
        background()
        text("CÓMO JUGAR", W / 2, 80f, 52f, GOLD)
        panel(RectF(W / 2 - 520f, 110f, W / 2 + 520f, 620f))
        val tl = howPages[howPage].split("\n"); var y = 160f
        for (para in tl) { y = if (para.isEmpty()) y + 14f else paragraph(para, W / 2 - 480f, y, 960f, 24f, if (para == para.uppercase() && para.length < 30) GOLD else 0xFFE0E6EE.toInt()) }
        text("${howPage + 1}/${howPages.size}", W / 2, 668f, 24f)
        button(RectF(W / 2 - 330f, 640f, W / 2 - 150f, 700f), "Anterior", howPage > 0, GREY, 24f) { howPage-- }
        button(RectF(W / 2 + 150f, 640f, W / 2 + 330f, 700f), "Siguiente", howPage < howPages.size - 1, BLUE, 24f) { howPage++ }
        backBtn()
    }

    // ---------------------------------------------------------------- SETUP (dificultad)
    private fun drawSetup() {
        background()
        backBtn()
        text("ELIGE DIFICULTAD", W / 2, 100f, 54f, GOLD)
        val descs = arrayOf("La IA juega casi al azar: ataca y bloquea sin pensar.\nIdeal para aprender las reglas.",
            "La IA usa lógica: baja aliados por eficiencia, ataca si es seguro y bloquea cuando conviene.",
            "La IA evalúa todas las combinaciones de ataque, bloquea para sobrevivir y juega un mazo optimizado.")
        val cw = 320f; val gap = 24f; val x0 = W / 2 - (cw * 3 + gap * 2) / 2
        for (i in 0..2) {
            val r = RectF(x0 + i * (cw + gap), 140f, x0 + i * (cw + gap) + cw, 440f)
            panel(r, if (i == level) 0xEE3A2F12.toInt() else 0xEE1B2430.toInt())
            if (i == level) { paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f; paint.color = GOLD; cv.drawRoundRect(r, 22f, 22f, paint); paint.style = Paint.Style.FILL }
            text(DIFF_NAMES[i], r.centerX(), 200f, 44f, arrayOf(0xFF7DFFB0.toInt(), 0xFFFFD54F.toInt(), 0xFFFF6B5A.toInt())[i])
            var y = 250f; for (l in rr.wrap(descs[i], cw - 40f, 22f)) { text(l, r.centerX(), y, 22f, Color.WHITE, Paint.Align.CENTER, false); y += 28f }
            btns.add(Btn(RectF(r), { level = i; store.difficulty = i }))
        }
        val ds = store.deckSize(); val ok = ds == Game.DECK_SIZE
        text("Tu mazo: $ds/${Game.DECK_SIZE} cartas", W / 2, 500f, 30f, if (ok) 0xFF7DFFB0.toInt() else 0xFFFF6B5A.toInt())
        button(RectF(W / 2 - 360f, 530f, W / 2 - 20f, 600f), "Editar mazo", color = BLUE, size = 26f) { openCollection() }
        if (!ok) button(RectF(W / 2 + 20f, 530f, W / 2 + 360f, 600f), "Completar auto", color = GREEN, size = 26f) { store.autoFill() }
        else button(RectF(W / 2 + 20f, 530f, W / 2 + 360f, 600f), "¡COMENZAR!", size = 32f) { startBattle() }
    }

    // ---------------------------------------------------------------- COLECCIÓN
    private fun openCollection() { binderT = 0f; page = 0; detail = null; rebuildList(); screen = Screen.COLLECTION }

    private fun rebuildList() {
        colList = CardDB.ALL.filter { c ->
            (colEdition == -2 || c.edition == colEdition) && (colRarity == -1 || c.rarity.ordinal == colRarity) && (colMissing || store.count(c.id) > 0)
        }
        page = min(page, max(0, pageCount() - 1))
    }
    private fun pageCount() = max(1, (colList.size + 9) / 10)
    private fun turnPage(dir: Int) { val n = page + dir; if (n in 0 until pageCount()) { page = n; pageAnim = dir.toFloat() } }

    private fun drawCollection() {
        paint.style = Paint.Style.FILL
        paint.color = 0xFF2A1A10.toInt(); cv.drawRect(0f, 0f, W, H, paint)
        paint.color = 0xFF3B2618.toInt(); cv.drawRoundRect(36f, 10f, W - 14f, H - 10f, 30f, 30f, paint)
        paint.color = 0xFF1D2430.toInt(); cv.drawRoundRect(78f, 16f, W - 26f, H - 16f, 20f, 20f, paint)
        for (k in 0..2) { val cy = H * (0.2f + 0.3f * k); paint.color = 0xFFB0B7BF.toInt(); cv.drawCircle(56f, cy, 16f, paint); paint.color = 0xFF2A1A10.toInt(); cv.drawCircle(56f, cy, 7f, paint) }
        text("COLECCIÓN", 104f, 62f, 40f, GOLD, Paint.Align.LEFT)
        text("Únicas ${store.uniqueOwned()}/${CardDB.ALL.size - 1} · Total ${store.totalOwned()} cartas", 360f, 58f, 22f, 0xFFB8C4E0.toInt(), Paint.Align.LEFT, false)
        val ds = store.deckSize()
        text("Mazo $ds/${Game.DECK_SIZE}", W - safeR - 470f, 58f, 26f, if (ds == Game.DECK_SIZE) 0xFF7DFFB0.toInt() else 0xFFFFB74D.toInt(), Paint.Align.RIGHT)
        button(RectF(W - safeR - 450f, 24f, W - safeR - 270f, 74f), "Auto mazo", ds < Game.DECK_SIZE, GREEN, 22f) { store.autoFill(); toast("Mazo completado") }
        button(RectF(W - safeR - 252f, 24f, W - safeR - 130f, 74f), "Vaciar", ds > 0, RED, 22f) { store.setDeck(emptyList()) }
        button(RectF(W - safeR - 116f, 24f, W - safeR - 36f, 74f), "Menú", true, GREY, 22f) { screen = Screen.MENU }
        // filtros
        var fx = 104f
        val labels = arrayOf("Todas") + ED_SHORT
        for ((i, l) in labels.withIndex()) {
            val w = if (i == 0) 84f else 98f
            button(RectF(fx, 88f, fx + w, 128f), l, true, if (colEdition == i - 1 || (i == 0 && colEdition == -2)) ACCENT else GREY, 20f) { colEdition = if (i == 0) -2 else i - 1; rebuildList() }
            fx += w + 8f
        }
        val rl = if (colRarity < 0) "Rareza: todas" else "Rareza: " + Rarity.values()[colRarity].label
        button(RectF(fx + 10f, 88f, fx + 210f, 128f), rl, true, if (colRarity < 0) GREY else Rarity.values()[colRarity].color, 20f) { colRarity = if (colRarity >= 4) -1 else colRarity + 1; rebuildList() }
        button(RectF(fx + 220f, 88f, fx + 400f, 128f), if (colMissing) "Faltantes: sí" else "Faltantes: no", true, if (colMissing) BLUE else GREY, 20f) { colMissing = !colMissing; rebuildList() }
        // rejilla 5x2
        val cw = 168f; val ch = cw * 1.4f; val gap = 14f
        val gx = (78f + W - 26f) / 2f - (5 * cw + 4 * gap) / 2f
        val gy = 142f
        val start = page * 10
        val bt = binderT
        for (i in 0 until 10) {
            val col = i % 5; val row = i / 5
            val x = gx + col * (cw + gap) + pageAnim * 110f; val y = gy + row * (ch + gap)
            paint.color = 0x22FFFFFF; cv.drawRoundRect(x - 6f, y - 6f, x + cw + 6f, y + ch + 6f, 16f, 16f, paint)
            paint.color = 0x14000000; cv.drawRoundRect(x - 3f, y - 3f, x + cw + 3f, y + ch + 3f, 12f, 12f, paint)
            val c = colList.getOrNull(start + i) ?: continue
            val s = ((bt - 0.5f - i * 0.025f) * 4f).coerceIn(0f, 1f)
            if (s <= 0f) continue
            cv.save(); cv.scale(s, s, x + cw / 2, y + ch / 2)
            val n = store.count(c.id)
            rr.draw(cv, c, x, y, cw, n, n == 0, false, time)
            val inD = store.inDeck(c.id)
            if (inD > 0) { paint.color = BLUE; cv.drawRoundRect(x + cw * 0.3f, y + ch - 26f, x + cw * 0.7f, y + ch - 4f, 8f, 8f, paint); text("Mazo $inD", x + cw / 2, y + ch - 9f, 15f, Color.WHITE, Paint.Align.CENTER, false) }
            cv.restore()
            if (bt >= 1f) hits.add(Hit(RectF(x, y, x + cw, y + ch), H_CARD, start + i))
        }
        if (colList.isEmpty()) text("No hay cartas con este filtro", W / 2, 360f, 30f, 0xFFB8C4E0.toInt())
        button(RectF(W / 2 - 230f, 652f, W / 2 - 130f, 704f), "<", page > 0, GREY, 30f) { turnPage(-1) }
        text("Página ${page + 1}/${pageCount()}", W / 2, 688f, 26f)
        button(RectF(W / 2 + 130f, 652f, W / 2 + 230f, 704f), ">", page < pageCount() - 1, GREY, 30f) { turnPage(1) }
        if (bt < 1f) drawBinderCover(bt)
    }

    private fun drawBinderCover(t: Float) {
        val e = (t / 0.6f).coerceIn(0f, 1f); val ease = e * e * (3f - 2f * e)
        val a = ease * (PI / 2).toFloat()
        if (a >= (PI / 2).toFloat() - 0.01f) return
        btns.clear(); hits.clear()
        val k = cos(a)
        cv.save(); cv.scale(k, 1f, 0f, 0f)
        paint.style = Paint.Style.FILL
        paint.color = 0xFF4A2E1B.toInt(); cv.drawRect(0f, 0f, W, H, paint)
        paint.color = 0xFF5C3A24.toInt(); cv.drawRoundRect(30f, 24f, W - 30f, H - 24f, 30f, 30f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f; paint.color = 0xFFC9A227.toInt(); cv.drawRoundRect(60f, 54f, W - 60f, H - 54f, 24f, 24f, paint)
        paint.color = 0x66000000; cv.drawRoundRect(70f, 64f, W - 70f, H - 64f, 20f, 20f, paint); paint.style = Paint.Style.FILL
        text("COLECCIÓN", W / 2, 330f, 100f, GOLD)
        text("Crónicas Imperiales", W / 2, 400f, 40f, 0xFFE8D9A0.toInt())
        paint.color = GOLD; path.reset()
        for (i in 0 until 10) { val an = (i * PI / 5 - PI / 2).toFloat(); val rad = if (i % 2 == 0) 60f else 26f; if (i == 0) path.moveTo(W / 2 + cos(an) * rad, 520f + sin(an) * rad) else path.lineTo(W / 2 + cos(an) * rad, 520f + sin(an) * rad) }
        path.close(); cv.drawPath(path, paint)
        paint.color = CardRenderer.alpha(0xFF000000.toInt(), (a / (PI / 2).toFloat() * 170).toInt()); cv.drawRect(0f, 0f, W, H, paint)
        cv.restore()
        paint.color = 0xFFB0B7BF.toInt(); for (kk in 0..2) cv.drawCircle(56f * k + 12f, H * (0.2f + 0.3f * kk), 12f, paint)
    }

    private fun drawDetail() {
        val c = detail ?: return
        btns.clear(); hits.clear()
        paint.style = Paint.Style.FILL; paint.color = 0xDD000000.toInt(); cv.drawRect(0f, 0f, W, H, paint)
        val w = 330f; val x = W / 2 - w - 20f; val y = (H - w * 1.4f) / 2f
        rr.draw(cv, c, x, y, w, store.count(c.id), false, false, time)
        val px = W / 2 + 10f; var py = y + 20f
        for (l in rr.wrap(c.name, 400f, 34f)) { text(l, px, py + 30f, 34f, Color.WHITE, Paint.Align.LEFT); py += 40f }
        py += 8f
        text("${c.type.label} · ${c.race.label}", px, py + 20f, 24f, c.race.color, Paint.Align.LEFT); py += 38f
        text(c.rarity.label, px, py + 20f, 26f, c.rarity.color, Paint.Align.LEFT); py += 36f
        text(c.editionName() + if (c.edition >= 0) " · ${c.number}/80" else "", px, py + 18f, 22f, 0xFFB0BAC5.toInt(), Paint.Align.LEFT, false); py += 40f
        val n = store.count(c.id)
        text("Tienes: " + (if (n >= Store.INF) "∞" else "$n"), px, py + 24f, 30f, GOLD, Paint.Align.LEFT); py += 42f
        text("En tu mazo: ${store.inDeck(c.id)}/" + (if (c.id == Store.BASIC) "∞" else "${Store.MAX_COPIES}") + "   (Mazo ${store.deckSize()}/${Game.DECK_SIZE})", px, py + 22f, 24f, 0xFF7DFFB0.toInt(), Paint.Align.LEFT, false); py += 44f
        button(RectF(px, py, px + 190f, py + 62f), "+ Al mazo", store.canAdd(c), GREEN, 26f) { store.addToDeck(c) }
        button(RectF(px + 206f, py, px + 396f, py + 62f), "- Quitar", store.inDeck(c.id) > 0, RED, 26f) { store.removeFromDeck(c); if (screen == Screen.COLLECTION) rebuildList() }
        button(RectF(px, py + 78f, px + 396f, py + 138f), "Cerrar", true, GREY, 26f) { detail = null }
        hits.add(Hit(RectF(0f, 0f, W, H), H_CLOSE, 0))
    }

    // ---------------------------------------------------------------- SOBRES
    private fun drawPack(x: Float, y: Float, w: Float, h: Float, ed: Int, tear: Float) {
        val cA = ED_RACES[ed][0].color; val cB = ED_RACES[ed][1].color
        paint.style = Paint.Style.FILL
        val top = h * 0.09f
        cv.save()
        if (tear > 0f) cv.clipRect(x - 10f, y + top, x + w + 10f, y + h + 10f)
        for (i in 0 until 14) { paint.color = CardRenderer.mix(cA, cB, i / 13f); cv.drawRect(x, y + h * i / 14f, x + w, y + h * (i + 1) / 14f + 1f, paint) }
        val sx = x + ((time * 0.35f) % 1.6f - 0.3f) * w
        paint.color = 0x33FFFFFF; path.reset(); path.moveTo(sx, y); path.lineTo(sx + w * 0.2f, y); path.lineTo(sx + w * 0.05f, y + h); path.lineTo(sx - w * 0.15f, y + h); path.close()
        cv.save(); cv.clipRect(x, y, x + w, y + h); cv.drawPath(path, paint); cv.restore()
        paint.color = 0x55000000; for (i in 0 until 12) { val zx = x + w * i / 12f; path.reset(); path.moveTo(zx, y + h); path.lineTo(zx + w / 24f, y + h - 12f); path.lineTo(zx + w / 12f, y + h); path.close(); cv.drawPath(path, paint) }
        paint.color = 0xFF0B0F14.toInt(); cv.drawCircle(x + w / 2, y + h * 0.45f, w * 0.27f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f; paint.color = GOLD; cv.drawCircle(x + w / 2, y + h * 0.45f, w * 0.27f, paint); paint.style = Paint.Style.FILL
        paint.color = GOLD; path.reset()
        for (i in 0 until 10) { val a = (i * PI / 5 - PI / 2).toFloat(); val rad = if (i % 2 == 0) w * 0.22f else w * 0.09f; if (i == 0) path.moveTo(x + w / 2 + cos(a) * rad, y + h * 0.45f + sin(a) * rad) else path.lineTo(x + w / 2 + cos(a) * rad, y + h * 0.45f + sin(a) * rad) }
        path.close(); cv.drawPath(path, paint)
        text("CRÓNICAS IMPERIALES", x + w / 2, y + h * 0.17f, w * 0.075f, Color.WHITE)
        val nl = rr.wrap(CardDB.EDITION_NAMES[ed], w * 0.85f, w * 0.11f)
        for ((i, l) in nl.withIndex()) text(l, x + w / 2, y + h * 0.79f + i * w * 0.13f, w * 0.11f, GOLD)
        text("${CardDB.PACK_SIZE} CARTAS", x + w / 2, y + h * 0.93f, w * 0.07f, Color.WHITE)
        cv.restore()
        if (tear > 0f) {
            cv.save(); cv.translate(x + tear * w * 0.7f, y - tear * h * 0.25f); cv.rotate(tear * 40f, x + w / 2, y)
            paint.color = CardRenderer.alpha(CardRenderer.mix(cA, cB, 0f), ((1f - tear) * 255).toInt()); cv.drawRect(0f, 0f, w, top, paint)
            cv.restore()
        } else {
            paint.color = 0x66000000; path.reset(); for (i in 0 until 12) { val zx = x + w * i / 12f; path.moveTo(zx, y); path.lineTo(zx + w / 24f, y + 12f); path.lineTo(zx + w / 12f, y) }; cv.drawPath(path, paint)
        }
    }

    private fun drawPacks() {
        background()
        backBtn()
        text("SOBRES", W / 2, 70f, 52f, GOLD)
        text("Aperturas ilimitadas · Sobres abiertos: ${store.packsOpened}", W / 2, 108f, 24f, 0xFFB8C4E0.toInt(), Paint.Align.CENTER, false)
        val pw = 250f; val ph = 360f; val px = W * 0.27f - pw / 2; val py = 150f
        drawPack(px, py + sin(time * 1.5f) * 6f, pw, ph, packSel, 0f)
        button(RectF(px - 90f, py + 140f, px - 20f, py + 220f), "<", true, GREY, 38f) { packSel = (packSel + CardDB.EDITIONS - 1) % CardDB.EDITIONS }
        button(RectF(px + pw + 20f, py + 140f, px + pw + 90f, py + 220f), ">", true, GREY, 38f) { packSel = (packSel + 1) % CardDB.EDITIONS }
        text(CardDB.EDITION_NAMES[packSel], W * 0.27f, 560f, 34f, Color.WHITE)
        var y = 592f; for (l in rr.wrap(CardDB.EDITION_BLURBS[packSel], 460f, 21f)) { text(l, W * 0.27f, y, 21f, 0xFFB8C4E0.toInt(), Paint.Align.CENTER, false); y += 26f }
        val r = RectF(W * 0.52f, 140f, W - safeR - 40f, 640f); panel(r)
        text("Probabilidad por carta", r.centerX(), 190f, 30f, Color.WHITE)
        for (i in 0 until 5) {
            val ra = Rarity.values()[i]; val yy = 245f + i * 52f
            paint.color = ra.color; cv.drawRoundRect(r.left + 36f, yy - 26f, r.left + 56f, yy - 6f, 5f, 5f, paint)
            text(ra.label, r.left + 70f, yy - 8f, 26f, ra.color, Paint.Align.LEFT)
            text(String.format(java.util.Locale.US, "%.1f%%", CardDB.ODDS[i]), r.right - 40f, yy - 8f, 26f, Color.WHITE, Paint.Align.RIGHT)
        }
        paragraph("Cada sobre trae ${CardDB.PACK_SIZE} cartas. La última carta es Rara o mejor (Rara 80%, Épica 17%, Legendaria 3%).", r.left + 36f, 520f, r.width() - 72f, 21f)
        val own = CardDB.BY_EDITION[packSel].count { store.count(it.id) > 0 }
        text("Esta edición: $own/${CardDB.BY_EDITION[packSel].size} cartas únicas", r.centerX(), 585f, 22f, GOLD, Paint.Align.CENTER, false)
        button(RectF(r.left + 40f, 596f, r.right - 40f, 636f), "ABRIR SOBRE", true, ACCENT, 28f) { startOpen(packSel) }
    }

    // ---------------------------------------------------------------- APERTURA
    private fun startOpen(ed: Int) {
        openEd = ed
        val cards = CardDB.pack(ed, rnd)
        val run = HashMap<String, Int>()
        val counts = IntArray(cards.size)
        for ((i, c) in cards.withIndex()) { val base = run.getOrPut(c.id) { store.count(c.id) }; run[c.id] = base + 1; counts[i] = base + 1 }
        store.addAll(cards); store.packsOpened = store.packsOpened + 1
        openCards = cards; openCounts = counts; openStage = 0; openT = 0f; cur = -1; flipT = 1f; detail = null
        screen = Screen.OPEN
    }

    private fun openTap() {
        when (openStage) {
            0 -> { openStage = 1; openT = 0f; beep(ToneGenerator.TONE_PROP_BEEP, 60) }
            3 -> { if (flipT < 1f) return; if (cur < openCards.size - 1) { cur++; flipT = 0f } else { openStage = 4 } }
        }
    }

    private fun drawOpen() {
        background()
        when (openStage) {
            0, 1, 2 -> {
                val pw = 280f; val ph = 400f
                var rot = 0f; var ox = 0f
                if (openStage == 1) { rot = sin(openT * 40f) * (3f + openT * 5f); ox = sin(openT * 55f) * 4f }
                val glow = if (openStage == 1) openT / 0.9f else 0f
                paint.color = CardRenderer.alpha(GOLD, (60 * glow + 20).toInt()); cv.drawCircle(W / 2, 360f, 260f + 40f * glow, paint)
                cv.save(); cv.rotate(rot, W / 2, 500f)
                drawPack(W / 2 - pw / 2 + ox, 150f + (if (openStage == 0) sin(time * 2f) * 8f else 0f), pw, ph, openEd, if (openStage == 2) (openT / 0.7f).coerceIn(0f, 1f) else 0f)
                cv.restore()
                if (openStage == 0) text("Toca para abrir el sobre", W / 2, 640f, 32f, Color.WHITE)
                backBtn("Volver") { screen = Screen.PACKS }
            }
            3 -> drawReveal()
            else -> drawSummary()
        }
    }

    private fun drawReveal() {
        val n = openCards.size
        val w = 300f; val x = W / 2 - w / 2 - 140f; val y = 120f
        for (k in 3 downTo 1) if (cur + k < n - 0) { rr.drawBack(cv, x + k * 10f, y + k * 6f, w, time) }
        if (cur >= 0) {
            val c = openCards[cur]
            val rc = c.rarity.color
            if (c.rarity.ordinal >= Rarity.RARA.ordinal && flipT >= 1f) { for (i in 0..3) { paint.color = CardRenderer.alpha(rc, 28); cv.drawCircle(x + w / 2, y + w * 0.7f, 250f + i * 40f + sin(time * 2f) * 10f, paint) } }
            val sx = abs(cos(flipT * PI.toFloat()))
            cv.save(); cv.scale(max(0.02f, sx), 1f, x + w / 2, y + w * 0.7f)
            if (flipT < 0.5f) rr.drawBack(cv, x, y, w, time) else rr.draw(cv, c, x, y, w, openCounts[cur], false, false, time)
            cv.restore()
            if (flipT >= 1f) {
                val px = x + w + 70f
                text(c.rarity.label.uppercase(), px, 260f, 46f, rc, Paint.Align.LEFT)
                text(if (openCounts[cur] == 1) "¡NUEVA!" else "Ya tenías ${openCounts[cur] - 1}", px, 310f, 34f, if (openCounts[cur] == 1) 0xFF7DFFB0.toInt() else 0xFFB8C4E0.toInt(), Paint.Align.LEFT)
                text("Ahora tienes ${openCounts[cur]}", px, 352f, 26f, GOLD, Paint.Align.LEFT)
                text(c.name, px, 400f, 24f, Color.WHITE, Paint.Align.LEFT, false)
                text("Toca para continuar", px, 470f, 26f, 0xFFB8C4E0.toInt(), Paint.Align.LEFT, false)
            }
        } else text("Toca para dar vuelta la primera carta", W / 2, 640f, 28f, Color.WHITE)
        text("${max(0, cur + 1)}/$n", W - safeR - 60f, 60f, 30f)
        button(RectF(W - safeR - 220f, 90f, W - safeR - 20f, 150f), "Saltar", true, GREY, 24f) { openStage = 4 }
    }

    private fun drawSummary() {
        text("¡Sobre abierto! · ${CardDB.EDITION_NAMES[openEd]}", W / 2, 54f, 38f, GOLD)
        val cw = min(176f, (W - 80f - 5 * 12f) / 6f); val ch = cw * 1.4f
        val gx = (W - (6 * cw + 5 * 12f)) / 2f
        for ((i, c) in openCards.withIndex()) {
            val x = gx + (i % 6) * (cw + 12f); val y = 80f + (i / 6) * (ch + 12f)
            rr.draw(cv, c, x, y, cw, openCounts[i], false, false, time)
            hits.add(Hit(RectF(x, y, x + cw, y + ch), H_SUMMARY, i))
        }
        text("Toca una carta para verla en grande", W / 2, 80f + 2 * (ch + 12f) + 26f, 22f, 0xFFB8C4E0.toInt(), Paint.Align.CENTER, false)
        val by = H - 66f
        button(RectF(W / 2 - 440f, by, W / 2 - 160f, by + 54f), "Abrir otro", true, ACCENT, 26f) { startOpen(openEd) }
        button(RectF(W / 2 - 140f, by, W / 2 + 140f, by + 54f), "Colección", true, BLUE, 26f) { openCollection() }
        button(RectF(W / 2 + 160f, by, W / 2 + 440f, by + 54f), "Otros sobres", true, GREY, 26f) { screen = Screen.PACKS }
    }

    // ---------------------------------------------------------------- BATALLA: lógica
    private fun startBattle() {
        val deck = store.deckCards()
        if (deck.size != Game.DECK_SIZE) { toast("Tu mazo debe tener ${Game.DECK_SIZE} cartas"); return }
        val gm = Game(deck, CardDB.aiDeck(level, rnd), "Tú", "IA " + DIFF_NAMES[level], rnd)
        game = gm; ai = AI(level, rnd)
        attackSel.clear(); blockMap.clear(); blockAttackers = emptyList(); selBlocker = null; pending = null
        selHand = -1; preview = null; attacked = false; quitDialog = false
        if (rnd.nextBoolean()) { gm.beginTurn(0); bPhase = P_MAIN } else { gm.beginTurn(1); bPhase = P_AI; aiStage = 0; aiTimer = 1.2f }
        screen = Screen.BATTLE
    }

    private fun finishBattle() {
        val gm = game ?: return
        if (bPhase == P_OVER) return
        bPhase = P_OVER
        if (gm.winner == 0) { store.wins = store.wins + 1; burst(W / 2, 300f, 120, GOLD); flashColor = GOLD; flash = 0.8f; beep(ToneGenerator.TONE_CDMA_CONFIRM, 400) } else beep(ToneGenerator.TONE_PROP_NACK, 400)
    }

    private fun afterAction() { val gm = game ?: return; if (gm.winner >= 0) finishBattle() }

    private fun reason(gm: Game, c: Card): String = when {
        c.type == Type.ORO -> "Ya jugaste un oro este turno"
        c.cost > gm.goldAvail(0) -> "Oro insuficiente (necesitas ${c.cost}, tienes ${gm.goldAvail(0)})"
        gm.needsTarget(c) -> "No hay objetivos válidos"
        else -> "No se puede jugar"
    }

    private fun tapHand(i: Int) {
        val gm = game ?: return
        val c = gm.s[0].hand.getOrNull(i) ?: return
        preview = c
        if (bPhase == P_TARGET) { pending = null; bPhase = P_MAIN }
        if (bPhase != P_MAIN) return
        if (selHand == i) tryPlay(i) else selHand = i
    }

    private fun tryPlay(i: Int) {
        val gm = game ?: return
        val c = gm.s[0].hand.getOrNull(i) ?: return
        if (!gm.canPlay(0, c)) { toast(reason(gm, c)); return }
        if (gm.needsTarget(c)) { pending = c; bPhase = P_TARGET; return }
        gm.play(0, c, null); selHand = -1; afterAction()
    }

    private fun tapMyAlly(i: Int) {
        val gm = game ?: return
        val a = gm.s[0].allies.getOrNull(i) ?: return
        preview = a.card
        when (bPhase) {
            P_TARGET -> { val p = pending; if (p != null && gm.targets(0, p).contains(a)) { gm.play(0, p, a); pending = null; selHand = -1; bPhase = P_MAIN; afterAction() } }
            P_ATTACK -> if (gm.canAttack(a)) { if (attackSel.contains(a)) attackSel.remove(a) else attackSel.add(a) } else toast(if (a.tapped) "Ese aliado está cansado" else "Aliado recién jugado: no puede atacar")
            P_BLOCK -> if (!a.tapped) { if (blockMap.containsValue(a)) { val it = blockMap.entries.iterator(); while (it.hasNext()) if (it.next().value === a) it.remove() } else selBlocker = a }
        }
    }

    private fun tapOppAlly(i: Int) {
        val gm = game ?: return
        val a = gm.s[1].allies.getOrNull(i) ?: return
        preview = a.card
        when (bPhase) {
            P_TARGET -> { val p = pending; if (p != null && gm.targets(0, p).contains(a)) { gm.play(0, p, a); pending = null; selHand = -1; bPhase = P_MAIN; afterAction() } }
            P_BLOCK -> { val b = selBlocker; if (b != null && blockAttackers.contains(a)) { if (gm.canBlock(b, a)) { val it = blockMap.entries.iterator(); while (it.hasNext()) if (it.next().value === b) it.remove(); blockMap[a] = b; selBlocker = null } else toast("Solo un aliado con Vuelo puede bloquear a un atacante con Vuelo") } }
        }
    }

    private fun doPlayerAttack() {
        val gm = game ?: return; val a = ai ?: return
        if (attackSel.isEmpty()) return
        val list = ArrayList(attackSel)
        gm.declareAttackers(0, list)
        gm.resolveCombat(0, list, a.chooseBlocks(gm, 1, list))
        attackSel.clear(); attacked = true; bPhase = P_MAIN; afterAction()
    }

    private fun endPlayerTurn() {
        val gm = game ?: return
        if (bPhase != P_MAIN) return
        gm.endTurn(); selHand = -1; attacked = false
        gm.beginTurn(1)
        if (gm.winner >= 0) { finishBattle(); return }
        bPhase = P_AI; aiStage = 0; aiTimer = 1.0f
    }

    private fun confirmBlocks() {
        val gm = game ?: return
        gm.resolveCombat(1, blockAttackers, blockMap)
        blockAttackers = emptyList(); blockMap.clear(); selBlocker = null
        aiStage = 3; aiTimer = 1.0f; bPhase = P_AI
        afterAction()
    }

    private fun aiAct() {
        val gm = game ?: return; val a = ai ?: return
        if (gm.winner >= 0) { finishBattle(); return }
        when (aiStage) {
            0 -> if (a.mainStep(gm, 1, true)) aiTimer = 0.8f else { aiStage = 1; aiTimer = 0.5f }
            1 -> {
                val atk = a.chooseAttackers(gm, 1)
                if (atk.isEmpty()) { aiStage = 3; aiTimer = 0.4f }
                else {
                    gm.declareAttackers(1, atk)
                    if (gm.anyBlockPossible(0, atk)) { blockAttackers = ArrayList(atk); blockMap.clear(); selBlocker = null; bPhase = P_BLOCK }
                    else { gm.resolveCombat(1, atk, null); aiStage = 3; aiTimer = 1.0f; afterAction() }
                }
            }
            3 -> if (a.mainStep(gm, 1, false)) aiTimer = 0.8f else { aiStage = 4; aiTimer = 0.4f }
            4 -> { gm.endTurn(); gm.beginTurn(0); attacked = false; selHand = -1; bPhase = P_MAIN; afterAction() }
        }
    }

    // ---------------------------------------------------------------- BATALLA: dibujo
    private fun slotX(n: Int, i: Int, w: Float, bx0: Float, bx1: Float): Float {
        val avail = bx1 - bx0
        val step = if (n <= 1) 0f else min(w + 14f, (avail - w) / (n - 1))
        val total = if (n <= 1) w else (n - 1) * step + w
        return bx0 + (avail - total) / 2f + i * step
    }

    private fun outline(r: RectF, color: Int, width: Float = 5f) {
        paint.style = Paint.Style.STROKE; paint.strokeWidth = width; paint.color = color
        cv.drawRoundRect(r.left - 3f, r.top - 3f, r.right + 3f, r.bottom + 3f, 10f, 10f, paint); paint.style = Paint.Style.FILL
    }

    private fun drawAllies(gm: Game, side: Int, y: Float, bx0: Float, bx1: Float) {
        val list = gm.s[side].allies; val w = 100f
        for ((i, a) in list.withIndex()) {
            val x = slotX(list.size, i, w, bx0, bx1)
            val r = RectF(x, y, x + w, y + w * 1.4f)
            allyPos[a] = r
            cv.save(); if (a.tapped) cv.rotate(8f, x + w / 2, y + 70f)
            rr.draw(cv, a.card, x, y, w, -1, false, true, time, gm.strength(side, a))
            if (side == 0 && a.sick && !a.tapped) text("zz", x + w * 0.5f, y + 82f, 24f, 0xFFB0D0FF.toInt())
            cv.restore()
            val wp = a.weapon
            if (wp != null) { paint.color = 0xFF0B0F14.toInt(); cv.drawRoundRect(x + 4f, y + 124f, x + 46f, y + 140f, 6f, 6f, paint); text("+${wp.str}", x + 25f, y + 137f, 14f, GOLD, Paint.Align.CENTER, false) }
            if (a.buff != 0) text("+${a.buff}", x + 80f, y + 20f, 18f, 0xFF7DFFB0.toInt())
            when {
                side == 0 && attackSel.contains(a) -> outline(r, 0xFFFF5252.toInt())
                bPhase == P_TARGET && pending != null && gm.targets(0, pending!!).contains(a) -> outline(r, 0xFF69F0AE.toInt())
                side == 1 && bPhase == P_BLOCK && blockAttackers.contains(a) -> outline(r, 0xFFFFB74D.toInt())
                side == 0 && selBlocker === a -> outline(r, 0xFF40C4FF.toInt())
                side == 0 && bPhase == P_ATTACK && gm.canAttack(a) -> outline(r, 0x88FFFFFF.toInt(), 2f)
            }
            hits.add(Hit(r, if (side == 0) H_MYALLY else H_OPPALLY, i))
        }
    }

    private fun totems(gm: Game, side: Int, x0: Float, y: Float) {
        for ((i, t) in gm.s[side].totems.withIndex()) {
            val x = x0 + i * 56f
            rr.draw(cv, t, x, y, 48f, -1, false, true, time)
            hits.add(Hit(RectF(x, y, x + 48f, y + 67f), if (side == 0) H_MYTOTEM else H_OPPTOTEM, i))
        }
    }

    private fun drawBattle() {
        val gm = game ?: return
        val bx0 = safeL + 236f; val bx1 = W - safeR - 240f
        allyPos.clear()
        paint.style = Paint.Style.FILL; paint.color = 0xFF0E131A.toInt(); cv.drawRect(0f, 0f, W, H, paint)
        paint.color = 0xFF17212D.toInt(); cv.drawRoundRect(bx0 - 12f, 64f, bx1 + 12f, 548f, 24f, 24f, paint)
        paint.color = 0x18FFFFFF; cv.drawRect(bx0, 251f, bx1, 253f, paint)
        val o = gm.s[1]; val me = gm.s[0]
        text("${o.name}", safeL + 18f, 40f, 26f, 0xFFFF8A80.toInt(), Paint.Align.LEFT)
        text("Castillo ${o.deck.size}   Mano ${o.hand.size}   Oro ${gm.goldAvail(1)}/${gm.goldTotal(1)}   Cem. ${o.grave.size}", safeL + 190f, 40f, 22f, Color.WHITE, Paint.Align.LEFT, false)
        totems(gm, 1, bx1 - 280f, 0f)
        button(RectF(W - safeR - 150f, 12f, W - safeR - 16f, 56f), "Rendirse", true, RED, 20f) { quitDialog = true }
        drawAllies(gm, 1, 72f, bx0, bx1)
        drawAllies(gm, 0, 300f, bx0, bx1)
        // líneas de bloqueo
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 5f; paint.color = 0xFF40C4FF.toInt()
        for ((att, blk) in blockMap) { val ra = allyPos[att]; val rb = allyPos[blk]; if (ra != null && rb != null) cv.drawLine(rb.centerX(), rb.top, ra.centerX(), ra.bottom, paint) }
        paint.style = Paint.Style.FILL
        val hint = when (bPhase) {
            P_MAIN -> if (attacked) "Tu turno: ya atacaste. Juega cartas o termina el turno" else "Tu turno: toca una carta de tu mano (otra vez para jugarla)"
            P_ATTACK -> "Elige los aliados que atacarán y pulsa ¡Atacar!"
            P_TARGET -> "Elige un objetivo para ${pending?.name ?: ""}"
            P_AI -> "Turno de ${o.name}..."
            P_BLOCK -> "¡${o.name} ataca! Toca tu bloqueador y luego al atacante"
            else -> ""
        }
        text(hint, (bx0 + bx1) / 2, 240f, 22f, GOLD, Paint.Align.CENTER, false)
        // info jugador
        for ((i, g) in me.golds.withIndex()) {
            val gx = bx0 + 16f + i * 26f; val gy = 470f
            paint.color = if (g.tapped) 0xFF4A4030.toInt() else GOLD; cv.drawCircle(gx, gy, 11f, paint)
            if (g.value > 1) { paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; paint.color = Color.WHITE; cv.drawCircle(gx, gy, 11f, paint); paint.style = Paint.Style.FILL }
        }
        text("Oro ${gm.goldAvail(0)}/${gm.goldTotal(0)}${if (me.oroPlayed) "  (oro jugado)" else ""}", bx0 + 4f, 507f, 22f, GOLD, Paint.Align.LEFT, false)
        text("Castillo ${me.deck.size}   Mano ${me.hand.size}   Cem. ${me.grave.size}", bx0 + 250f, 507f, 22f, Color.WHITE, Paint.Align.LEFT, false)
        totems(gm, 0, bx1 - 280f, 452f)
        // mano
        val w = 112f; val hand = me.hand
        for ((i, c) in hand.withIndex()) {
            val x = slotX(hand.size, i, w, bx0, bx1); val y = 558f - (if (i == selHand && bPhase == P_MAIN) 36f else 0f)
            val playable = bPhase == P_MAIN && gm.canPlay(0, c)
            rr.draw(cv, c, x, y, w, -1, bPhase == P_MAIN && !playable, true, time)
            if (i == selHand && bPhase == P_MAIN) outline(RectF(x, y, x + w, y + w * 1.4f), GOLD)
            hits.add(Hit(RectF(x, y, x + w, y + w * 1.4f), H_HAND, i))
        }
        // preview
        val pv = preview
        if (pv != null) rr.draw(cv, pv, safeL + 14f, 70f, 200f, -1, false, false, time)
        else { text("Toca una carta", safeL + 114f, 190f, 22f, 0xFF9FB0D0.toInt(), Paint.Align.CENTER, false); text("para verla", safeL + 114f, 218f, 22f, 0xFF9FB0D0.toInt(), Paint.Align.CENTER, false) }
        // log
        val px = W - safeR - 224f
        panel(RectF(px, 70f, px + 208f, 326f), 0xDD111820.toInt())
        val lines = ArrayList<String>()
        for (e in gm.log.takeLast(9)) lines.addAll(rr.wrap(e, 188f, 16f))
        var ly = 94f; for (l in lines.takeLast(13)) { text(l, px + 10f, ly, 16f, 0xFFCFD8E3.toInt(), Paint.Align.LEFT, false); ly += 18.5f }
        // botones
        when (bPhase) {
            P_MAIN -> {
                button(RectF(px, 336f, px + 208f, 398f), "Jugar carta", selHand in hand.indices, GREEN, 24f) { tryPlay(selHand) }
                button(RectF(px, 408f, px + 208f, 470f), "Atacar", !attacked && gm.readyAttackers(0).isNotEmpty(), RED, 24f) { attackSel.clear(); bPhase = P_ATTACK }
                button(RectF(px, 480f, px + 208f, 542f), "Fin de turno", true, ACCENT, 24f) { endPlayerTurn() }
            }
            P_ATTACK -> {
                button(RectF(px, 336f, px + 208f, 420f), "¡ATACAR! (${attackSel.size})", attackSel.isNotEmpty(), RED, 26f) { doPlayerAttack() }
                button(RectF(px, 436f, px + 208f, 498f), "Cancelar", true, GREY, 24f) { attackSel.clear(); bPhase = P_MAIN }
            }
            P_TARGET -> button(RectF(px, 336f, px + 208f, 398f), "Cancelar", true, GREY, 24f) { pending = null; bPhase = P_MAIN }
            P_BLOCK -> button(RectF(px, 336f, px + 208f, 420f), "Confirmar bloqueos (${blockMap.size})", true, BLUE, 22f) { confirmBlocks() }
        }
        if (bPhase == P_OVER) drawBattleOver(gm)
        if (quitDialog) drawQuit()
    }

    private fun drawBattleOver(gm: Game) {
        btns.clear(); hits.clear()
        paint.color = 0xCC000000.toInt(); cv.drawRect(0f, 0f, W, H, paint)
        panel(RectF(W / 2 - 330f, 190f, W / 2 + 330f, 500f))
        val win = gm.winner == 0
        text(if (win) "¡VICTORIA!" else "DERROTA", W / 2, 290f, 72f, if (win) GOLD else 0xFFFF6B5A.toInt())
        text("Turnos: ${gm.turnNo}   ·   Dificultad: ${DIFF_NAMES[level]}", W / 2, 340f, 24f, 0xFFB8C4E0.toInt(), Paint.Align.CENTER, false)
        button(RectF(W / 2 - 300f, 390f, W / 2 - 10f, 460f), "Revancha", true, ACCENT, 28f) { startBattle() }
        button(RectF(W / 2 + 10f, 390f, W / 2 + 300f, 460f), "Menú", true, GREY, 28f) { screen = Screen.MENU }
    }

    private fun drawQuit() {
        btns.clear(); hits.clear()
        paint.color = 0xCC000000.toInt(); cv.drawRect(0f, 0f, W, H, paint)
        panel(RectF(W / 2 - 300f, 230f, W / 2 + 300f, 460f))
        text("¿Rendirte y salir de la partida?", W / 2, 300f, 32f)
        button(RectF(W / 2 - 270f, 350f, W / 2 - 10f, 420f), "Sí, salir", true, RED, 26f) { quitDialog = false; screen = Screen.MENU }
        button(RectF(W / 2 + 10f, 350f, W / 2 + 270f, 420f), "Seguir", true, GREEN, 26f) { quitDialog = false }
    }
}

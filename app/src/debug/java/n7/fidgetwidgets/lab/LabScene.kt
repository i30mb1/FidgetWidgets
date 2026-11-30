package n7.fidgetwidgets.lab

import androidx.compose.remote.core.RemoteContext
import androidx.compose.remote.core.operations.Header
import androidx.compose.remote.core.operations.Theme
import androidx.compose.remote.core.operations.Utils
import androidx.compose.remote.core.operations.layout.managers.BoxLayout
import androidx.compose.remote.core.operations.layout.modifiers.GraphicsLayerModifierOperation as GL
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.RemoteComposeWriter
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.floor
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.GraphicsLayerModifier
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.sin

/**
 * DEBUG ONLY: five engine checks from the capabilities research (29.11.2026) in one 4×2 widget.
 *  1 canvas   — a dot circles and is painted into a bitmap that is never erased: a growing ring of
 *               dots means the bitmap keeps its pixels between frames.
 *  2 sparks   — `impulse` + 40 particles, a burst every 2.5 s.
 *  3 colours  — named colours the player may replace with the launcher's theme colours, and the
 *               `setTheme` blocks (only one of «ТЁМНАЯ» / «СВЕТЛАЯ» should show).
 *  4 3D card  — a box with a graphics layer: Y rotation, camera distance, shadow.
 *  5 update   — [value] comes from a float constant; [update] makes a DOC_DATA_UPDATE document
 *               that replaces it. The frame counter lives in the particle memory: it keeps
 *               counting if the update kept the memory, and restarts if the document was rebuilt.
 */
object LabScene {
    private const val W = 960f
    private const val H = 440f
    private const val BG = 0xFF111111.toInt()
    private const val CARD = 0xFF1C1C1C.toInt()
    private const val TXT = 0xFFE8E8E8.toInt()
    private const val DIM = 0xFF8A8A8A.toInt()
    private const val RED = 0xFFD71921.toInt()
    private const val GREY = 0xFF555555.toInt()

    var lastValueId = 0
        private set

    fun document(profile: Profile, value: Float): ByteArray {
        val ids = FloatArray(1)
        build(profile, null, ids, value)
        return build(profile, ids.copyOf(), ids, value)
    }

    /** Data-only document: the same first float id, a new value. */
    fun update(profile: Profile, value: Float): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, W.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, H.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_DATA_UPDATE, 1),
        )
        var id = 0
        val doc = RemoteComposeContextAndroid(profile, *header) {
            id = Utils.idFromNan(addFloatConstant(value))
        }
        check(id == lastValueId) { "update id $id != document id $lastValueId" }
        return doc.buffer().copyOf(doc.bufferSize())
    }

    private fun build(profile: Profile, known: FloatArray?, state: FloatArray, value: Float): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, W.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, H.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Engine lab"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 60),
        )
        val doc = RemoteComposeContextAndroid(profile, *header) {
            // Must stay the very first id of the document: the update document repeats it.
            val valueId = addFloatConstant(value)
            lastValueId = Utils.idFromNan(valueId)

            val accent = addNamedColor("android.colorAccent", GREY)
            val primary = addNamedColor("android.colorPrimary", GREY)
            val sys = addNamedColor("color.system_accent1_500", GREY)
            val textCol = addNamedColor("android.textColorPrimary", GREY)

            val zero = floatArrayOf(0f)
            val memory = createParticles(state, arrayOf(if (known == null) zero else floatArrayOf(known[0])), 1)
            val bmpA = writer.createBitmap(100, 100)
            val bmpB = writer.createBitmap(100, 100)

            val layer = GraphicsLayerModifier().apply {
                setFloatAttribute(GL.ROTATION_Y, (ContinuousSec() * 70f).toFloat())
                setFloatAttribute(GL.CAMERA_DISTANCE, 6f)
                setFloatAttribute(GL.SHADOW_ELEVATION, 24f)
                setIntAttribute(GL.SHAPE, GL.SHAPE_ROUND_RECT)
                setFloatAttribute(GL.SHAPE_RADIUS, 28f)
            }

            root {
                row(RecordingModifier().fillMaxSize().background(BG), 0, 0) {
                    canvas(RecordingModifier().fillMaxHeight().horizontalWeight(3f)) {
                        val s = min(ComponentWidth() / 720f, ComponentHeight() / H)
                        scale(s.toFloat(), s.toFloat())
                        fun label(text: String, x: Float, y: Float) {
                            painter.setColor(DIM).setTextSize(24f).commit()
                            drawTextAnchored(text, x, y, -1f, 0f, 0)
                        }
                        val t = ContinuousSec()

                        // ---- 1: persistent canvas
                        label("1 ХОЛСТ", 20f, 40f)
                        // a: erased every frame (one dot), b: kept (a ring of dots), c: pooled offscreen, kept
                        val dot = { bmp: Int, mode: Int, r: Float ->
                            writer.drawOnBitmap(bmp, mode, 0)
                            painter.setColor(RED).commit()
                            drawCircle(
                                (cos(t * 1.3f) * 30f + 50f).toFloat(),
                                (sin(t * 1.3f) * 30f + 50f).toFloat(),
                                r,
                            )
                            writer.drawOnBitmap(0, 0, 0)
                        }
                        dot(bmpA, 0, 6f)
                        dot(bmpB, 1, 4f)
                        listOf(bmpA to 20f, bmpB to 120f).forEach { (b, x) ->
                            painter.setColor(CARD).commit()
                            drawRect(x, 60f, x + 100f, 160f)
                            writer.drawBitmap(b, x, 60f, x + 100f, 160f, null)
                        }
                        painter.setColor(CARD).commit()
                        drawRect(20f, 170f, 220f, 270f)
                        drawScaledBitmap(bmpB, 0f, 0f, 100f, 100f, 20f, 170f, 120f, 270f, 0, 1f, null)
                        painter.setColor(DIM).setTextSize(18f).commit()
                        drawTextAnchored("a стирается   b копится", 20f, 296f, -1f, 0f, 0)
                        drawTextAnchored("снизу: b через scaled", 20f, 320f, -1f, 0f, 0)

                        // ---- 2: impulse + particles
                        label("2 ЧАСТИЦЫ", 250f, 40f)
                        painter.setColor(CARD).commit()
                        drawRect(250f, 60f, 450f, 260f)
                        val start = floor(animationTime() / 2.5f) * 2.5f
                        val p = FloatArray(4)
                        impulse(1.6f, start.toFloat()) {
                            val sparks = createParticles(
                                p,
                                arrayOf(
                                    rf(350f).toArray(),
                                    rf(160f).toArray(),
                                    (rand() * 360f - 180f).toArray(),
                                    (rand() * 360f - 220f).toArray(),
                                ),
                                40,
                            )
                            impulseProcess {
                                particlesLoop(
                                    sparks, null,
                                    arrayOf(
                                        (rf(p[0]) + rf(p[2]) * 0.016f).toArray(),
                                        (rf(p[1]) + rf(p[3]) * 0.016f).toArray(),
                                        (rf(p[2]) * 0.985f).toArray(),
                                        (rf(p[3]) * 0.985f + 6f).toArray(),
                                    ),
                                ) {
                                    painter.setColor(0xFFFFB13B.toInt()).commit()
                                    drawCircle(
                                        clamp(254f, 446f, rf(p[0])).toFloat(),
                                        clamp(64f, 256f, rf(p[1])).toFloat(),
                                        5f,
                                    )
                                }
                            }
                        }

                        // ---- 3: theme colours
                        label("3 ЦВЕТА ТЕМЫ", 480f, 40f)
                        val sw = listOf(accent to "accent", primary to "primary", sys to "sys500", textCol to "text")
                        sw.forEachIndexed { i, (id, name) ->
                            painter.setColorId(id).commit()
                            drawCircle(500f + i * 56f, 84f, 20f)
                            painter.setColor(DIM).setTextSize(14f).commit()
                            drawTextAnchored(name, 500f + i * 56f, 122f, 0f, 0f, 0)
                        }
                        setTheme(Theme.DARK)
                        painter.setColor(TXT).setTextSize(22f).commit()
                        drawTextAnchored("ТЁМНАЯ", 480f, 160f, -1f, 0f, 0)
                        setTheme(Theme.LIGHT)
                        painter.setColor(TXT).setTextSize(22f).commit()
                        drawTextAnchored("СВЕТЛАЯ", 600f, 160f, -1f, 0f, 0)
                        setTheme(Theme.UNSPECIFIED)

                        // ---- 5: data update
                        label("5 ОБНОВЛЕНИЕ", 480f, 220f)
                        particlesLoop(memory, null, arrayOf((rf(state[0]) + 1f).toArray())) {
                            painter.setColor(TXT).setTextSize(56f).commit()
                            drawTextAnchored(createTextFromFloat(valueId, 3, 0, 0), 480f, 290f, -1f, 0f, 0)
                            painter.setColor(DIM).setTextSize(22f).commit()
                            drawTextAnchored("кадр", 480f, 340f, -1f, 0f, 0)
                            drawTextAnchored(createTextFromFloat(state[0], 7, 0, 0), 540f, 340f, -1f, 0f, 0)
                        }
                    }
                    box(
                        RecordingModifier().fillMaxHeight().horizontalWeight(1f).padding(28f),
                        BoxLayout.CENTER, BoxLayout.CENTER,
                    ) {
                        box(
                            RecordingModifier().size(150).then(layer)
                                .clip(RoundedRectShape(28f, 28f, 28f, 28f)).background(RED),
                            BoxLayout.CENTER, BoxLayout.CENTER,
                        ) {
                            canvas(RecordingModifier().fillMaxSize()) {
                                painter.setColor(0xFFFFFFFF.toInt()).setTextSize(48f).commit()
                                drawTextAnchored("3D", (ComponentWidth() / 2f).toFloat(), (ComponentHeight() / 2f).toFloat(), 0f, 0f, 0)
                            }
                        }
                    }
                }
            }
        }
        if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
        return doc.buffer().copyOf(doc.bufferSize())
    }
}

package n7.fidgetwidgets.probe

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.remote.core.RemoteContext
import androidx.compose.remote.core.operations.Header
import androidx.compose.remote.creation.RFloat
import androidx.compose.remote.creation.RemoteComposeContextAndroid
import androidx.compose.remote.creation.RemoteComposeWriter
import androidx.compose.remote.creation.clamp
import androidx.compose.remote.creation.cos
import androidx.compose.remote.creation.max
import androidx.compose.remote.creation.min
import androidx.compose.remote.creation.modifiers.RecordingModifier
import androidx.compose.remote.creation.modifiers.RoundedRectShape
import androidx.compose.remote.creation.profile.Profile
import androidx.compose.remote.creation.sin

/**
 * TEMPORARY speed probe for the corridor shooter (atlas sheet 07): can the launcher's own player
 * draw a bending corridor and a monster, and how many frames a second? The number at the top is
 * the measured frame rate. Delete the whole `probe` package once the answer is known.
 */
object ProbeScene {
    private const val SIZE = 544f
    private const val CX = 272f
    private const val CY = 250f
    private const val F = 272f
    private const val SEGMENTS = 14
    private const val STEP = 0.5f
    private const val BG = 0xFF100304.toInt()

    private const val CLOCK = 0
    private const val FRAME = 1
    private const val FPS = 2
    private const val DIST = 3
    private const val CAM = 4
    private const val MOB = 5
    private const val STATE = 6

    /** Still picture for the gallery and for phones without the player. */
    fun picture(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(BG)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFE45C.toInt()
            textAlign = Paint.Align.CENTER
            textSize = size * 0.09f
        }
        c.drawText("ПОДВАЛ · ПРОБА", size / 2f, size / 2f, paint)
        return bmp
    }

    fun document(profile: Profile): ByteArray {
        // Built twice, as in SpinnerScene: the first pass finds out the ids of the memory.
        val ids = FloatArray(STATE)
        build(profile, null, ids)
        return build(profile, ids.copyOf(), ids)
    }

    private fun build(profile: Profile, known: FloatArray?, state: FloatArray): ByteArray {
        val header = arrayOf(
            RemoteComposeWriter.hTag(Header.DOC_WIDTH, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_HEIGHT, SIZE.toInt()),
            RemoteComposeWriter.hTag(Header.DOC_CONTENT_DESCRIPTION, "Corridor probe"),
            RemoteComposeWriter.hTag(Header.DOC_DESIRED_FPS, 60),
        )
        val doc = RemoteComposeContextAndroid(profile, *header) {
            val zero = floatArrayOf(0f)
            val memory = createParticles(state, Array(STATE) { if (known == null) zero else floatArrayOf(known[it]) }, 1)
            if (known != null) check(known.contentEquals(state)) { "memory ids moved between passes" }
            root {
                box(
                    RecordingModifier().fillMaxSize().clip(RoundedRectShape(44f, 44f, 44f, 44f)).background(BG)
                ) {
                    canvas(RecordingModifier().fillMaxSize()) {
                        val w = ComponentWidth()
                        val h = ComponentHeight()
                        val clock = ContinuousSec()
                        val lastClock = rf(state[CLOCK])
                        val frame = rf(state[FRAME])
                        val fps = rf(state[FPS])
                        val dist = rf(state[DIST])
                        val cam = rf(state[CAM])
                        val mob = rf(state[MOB])
                        val dt = clamp(0.001f, 0.1f, clock - lastClock)
                        // The player switches the accelerometer on only for a document that subscribes to
                        // it, and a mention inside the memory's formulas is not enough: this stored
                        // expression, outside the loop, is the subscription.
                        rf((rf(RemoteContext.FLOAT_ACCELERATION_X) * 1f).toFloat())
                        // Leaning the phone moves the player sideways.
                        val tilt = clamp(-0.7f, 0.7f, rf(RemoteContext.FLOAT_ACCELERATION_X) * -0.2f)

                        particlesLoop(
                            memory, null,
                            arrayOf(
                                clock.toArray(),
                                dt.toArray(),
                                (fps * 0.95f + rf(0.05f) / max(frame, 0.001f)).toArray(),
                                (dist + dt).toArray(),
                                (cam + (tilt - cam) * clamp(0f, 1f, frame * 7f)).toArray(),
                                // The monster walks closer and starts again from the far end.
                                (mob - frame * 1.2f + clamp(0f, 1f, (mob * -1f + 0.9f) * 1000f) * 5.9f).toArray(),
                            ),
                        ) {
                            fun keep(e: RFloat): RFloat = rf(e.toFloat())
                            val s = min(w / SIZE, h / SIZE)
                            translate(((w - s * SIZE) / 2f).toFloat(), ((h - s * SIZE) / 2f).toFloat())
                            scale(s.toFloat(), s.toFloat())

                            // ---- the corridor: curve(s) = 1.5 sin 0.42s + 0.8 sin(0.19s + 1)
                            val here = keep(sin(dist * 0.42f) * 1.5f + sin(dist * 0.19f + 1f) * 0.8f)
                            val slope = keep(cos(dist * 0.42f) * 0.63f + cos(dist * 0.19f + 1f) * 0.152f)
                            val off = keep(dist % STEP)
                            fun bend(z: RFloat): RFloat =
                                keep(sin((dist + z) * 0.42f) * 1.5f + sin((dist + z) * 0.19f + 1f) * 0.8f - here - slope * z)

                            // Screen numbers of one cross-section: left and right edge, ceiling and floor.
                            class Ring(val l: Float, val r: Float, val t: Float, val b: Float, val seam: Ring?)
                            fun ring(z: RFloat, seam: Ring?): Ring {
                                val k = keep(rf(F) / z)
                                val mid = keep((bend(z) - cam) * k + CX)
                                return Ring(
                                    (mid - k).toFloat(), (mid + k).toFloat(),
                                    (k * -0.8f + CY).toFloat(), (k * 0.8f + CY).toFloat(), seam,
                                )
                            }
                            fun depth(i: Int): RFloat = keep(max(off * -1f + (i * STEP + 0.2f), 0.4f))
                            val rings = (0..SEGMENTS).map { i ->
                                val z = depth(i)
                                ring(z, if (i < SEGMENTS) ring(keep(z + 0.09f), null) else null)
                            }

                            fun quad(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
                                val path = pathCreate(x0, y0)
                                pathAppendLineTo(path, x1, y1)
                                pathAppendLineTo(path, x2, y2)
                                pathAppendLineTo(path, x3, y3)
                                pathAppendClose(path)
                                drawPath(path)
                            }
                            fun colour(argb: Int, i: Int) {
                                // Further segments sink into the dark.
                                val k = (i / (SEGMENTS - 1f)).coerceIn(0f, 1f)
                                fun mix(shift: Int): Int {
                                    val a = (argb shr shift) and 0xFF
                                    val b = (BG shr shift) and 0xFF
                                    return (a + (b - a) * k).toInt() shl shift
                                }
                                painter.setColor(0xFF000000.toInt() or mix(16) or mix(8) or mix(0)).commit()
                            }
                            for (i in SEGMENTS - 1 downTo 0) {
                                val a = rings[i]
                                val z = rings[i + 1]
                                colour(0xFF4A2A22.toInt(), i)
                                quad(a.l, a.b, z.l, z.b, z.r, z.b, a.r, a.b)
                                colour(0xFF2A0F0D.toInt(), i)
                                quad(a.l, a.t, z.l, z.t, z.r, z.t, a.r, a.t)
                                colour(0xFFA8301E.toInt(), i)
                                quad(a.l, a.t, z.l, z.t, z.l, z.b, a.l, a.b)
                                quad(a.r, a.t, z.r, z.t, z.r, z.b, a.r, a.b)
                                val m = a.seam!!
                                colour(0xFF240806.toInt(), i)
                                quad(a.l, a.t, m.l, m.t, m.l, m.b, a.l, a.b)
                                quad(a.r, a.t, m.r, m.t, m.r, m.b, a.r, a.b)
                            }

                            // ---- one imp, drawn once in its own units and scaled by distance
                            fun shape(argb: Int, vararg p: Float) {
                                painter.setColor(argb).commit()
                                val path = pathCreate(p[0], p[1])
                                for (n in 2 until p.size step 2) pathAppendLineTo(path, p[n], p[n + 1])
                                pathAppendClose(path)
                                drawPath(path)
                            }
                            val z = keep(max(mob, 0.9f))
                            val size = keep(rf(F * 1.2f / 100f) / z)
                            save()
                            translate(
                                ((bend(z) - cam) * (rf(F) / z) + CX).toFloat(),
                                (rf(F * 0.08f) / z + CY).toFloat(),
                            )
                            scale(size.toFloat(), size.toFloat())
                            val skin = 0xFFE0662B.toInt()
                            val dark = 0xFF9C3A17.toInt()
                            val horn = 0xFFF3D9A4.toInt()
                            shape(dark, -18f, 20f, -34f, 42f, -24f, 60f, -12f, 60f, -18f, 44f, -4f, 26f)
                            shape(dark, 18f, 20f, 34f, 42f, 24f, 60f, 12f, 60f, 18f, 44f, 4f, 26f)
                            shape(skin, -26f, -14f, 26f, -14f, 14f, 30f, -14f, 30f)
                            shape(skin, -24f, -12f, -50f, 6f, -46f, 36f, -38f, 10f, -20f, 2f)
                            shape(skin, 24f, -12f, 50f, 6f, 46f, 36f, 38f, 10f, 20f, 2f)
                            shape(horn, -18f, -40f, -46f, -66f, -28f, -30f)
                            shape(horn, 18f, -40f, 46f, -66f, 28f, -30f)
                            shape(skin, -20f, -46f, 20f, -46f, 28f, -26f, 12f, -6f, -12f, -6f, -28f, -26f)
                            shape(0xFFFFE45C.toInt(), -19f, -34f, -5f, -28f, -16f, -24f)
                            shape(0xFFFFE45C.toInt(), 19f, -34f, 5f, -28f, 16f, -24f)
                            shape(0xFF1A0403.toInt(), -13f, -19f, 13f, -19f, 7f, -10f, -7f, -10f)
                            restore()

                            // ---- frames a second, as measured by the document itself
                            painter.setColor(0xFFFFE45C.toInt()).setTextSize(56f).commit()
                            drawTextAnchored(createTextFromFloat(state[FPS], 3, 0, 0), CX, 70f, 0f, 0f, 0)
                            // The accelerometer as the player sees it: stays 0.0 if the sensor is off.
                            painter.setColor(0xFF7FE7FF.toInt()).setTextSize(44f).commit()
                            drawTextAnchored(createTextFromFloat(RemoteContext.FLOAT_ACCELERATION_X, 3, 1, 0), CX, 130f, 0f, 0f, 0)
                        }
                    }
                }
            }
        }
        return doc.buffer().copyOf(doc.bufferSize())
    }
}

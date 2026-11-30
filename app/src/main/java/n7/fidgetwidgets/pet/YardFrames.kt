package n7.fidgetwidgets.pet

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import n7.fidgetwidgets.engine.EncodedImage

/**
 * The 4×2 yard's pictures (docs/mockups/voxel/yard.py, `widget`): two whole backgrounds, by day
 * and by night, and the reactions as small cut-outs laid over them at their place. Cutting out
 * only what changes keeps some sixty frames inside what a widget update can carry.
 */
object YardFrames {
    const val W = 640
    const val H = 320

    /**
     * One rectangle of a frame: a frame that changes in several places (hearts above, a paw below)
     * comes in several pieces sharing its [frame] number. [base]: the background it lies on:
     * day, night, day_clock or night_clock.
     */
    class Piece(val index: Int, val frame: Int, val name: String, val base: String, val x: Int, val y: Int, val w: Int, val h: Int, val image: EncodedImage)

    class Set(val bases: Map<String, EncodedImage>, val pieces: List<Piece>) {
        /**
         * The frames of a clip, in order, each as its pieces, cut out on the background in use
         * (every frame is cut twice: with the alarm clock in the yard and without it).
         */
        fun frames(name: String, night: Boolean, clock: Boolean): List<List<Piece>> {
            val base = baseName(night, clock)
            return pieces.filter { it.name == name && it.base == base }.groupBy { it.frame }.toSortedMap().values.toList()
        }
        fun base(night: Boolean, clock: Boolean) = bases.getValue(baseName(night, clock))
    }

    /** How the alarm clock jumps in the frames of "startle" (voxels sideways; docs/mockups/voxel/yard.py). */
    val SHAKE = intArrayOf(1, -1, 1, 0)

    /** Where the clock's face moves, in picture pixels, for a jump of [s] voxels (the renderer's projection). */
    fun shift(s: Int): Pair<Float, Float> = when {
        s > 0 -> 8.15f to -6.35f
        s < 0 -> -8.15f to -8.08f
        else -> 0f to 0f
    }

    fun baseName(night: Boolean, clock: Boolean) = (if (night) "night" else "day") + (if (clock) "_clock" else "")

    @Volatile private var cache: Set? = null

    private fun encoded(context: Context, path: String): EncodedImage {
        val bytes = context.assets.open(path).use { it.readBytes() }
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        return EncodedImage(bytes, o.outWidth, o.outHeight)
    }

    fun load(context: Context): Set = cache ?: synchronized(this) {
        cache ?: run {
            val lines = context.assets.open("yard/index.txt").bufferedReader().readLines().filter { it.isNotBlank() }
            val pieces = lines.map { line ->
                val p = line.trim().split(' ')
                val i = p[0].toInt()
                Piece(i, p[1].toInt(), p[2], p[3], p[4].toInt(), p[5].toInt(), p[6].toInt(), p[7].toInt(), encoded(context, "yard/%03d.webp".format(i)))
            }
            val bases = listOf("day", "night", "day_clock", "night_clock").associateWith { encoded(context, "yard/$it.webp") }
            Set(bases, pieces)
        }.also { cache = it }
    }

    private fun decode(e: EncodedImage): Bitmap = BitmapFactory.decodeByteArray(e.bytes, 0, e.bytes.size)

    /**
     * How many bytes of pictures a widget may hold on this phone. Android caps a widget's bitmaps
     * at about one and a half screens of pixels (1260 x 2800: the "Bitmap memory 20MB" the Nothing
     * launcher shows past it), so a smaller screen allows less. Three quarters of that, to be safe.
     */
    fun budget(context: Context): Long {
        val dm = context.resources.displayMetrics
        return (6L * dm.widthPixels * dm.heightPixels * 3 / 4)
    }

    /** The same picture made smaller by [scale] (pictures that do not fit the budget). */
    fun shrink(e: EncodedImage, scale: Float): EncodedImage {
        if (scale >= 0.999f) return e
        val w = (e.width * scale).toInt().coerceAtLeast(1)
        val h = (e.height * scale).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(decode(e), w, h, true)
        val out = java.io.ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.WEBP_LOSSY, 80, out)
        return EncodedImage(out.toByteArray(), w, h)
    }

    /** A whole picture: the background with one cut-out laid on it (null: the background alone). */
    fun picture(context: Context, night: Boolean, clock: Boolean, vararg pieces: Piece?): Bitmap {
        val set = load(context)
        val base = decode(set.base(night, clock)).copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(base)
        for (piece in pieces) if (piece != null) canvas.drawBitmap(decode(piece.image), piece.x.toFloat(), piece.y.toFloat(), null)
        return base
    }

    /** The clock's four digits for a time, on the background of this mood. */
    fun digits(context: Context, night: Boolean, hour: Int, minute: Int): Array<Piece?> {
        val set = load(context)
        val base = baseName(night, true)
        val values = intArrayOf(hour / 10, hour % 10, minute / 10, minute % 10)
        return (0 until 4).flatMap { slot -> set.pieces.filter { it.base == base && it.name == "d$slot${values[slot]}" } }.toTypedArray()
    }

    /** A whole picture of the yard: the mood's background, a reaction (or the mood's own look), the clock. */
    fun scene(context: Context, mood: PetLife.Mood, clock: Boolean, reaction: List<Piece>? = null, shake: Int = 0): Bitmap {
        val set = load(context)
        val night = mood == PetLife.Mood.SLEEP
        val look = reaction ?: when (mood) {
            PetLife.Mood.NORMAL -> emptyList()
            PetLife.Mood.HUNGRY -> set.frames("hungry", false, clock).first()
            PetLife.Mood.SAD -> set.frames("sad", false, clock).first()
            PetLife.Mood.SLEEP -> set.frames("sleep", true, clock).first()
        }
        val digits = if (clock) {
            val now = java.util.Calendar.getInstance()
            val (sx, sy) = shift(shake)
            digits(context, night, now.get(java.util.Calendar.HOUR_OF_DAY), now.get(java.util.Calendar.MINUTE))
                .map { p -> p?.let { Piece(it.index, it.frame, it.name, it.base, it.x + Math.round(sx), it.y + Math.round(sy), it.w, it.h, it.image) } }
                .toTypedArray()
        } else emptyArray()
        return picture(context, night, clock, *look.toTypedArray(), *digits)
    }
}

package n7.fidgetwidgets.toys

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import n7.fidgetwidgets.engine.EncodedImage
import n7.fidgetwidgets.ink.Ink
import n7.fidgetwidgets.ink.X

/** A ray-traced piece of a toy (assets/<toy>/<name>.webp, made by docs/mockups/new5/sprites.py). */
class Shiny(val bmp: Bitmap, val enc: EncodedImage) {
    companion object {
        private val made = java.util.concurrent.ConcurrentHashMap<String, Shiny>()
        fun of(context: Context, path: String): Shiny = made.getOrPut(path) {
            val bytes = context.assets.open("$path.webp").use { it.readBytes() }
            val b = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            Shiny(b, EncodedImage(bytes, b.width, b.height))
        }
    }
}

/** [p] centred on (x, y). */
fun Ink.shiny(p: Shiny, x: Float, y: Float, w: Float, h: Float = w, alpha: X? = null) = image(p.bmp, p.enc, x - w / 2f, y - h / 2f, w, h, alpha)

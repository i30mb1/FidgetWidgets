package n7.fidgetwidgets.ink

/**
 * A place on an older phone's picture (Android 12-15) that takes taps: the rectangle ([x], [y], [w],
 * [h]) in the drawing's units, and what a tap on it means: a tap at ([tx], [ty]) (the middle of the
 * rectangle unless said otherwise), or, with an [id] of 0 and up, whatever [InkDef.zoneTapped] makes
 * of it. Where zones overlap, the later one in the list takes the tap.
 */
class TapZone(val x: Float, val y: Float, val w: Float, val h: Float, val tx: Float = x + w / 2f, val ty: Float = y + h / 2f, val id: Int = -1) {
    companion object {
        /** A hit box given as the games keep them: centre and half sizes. A tap on it is a tap at the centre. */
        fun box(cx: Float, cy: Float, hw: Float, hh: Float, id: Int = -1) = TapZone(cx - hw, cy - hh, hw * 2f, hh * 2f, cx, cy, id)
        fun box(z: FloatArray, id: Int = -1) = box(z[0], z[1], z[2], z[3], id)

        /** The whole widget, as a tap on nothing (a point outside the drawing): goes first, under everything else. */
        fun whole(w: Float, h: Float, id: Int = -1) = TapZone(0f, 0f, w, h, -1f, -1f, id)
    }
}

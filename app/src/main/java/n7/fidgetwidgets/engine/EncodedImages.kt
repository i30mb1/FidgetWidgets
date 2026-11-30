package n7.fidgetwidgets.engine

import androidx.compose.remote.core.RcPlatformServices
import androidx.compose.remote.creation.profile.Profile

/**
 * An image that is already compressed (WebP, JPEG), to be put into a widget document as it is.
 * The player decodes it with the platform decoder, which reads any of these formats.
 */
class EncodedImage(val bytes: ByteArray, val width: Int, val height: Int)

/**
 * The same profile, but images of type [EncodedImage] go into the document as their own bytes.
 * Without this the library re-encodes every image as PNG, which for rendered frames is several
 * times bigger, and a widget document has to stay well under the ~1 MB a launcher update can carry.
 */
fun Profile.withEncodedImages(): Profile {
    val base = platform
    val services = object : RcPlatformServices {
        override fun imageToByteArray(image: Any): ByteArray? = if (image is EncodedImage) image.bytes else base.imageToByteArray(image)
        override fun getImageWidth(image: Any): Int = if (image is EncodedImage) image.width else base.getImageWidth(image)
        override fun getImageHeight(image: Any): Int = if (image is EncodedImage) image.height else base.getImageHeight(image)
        override fun isAlpha8Image(image: Any): Boolean = if (image is EncodedImage) false else base.isAlpha8Image(image)
        override fun pathToFloatArray(path: Any): FloatArray? = base.pathToFloatArray(path)
        override fun parsePath(pathData: String): Any = base.parsePath(pathData)
        override fun log(category: RcPlatformServices.LogCategory, message: String) = base.log(category, message)
    }
    return Profile(apiLevel, operationsProfiles, services, profileFactory)
}

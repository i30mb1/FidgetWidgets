package n7.fidgetwidgets

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add
import n7.fidgetwidgets.ui.Ds.dp

/**
 * "Supporter", the one purchase, as in every n7 app: a Google Play in-app product [PRODUCT_ID] (one-time, not consumed),
 * a cup of coffee for the developer (the owner, 01.12.2026). It never locks what is free: whoever buys it gets more for
 * Glitch (his themes, clocks behind him and scenes, `Ghosts.PAID_*`). Remembered in preferences, so widgets read it
 * cheaply, and checked against Play on every [Billing.connect]: a refund takes the extras back.
 */
object Supporter {
    const val PRODUCT_ID = "supporter"
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("n7_supporter", Context.MODE_PRIVATE)

    /** Bought (as Play last said), or pretended in a debug build to check the extras. */
    fun has(context: Context): Boolean = prefs(context).getBoolean("owned", false) ||
        (WidgetEngine.debug(context) && prefs(context).getBoolean("debug_owned", false))

    fun debugOwned(context: Context) = prefs(context).getBoolean("debug_owned", false)
    fun setDebugOwned(context: Context, value: Boolean) { prefs(context).edit().putBoolean("debug_owned", value).apply(); changed(context) }

    internal fun setOwned(context: Context, value: Boolean) {
        val was = has(context)
        prefs(context).edit().putBoolean("owned", value).apply()
        if (was != has(context)) changed(context)
    }

    /** The extras appeared or went: Glitch's widgets are sent again with them, or without. */
    private fun changed(context: Context) = n7.fidgetwidgets.ghost.Ghosts.resend(context)

    /** True once, the first time the extras are there: then Glitch flies by with the cup ([showSheet]). */
    private fun takeThanks(context: Context): Boolean {
        if (!has(context) || prefs(context).getBoolean("thanked", false)) return false
        prefs(context).edit().putBoolean("thanked", true).apply()
        return true
    }

    /** One connection to Play for a screen: the price for the button, the purchase, and the check of what was bought. */
    class Billing(context: Context, private val onChange: () -> Unit) {
        private val app = context.applicationContext
        private val main = android.os.Handler(android.os.Looper.getMainLooper())
        private var details: ProductDetails? = null

        /** Localised price from Play, or null while unknown (the product is not set up yet, offline). */
        var price: String? = null
            private set

        private val client: BillingClient = BillingClient.newBuilder(app)
            .setListener { result, purchases -> if (result.responseCode == BillingClient.BillingResponseCode.OK) purchases?.forEach(::handle) }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()

        fun connect() {
            if (client.isReady) return refresh()
            try {
                client.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
                        else android.util.Log.w("Supporter", "billing setup: ${result.debugMessage}")
                    }
                    override fun onBillingServiceDisconnected() = Unit
                })
            } catch (t: Throwable) { android.util.Log.w("Supporter", "no billing", t) }
        }

        fun end() = try { client.endConnection() } catch (_: Throwable) {}

        /** Opens Google Play's purchase sheet; false while the product is unknown. */
        fun buy(activity: Activity): Boolean {
            val product = details ?: return false
            val params = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product).build()))
                .build()
            client.launchBillingFlow(activity, params)
            return true
        }

        private fun refresh() {
            val query = QueryProductDetailsParams.newBuilder().setProductList(listOf(
                QueryProductDetailsParams.Product.newBuilder().setProductId(PRODUCT_ID).setProductType(BillingClient.ProductType.INAPP).build(),
            )).build()
            client.queryProductDetailsAsync(query) { _, result ->
                details = result.productDetailsList.firstOrNull()
                price = details?.oneTimePurchaseOfferDetails?.formattedPrice
                main.post(onChange)
            }
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()) { result, purchases ->
                if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryPurchasesAsync
                val owned = purchases.any { PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED }
                main.post { setOwned(app, owned); onChange() }
                purchases.forEach(::handle)
            }
        }

        private fun handle(purchase: Purchase) {
            if (PRODUCT_ID !in purchase.products || purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
            main.post { setOwned(app, true); onChange() }
            if (!purchase.isAcknowledged) client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()) { r ->
                android.util.Log.d("Supporter", "acknowledge: ${r.responseCode}")
            }
        }
    }

    /** The coffee sheet: what the purchase gives and the button, or the thanks once it is bought. */
    fun showSheet(activity: Activity, onClosed: () -> Unit = {}) {
        val dialog = Dialog(activity)
        lateinit var billing: Billing
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        fun fill() {
            box.removeAllViews()
            val owned = has(activity)
            box.add(Ds.panel(activity) {
                add(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    addView(CupIcon(context), LinearLayout.LayoutParams(context.dp(30), context.dp(30)).apply { marginEnd = context.dp(12) })
                    addView(Ds.title(context, if (owned) "Спасибо за кофе!" else "Угостить кофе", sizeSp = 24f))
                })
                add(Ds.text(context, if (owned) "Глитчу открыто всё, что ниже. Включай в его настройках."
                    else "Приложение остаётся бесплатным. Если оно тебе нравится, можно угостить разработчика кофе, и Глитч скажет спасибо.", 14f, Ds.MUTED), top = 12)
                for (perk in PERKS) add(Ds.text(context, "•  $perk", 14f), top = 8)
                add(Ds.text(context, "Разовая покупка, без подписки. Всё остальное в приложении бесплатно.", 12f, Ds.MUTED), top = 14)
                if (!owned) {
                    val price = billing.price
                    val button = Ds.pill(context, if (price != null) "Угостить кофе · $price" else "Скоро в Google Play", filled = price != null) {
                        if (billing.price != null) billing.buy(activity)
                    }
                    add(Ds.atEnd(context, button), top = 18)
                }
                // debug builds: pretend it is bought, to see every extra without paying
                if (WidgetEngine.debug(context)) add(Ds.switchRow(context, "Для проверки: как будто купил", "Только в отладочной сборке", debugOwned(context)) {
                    setDebugOwned(context, it); fill()
                    if (it && takeThanks(context)) n7.fidgetwidgets.ghost.CoffeeThanks.play(activity)
                    if (!it) prefs(context).edit().putBoolean("thanked", false).apply()
                }, top = 14)
                add(Ds.atEnd(context, Ds.link(context, "Закрыть") { dialog.dismiss() }), top = 10)
            })
        }
        billing = Billing(activity) {
            if (dialog.isShowing) fill()
            if (takeThanks(activity)) n7.fidgetwidgets.ghost.CoffeeThanks.play(activity)
        }
        fill()
        dialog.setContentView(ScrollView(activity).apply { addView(box) })
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(0))
            setLayout(minOf(activity.dp(420), activity.resources.displayMetrics.widthPixels - activity.dp(32)), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dialog.setOnDismissListener { billing.end(); onClosed() }
        dialog.show()
        billing.connect()
    }

    val PERKS = listOf(
        "4 новые темы Глитча: Золото, Голограмма, Неон, Негатив",
        "4 новых вида часов за его спиной: Сегменты, Табло, Стрелки, Сбой",
        "6 сценок: ловит минуту, ку-ку, жонглёр, прятки, сон на часах, пузырь",
    )

    /** The steaming cup, in gold: the button in the gallery's header and the sheet's mark. */
    class CupIcon(context: Context) : View(context) {
        private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = 0xFFFFD25A.toInt() }
        override fun onDraw(canvas: Canvas) {
            val s = (minOf(width, height) - paddingLeft - paddingRight) / 24f
            canvas.save(); canvas.translate((width - 24 * s) / 2f, (height - 24 * s) / 2f); canvas.scale(s, s)
            pen.strokeWidth = 1.8f
            canvas.drawPath(Path().apply { moveTo(4f, 9f); lineTo(16f, 9f); lineTo(16f, 14f); cubicTo(16f, 17f, 13.8f, 19f, 11f, 19f); lineTo(9f, 19f); cubicTo(6.2f, 19f, 4f, 17f, 4f, 14f); close() }, pen)
            canvas.drawPath(Path().apply { moveTo(16f, 11f); lineTo(17.5f, 11f); cubicTo(19f, 11f, 20f, 12.1f, 20f, 13.5f); cubicTo(20f, 14.9f, 19f, 16f, 17.5f, 16f); lineTo(16f, 16f) }, pen)
            for (x in listOf(8f, 12f)) canvas.drawPath(Path().apply { moveTo(x, 3.5f); cubicTo(x, 4.5f, x + 1f, 4.8f, x + 1f, 5.8f) }, pen)
            canvas.restore()
        }
    }
}

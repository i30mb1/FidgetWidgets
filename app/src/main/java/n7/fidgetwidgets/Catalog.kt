package n7.fidgetwidgets

import android.content.Context
import android.graphics.Bitmap
import android.view.View
import android.widget.LinearLayout
import n7.fidgetwidgets.engine.WidgetEngine
import n7.fidgetwidgets.excuse.ExcuseScene
import n7.fidgetwidgets.excuse.ExcuseSettings
import n7.fidgetwidgets.excuse.ExcuseState
import n7.fidgetwidgets.excuse.ExcuseWidget
import n7.fidgetwidgets.liquid.LiquidScene
import n7.fidgetwidgets.liquid.LiquidWideWidget
import n7.fidgetwidgets.liquid.LiquidWidget
import n7.fidgetwidgets.liquid.MatterSettings
import n7.fidgetwidgets.liquid.MatterStyle
import n7.fidgetwidgets.sand.SandScene
import n7.fidgetwidgets.sand.SandView
import n7.fidgetwidgets.bottle.Bottle
import n7.fidgetwidgets.bottle.BottlePhysics
import n7.fidgetwidgets.crack.Crack
import n7.fidgetwidgets.crack.CrackScene
import n7.fidgetwidgets.crack.CrackWidget
import n7.fidgetwidgets.advent.Advent
import n7.fidgetwidgets.advent.AdventScene
import n7.fidgetwidgets.advent.AdventWidget
import n7.fidgetwidgets.advent.Gifts
import n7.fidgetwidgets.toys.CoinWidget
import n7.fidgetwidgets.toys.DominoDef
import n7.fidgetwidgets.toys.DominoWidget
import n7.fidgetwidgets.toys.FerroDef
import n7.fidgetwidgets.toys.FerroWidget
import n7.fidgetwidgets.toys.JellyDef
import n7.fidgetwidgets.toys.JellyWidget
import n7.fidgetwidgets.toys.NewtonDef
import n7.fidgetwidgets.toys.NewtonWidget
import n7.fidgetwidgets.toys.PlasmaDef
import n7.fidgetwidgets.toys.PlasmaWidget
import n7.fidgetwidgets.toys.CoinDef
import n7.fidgetwidgets.toys.Toys
import n7.fidgetwidgets.toys.Coins
import n7.fidgetwidgets.real.IslandWidget
import n7.fidgetwidgets.real.IslandDef
import n7.fidgetwidgets.real.Farm
import n7.fidgetwidgets.real.FarmDef
import n7.fidgetwidgets.real.FarmWidget
import n7.fidgetwidgets.real.FarmWideDef
import n7.fidgetwidgets.real.FarmWideWidget
import n7.fidgetwidgets.real.Real
import n7.fidgetwidgets.pet.PetLife
import n7.fidgetwidgets.pet.Yard
import n7.fidgetwidgets.pet.YardFrames
import n7.fidgetwidgets.pet.YardScene
import n7.fidgetwidgets.pet.YardWidget
import n7.fidgetwidgets.useless.Useless
import n7.fidgetwidgets.useless.UselessScene
import n7.fidgetwidgets.useless.UselessWidget
import n7.fidgetwidgets.bottle.BottleScene
import n7.fidgetwidgets.bottle.BottleWidget
import n7.fidgetwidgets.bubbles.BubbleScene
import n7.fidgetwidgets.bubbles.BubbleWidget
import n7.fidgetwidgets.bubbles.Bubbles
import n7.fidgetwidgets.sick.Seasick
import n7.fidgetwidgets.sick.SickScene
import n7.fidgetwidgets.sick.SickView
import n7.fidgetwidgets.sick.SickWidget
import n7.fidgetwidgets.spinner.Spinner
import n7.fidgetwidgets.spinner.SpinnerScene
import n7.fidgetwidgets.spinner.SpinnerWidget
import n7.fidgetwidgets.ui.Ds
import n7.fidgetwidgets.ui.Ds.add
import n7.fidgetwidgets.ui.Ds.dp
import kotlin.math.roundToInt

/** One home-screen size a widget is offered in. [aspect] = width / height. */
class WidgetSize(val label: String, val provider: Class<*>, val aspect: Float)

/** Everything the app's screens need to know about one widget. */
class CatalogEntry(
    val id: String,
    val name: String,
    val group: String,
    val hint: String,
    val sizes: List<WidgetSize>,
    /** Still picture: the gallery tile, the launcher's "add" sheet, the preview on older phones. */
    val picture: (Context, WidgetSize) -> Bitmap,
    /** Live document for phones that can play it; `animate` = play the change that just happened. */
    val document: ((Context, WidgetSize, animate: Boolean) -> ByteArray)? = null,
    /** For widgets the app draws itself: a view that runs the widget live on its page (null = use the document). */
    val liveView: ((Context, WidgetSize) -> View?)? = null,
    /** When this value changes after a setting is touched, the whole page is laid out again. */
    val layoutKey: ((Context) -> Any)? = null,
    /** What a tap on the widget does, if anything. */
    val tap: ((Context) -> Unit)? = null,
    /** False for documents that handle the finger themselves. */
    val catchTap: Boolean = true,
    /** Adds the widget's settings to a column; calls `changed` after every change. */
    val settings: (LinearLayout.(changed: () -> Unit) -> Unit)? = null,
    /** Glitch comes to visit this widget: a ghost badge on its tile and a line on its page. */
    val visited: Boolean = false,
    /** Sizes no longer offered (not in the app, hidden from the launcher's list): copies already on a home screen keep their page. */
    val retired: List<WidgetSize> = emptyList(),
) {
    val sizeLabel: String get() = sizes.joinToString(" / ") { it.label }
}

object Catalog {
    /** Bumped when a paid choice for Glitch was tapped without the coffee: his page is laid out again, the choice goes back. */
    var ghostLocked = 0

    /**
     * Built but not shown: the quick batch of 26.11 looked cheap next to the rest; each comes back
     * after its own redo (paper, fire, voxels…). Their receivers are switched off in the manifest too.
     */

    /** Glitch, the mascot, always first (the owner, 30.11.2026); then the newest. */
    private val FRESH = listOf("ghost", "brulee", "trap", "domino", "plasma", "ferro", "newton", "jelly", "water", "tower", "mines", "route", "tictac", "catch67", "shift", "fluff", "runner", "coin")
    /** Not offered any more, but a placed copy still finds its page: the aquarium, replaced by Water (the owner, 30.11.2026). */
    private val RETIRED = setOf("aquarium")
    val entries: List<CatalogEntry> get() = LabHook.entries + all.filter { (it.id != "advent" || adventSeason()) && it.id !in RETIRED }.sortedBy { e -> FRESH.indexOf(e.id).let { if (it < 0) FRESH.size else it } }

    /** The advent calendar is offered from November 1st to January 1st; the rest of the year it is not in the list (the owner, 29.11.2026). */
    private fun adventSeason(): Boolean {
        val now = java.util.Calendar.getInstance()
        val month = now.get(java.util.Calendar.MONTH)
        return month >= java.util.Calendar.NOVEMBER || (month == java.util.Calendar.JANUARY && now.get(java.util.Calendar.DAY_OF_MONTH) <= 1)
    }

    private val all: List<CatalogEntry> = listOf(
        CatalogEntry(
            id = "route", name = "Маршрут", group = "Игры",
            visited = true,
            hint = "Огонёк бежит по сетке — повтори его путь. Каждый раунд путь длиннее. Дойди до 12 — увидишь, что будет.",
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.route.RouteWidget::class.java, 2f), WidgetSize("2×2", n7.fidgetwidgets.route.RouteSqWidget::class.java, 1f)),
            picture = { context, size -> (if (size.aspect < 1.5f) n7.fidgetwidgets.route.RouteSqDef else n7.fidgetwidgets.route.RouteDef).preview(context) },
            document = { context, size, _ -> (if (size.aspect < 1.5f) n7.fidgetwidgets.route.RouteSqDef else n7.fidgetwidgets.route.RouteDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", n7.fidgetwidgets.route.Routes.haptics(context)) {
                    n7.fidgetwidgets.route.Routes.setHaptics(context, it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "mines", name = "Сапёр", group = "Игры",
            hint = "Сапёр без флажков: открой все клетки без мин. Первая клетка всегда безопасная. Три победы подряд — и мины обезвредят.",
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.mines.MinesWidget::class.java, 2f), WidgetSize("2×2", n7.fidgetwidgets.mines.MinesSqWidget::class.java, 1f)),
            picture = { context, size -> (if (size.aspect < 1.5f) n7.fidgetwidgets.mines.MinesSqDef else n7.fidgetwidgets.mines.MinesDef).preview(context) },
            document = { context, size, _ -> (if (size.aspect < 1.5f) n7.fidgetwidgets.mines.MinesSqDef else n7.fidgetwidgets.mines.MinesDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            visited = true,
            catchTap = false,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", n7.fidgetwidgets.mines.Mines.haptics(context)) {
                    n7.fidgetwidgets.mines.Mines.setHaptics(context, it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "tower", name = "Башня", group = "Игры",
            hint = "Тап — плита падает на башню, лишнее отрезается. Промахнулся — конец. Построй 20 этажей — увидишь, что будет.",
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.tower.TowerWidget::class.java, 2f), WidgetSize("2×2", n7.fidgetwidgets.tower.TowerSqWidget::class.java, 1f)),
            picture = { context, size -> (if (size.aspect < 1.5f) n7.fidgetwidgets.tower.TowerSqDef else n7.fidgetwidgets.tower.TowerDef).preview(context) },
            document = { context, size, _ -> (if (size.aspect < 1.5f) n7.fidgetwidgets.tower.TowerSqDef else n7.fidgetwidgets.tower.TowerDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            visited = true,
            catchTap = false,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", n7.fidgetwidgets.tower.Towers.haptics(context)) {
                    n7.fidgetwidgets.tower.Towers.setHaptics(context, it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "tictac", name = "Крестики-нолики с хамом", group = "Игры",
            hint = "Крестики-нолики с ботом-хамом: он комментирует каждый ход. Обыграй его дважды подряд — увидишь, что будет. Иногда вместо бота играет Глитч.",
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.tictac.TicTacWidget::class.java, 2f), WidgetSize("2×2", n7.fidgetwidgets.tictac.TicTacSqWidget::class.java, 1f)),
            picture = { context, size -> (if (size.aspect < 1.5f) n7.fidgetwidgets.tictac.TicTacSqDef else n7.fidgetwidgets.tictac.TicTacDef).preview(context) },
            document = { context, size, _ -> (if (size.aspect < 1.5f) n7.fidgetwidgets.tictac.TicTacSqDef else n7.fidgetwidgets.tictac.TicTacDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            visited = true,
            catchTap = false,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", n7.fidgetwidgets.tictac.Tics.haptics(context)) {
                    n7.fidgetwidgets.tictac.Tics.setHaptics(context, it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "catch67", name = "Поймать 6-7", group = "Игры",
            hint = "Табло — два барабана. Первый тап останавливает левый, второй — правый. Собери 6 и 7! С каждым выигрышем подряд барабаны крутятся быстрее. Первые 8 дней каждый день на полке новый приз.",
            visited = true,
            sizes = listOf(WidgetSize("2×2", n7.fidgetwidgets.catch67.Catch67SqWidget::class.java, 1f), WidgetSize("4×2", n7.fidgetwidgets.catch67.Catch67Widget::class.java, 2f)),
            picture = { context, size -> (if (size.aspect < 1.5f) n7.fidgetwidgets.catch67.Catch67SqDef else n7.fidgetwidgets.catch67.Catch67Def).preview(context) },
            document = { context, size, _ -> (if (size.aspect < 1.5f) n7.fidgetwidgets.catch67.Catch67SqDef else n7.fidgetwidgets.catch67.Catch67Def).document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { n7.fidgetwidgets.catch67.Catches.style(it) + n7.fidgetwidgets.catch67.Catches.day(it) * 10 },
            catchTap = false,
            settings = { changed ->
                // the second look is offered once its pictures are in the app
                if (context.assets.list("catch67/nothing")?.isNotEmpty() == true) {
                    add(Ds.label(context, "Стиль"))
                    add(Ds.segmented(context, listOf("Бумага", "Точки"), n7.fidgetwidgets.catch67.Catches.style(context)) {
                        n7.fidgetwidgets.catch67.Catches.setStyle(context, it)
                        n7.fidgetwidgets.catch67.Catch67Def.refresh(context); n7.fidgetwidgets.catch67.Catch67SqDef.refresh(context)
                        changed()
                    }, top = 8)
                    add(Ds.divider(context), top = 14, height = 1)
                }
                if (WidgetEngine.debug(context)) {
                    add(Ds.label(context, "День (для проверки): какие призы уже на полке"))
                    run { val values = listOf(0, 1, 3, 5, 9); add(Ds.segmented(context, listOf("сам", "1", "3", "5", "9"), values.indexOf(n7.fidgetwidgets.catch67.Catches.forcedDay(context)).coerceAtLeast(0)) {
                        n7.fidgetwidgets.catch67.Catches.setDay(context, values[it])
                        n7.fidgetwidgets.catch67.Catch67Def.refresh(context); n7.fidgetwidgets.catch67.Catch67SqDef.refresh(context)
                        changed()
                    }, top = 8) }
                    add(Ds.divider(context), top = 14, height = 1)
                }
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", n7.fidgetwidgets.catch67.Catches.haptics(context)) {
                    n7.fidgetwidgets.catch67.Catches.setHaptics(context, it)
                    changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "shift", name = "Смена", group = "Время",
            hint = "Сколько осталось до конца работы, а после — до следующей. Тапай по вещам в комнате. Первые 8 дней каждый день новая вещица.",
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.shift.ShiftWidget::class.java, 2f)),
            picture = { context, _ -> n7.fidgetwidgets.shift.ShiftDef.preview(context) },
            document = { context, _, _ -> n7.fidgetwidgets.shift.ShiftDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { n7.fidgetwidgets.shift.Shifts.start(it) + n7.fidgetwidgets.shift.Shifts.end(it) * 30 + n7.fidgetwidgets.shift.Shifts.days(it) * 1000 + n7.fidgetwidgets.shift.Shifts.force(it) * 4000 + n7.fidgetwidgets.shift.Shifts.day(it) * 20000 + n7.fidgetwidgets.shift.Shifts.style(it) * 400000 },
            catchTap = false,
            settings = { changed ->
                // the second look is offered once its pictures are in the app
                if (context.assets.list("shift/nothing")?.isNotEmpty() == true) {
                    add(Ds.label(context, "Стиль"))
                    add(Ds.segmented(context, listOf("Бумага", "Точки"), n7.fidgetwidgets.shift.Shifts.style(context)) {
                        n7.fidgetwidgets.shift.Shifts.setStyle(context, it)
                        n7.fidgetwidgets.shift.ShiftDef.refresh(context)
                        changed()
                    }, top = 8)
                    add(Ds.divider(context), top = 14, height = 1)
                }
                add(Ds.label(context, "Начало работы"))
                run { val values = listOf(7, 8, 9, 10, 11); add(Ds.segmented(context, listOf("7", "8", "9", "10", "11"), values.indexOf(n7.fidgetwidgets.shift.Shifts.start(context)).coerceAtLeast(0)) {
                    n7.fidgetwidgets.shift.Shifts.setHours(context, values[it], n7.fidgetwidgets.shift.Shifts.end(context))
                    n7.fidgetwidgets.shift.ShiftDef.refresh(context)
                    changed()
                }, top = 8) }
                add(Ds.label(context, "Конец работы"))
                run { val values = listOf(16, 17, 18, 19, 20); add(Ds.segmented(context, listOf("16", "17", "18", "19", "20"), values.indexOf(n7.fidgetwidgets.shift.Shifts.end(context)).coerceAtLeast(0)) {
                    n7.fidgetwidgets.shift.Shifts.setHours(context, n7.fidgetwidgets.shift.Shifts.start(context), values[it])
                    n7.fidgetwidgets.shift.ShiftDef.refresh(context)
                    changed()
                }, top = 8) }
                add(Ds.label(context, "Рабочие дни"))
                run { val values = listOf(0, 1, 2); add(Ds.segmented(context, listOf("пн–пт", "пн–сб", "все"), values.indexOf(n7.fidgetwidgets.shift.Shifts.days(context)).coerceAtLeast(0)) {
                    n7.fidgetwidgets.shift.Shifts.setDays(context, values[it])
                    n7.fidgetwidgets.shift.ShiftDef.refresh(context)
                    changed()
                }, top = 8) }
                add(Ds.divider(context), top = 14, height = 1)
                if (WidgetEngine.debug(context)) {
                    add(Ds.label(context, "Сцена (для проверки)"))
                    run { val values = listOf(0, 1, 2); add(Ds.segmented(context, listOf("сама", "работа", "отдых"), values.indexOf(n7.fidgetwidgets.shift.Shifts.force(context)).coerceAtLeast(0)) {
                        n7.fidgetwidgets.shift.Shifts.setForce(context, values[it])
                        n7.fidgetwidgets.shift.ShiftDef.refresh(context)
                        changed()
                    }, top = 8) }
                    add(Ds.label(context, "День (для проверки): что уже на полке"))
                    run { val values = listOf(0, 1, 3, 5, 9); add(Ds.segmented(context, listOf("сам", "1", "3", "5", "9"), values.indexOf(n7.fidgetwidgets.shift.Shifts.forcedDay(context)).coerceAtLeast(0)) {
                        n7.fidgetwidgets.shift.Shifts.setDay(context, values[it])
                        n7.fidgetwidgets.shift.ShiftDef.refresh(context)
                        changed()
                    }, top = 8) }
                    add(Ds.divider(context), top = 14, height = 1)
                }
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", n7.fidgetwidgets.shift.Shifts.haptics(context)) {
                    n7.fidgetwidgets.shift.Shifts.setHaptics(context, it)
                    changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "water", name = "Вода", group = "Время",
            hint = "Выпил стакан — тапни, точка нальётся. Ошибся — тапни по последней полной точке. Норма на день — крупно, в полночь всё заново. Глитч заглядывает на каждый стакан, а если долго не пьёшь — приходит сам.",
            // 2×2 first: the gallery tile shows the first size, and the wide card cropped to the tile lost its number
            sizes = listOf(WidgetSize("2×2", n7.fidgetwidgets.water.WaterSqWidget::class.java, 1f), WidgetSize("4×2", n7.fidgetwidgets.water.WaterWidget::class.java, 2f)),
            picture = { context, size -> (if (size.aspect < 1.5f) n7.fidgetwidgets.water.WaterSqDef else n7.fidgetwidgets.water.WaterDef).preview(context) },
            document = { context, size, _ -> (if (size.aspect < 1.5f) n7.fidgetwidgets.water.WaterSqDef else n7.fidgetwidgets.water.WaterDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { n7.fidgetwidgets.water.Water.goal(it) },
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.label(context, "Норма в день"))
                val goals = n7.fidgetwidgets.water.Water.GOALS
                add(Ds.segmented(context, goals.map { "$it стаканов" }, goals.indexOf(n7.fidgetwidgets.water.Water.goal(context)).coerceAtLeast(0)) {
                    n7.fidgetwidgets.water.Water.setGoal(context, goals[it])
                    n7.fidgetwidgets.water.WaterDef.refresh(context); n7.fidgetwidgets.water.WaterSqDef.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Щелчок на стакан", n7.fidgetwidgets.water.Water.haptics(context)) {
                    n7.fidgetwidgets.water.Water.setHaptics(context, it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "aquarium", name = "Аквариум", group = "Живые",
            hint = "Трекер воды: выпил стакан — тапни, вода поднимется и приплывёт рыбка. В полночь всё заново.",
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.aquarium.AquariumWidget::class.java, 2f), WidgetSize("2×2", n7.fidgetwidgets.aquarium.AquariumSqWidget::class.java, 1f)),
            picture = { context, size -> (if (size.aspect < 1.5f) n7.fidgetwidgets.aquarium.AquariumSqDef else n7.fidgetwidgets.aquarium.AquariumDef).preview(context) },
            document = { context, size, _ -> (if (size.aspect < 1.5f) n7.fidgetwidgets.aquarium.AquariumSqDef else n7.fidgetwidgets.aquarium.AquariumDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { n7.fidgetwidgets.aquarium.Tank.style(it) + n7.fidgetwidgets.aquarium.Tank.goal(it) * 10 + n7.fidgetwidgets.aquarium.Tank.count(it) * 1000 },
            catchTap = false,
            settings = { changed ->
                fun again() { n7.fidgetwidgets.aquarium.AquariumDef.refresh(context); n7.fidgetwidgets.aquarium.AquariumSqDef.refresh(context); changed() }
                // the second look is offered once its pictures are in the app
                if (context.assets.list("aquarium/nothing")?.isNotEmpty() == true) {
                    add(Ds.label(context, "Стиль"))
                    add(Ds.segmented(context, listOf("Бумага", "Точки"), n7.fidgetwidgets.aquarium.Tank.style(context)) { n7.fidgetwidgets.aquarium.Tank.setStyle(context, it); again() }, top = 8)
                    add(Ds.divider(context), top = 14, height = 1)
                }
                add(Ds.label(context, "Цель на день, стаканов"), top = 12)
                add(Ds.segmented(context, n7.fidgetwidgets.aquarium.Tank.GOALS.map { it.toString() }, n7.fidgetwidgets.aquarium.Tank.GOALS.indexOf(n7.fidgetwidgets.aquarium.Tank.goal(context)).coerceAtLeast(0)) { n7.fidgetwidgets.aquarium.Tank.setGoal(context, n7.fidgetwidgets.aquarium.Tank.GOALS[it]); again() }, top = 8)
                add(Ds.label(context, "Сегодня выпито: " + n7.fidgetwidgets.aquarium.Tank.count(context)), top = 16)
                add(Ds.row(context,
                    Ds.pill(context, "Минус стакан", false) { n7.fidgetwidgets.aquarium.Tank.setCount(context, n7.fidgetwidgets.aquarium.Tank.count(context) - 1); again() },
                    Ds.pill(context, "Плюс стакан", false) { n7.fidgetwidgets.aquarium.Tank.setCount(context, n7.fidgetwidgets.aquarium.Tank.count(context) + 1); again() }), top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вода от наклона", "Вода плещется, когда наклоняешь телефон. Виджет тогда рисует само приложение: движется менее плавно и держит фоновую службу", n7.fidgetwidgets.aquarium.Tank.tilt(context)) {
                    n7.fidgetwidgets.aquarium.Tank.setTilt(context, it)
                    if (it) n7.fidgetwidgets.liquid.LiquidService.wake(context) else { n7.fidgetwidgets.aquarium.AquariumDef.tilt = 0f; n7.fidgetwidgets.liquid.LiquidService.rest(context) }
                    again()
                }, top = 12)
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", n7.fidgetwidgets.aquarium.Tank.haptics(context)) {
                    n7.fidgetwidgets.aquarium.Tank.setHaptics(context, it)
                    changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "fluff", name = "Пухосос", group = "Антистресс",
            hint = "Пух ложится сугробами, робот убирает. Тапни — приедет туда. Где пух шевелится, там спрятана вещь: монетка, ключ, пуговица, носок, а изредка золотая шишка. Выкопать её может только робот, которым ты управляешь. Находки встают на полочку: сколько за день и рекорд недели.",
            visited = true,
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.fluff.FluffWidget::class.java, 2f)),
            picture = { context, _ -> n7.fidgetwidgets.fluff.FluffDef.preview(context) },
            document = { context, _, _ -> n7.fidgetwidgets.fluff.FluffDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { n7.fidgetwidgets.fluff.Fluffs.style(it) * 2 + (if (n7.fidgetwidgets.fluff.Fluffs.clock(it)) 1 else 0) },
            catchTap = false,
            settings = { changed ->
                add(Ds.label(context, "Стиль"))
                add(Ds.segmented(context, listOf("Точки", "Бумага"), n7.fidgetwidgets.fluff.Fluffs.style(context)) {
                    n7.fidgetwidgets.fluff.Fluffs.setStyle(context, it)
                    n7.fidgetwidgets.fluff.FluffDef.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Часы", "Время справа сверху", n7.fidgetwidgets.fluff.Fluffs.clock(context)) {
                    n7.fidgetwidgets.fluff.Fluffs.setClock(context, it)
                    n7.fidgetwidgets.fluff.FluffDef.refresh(context)
                    changed()
                }, top = 12)
                add(Ds.switchRow(context, "Вибрация", "Щелчок на тап", n7.fidgetwidgets.fluff.Fluffs.haptics(context)) {
                    n7.fidgetwidgets.fluff.Fluffs.setHaptics(context, it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "runner", name = "Бегун", group = "Игры",
            hint = "Тап — прыжок. Тап в воздухе — нырок вниз: так быстрее приземлиться, например перед журавлём (под ним нельзя быть в воздухе). Тап перед самым приземлением запомнится, и он прыгнет снова. Группу ящиков бери одним прыжком, звёздочки дают +10. Каждые 300 очков день сменяется закатом и ночью.",
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.runner.RunnerWidget::class.java, 2f)),
            picture = { context, _ -> n7.fidgetwidgets.runner.RunnerDef.preview(context) },
            document = { context, _, _ -> n7.fidgetwidgets.runner.RunnerDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { n7.fidgetwidgets.runner.Runs.best(it).toInt() * 10 + n7.fidgetwidgets.runner.Runs.style(it) },
            visited = true,
            catchTap = false,
            settings = { changed ->
                add(Ds.label(context, "Стиль"))
                add(Ds.segmented(context, listOf("Бумага", "Точки"), n7.fidgetwidgets.runner.Runs.style(context)) {
                    n7.fidgetwidgets.runner.Runs.setStyle(context, it)
                    n7.fidgetwidgets.runner.RunnerDef.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Щелчок на прыжок", n7.fidgetwidgets.runner.Runs.haptics(context)) {
                    n7.fidgetwidgets.runner.Runs.setHaptics(context, it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "island", name = "Остров", group = "Живые",
            visited = true,
            hint = "Растёт, пока ты не в телефоне, и редеет, пока смотришь на экран. С «Честным счётом» считается любое время с горящим экраном.",
            sizes = listOf(WidgetSize("4×2", IslandWidget::class.java, 2f)),
            picture = { context, _ -> IslandDef.preview(context) },
            document = { context, _, _ -> IslandDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { Real.islandDay(it) * 100 + Real.islandSeen(it) * 7919 },
            catchTap = false,
            settings = { changed ->
                val asked = n7.fidgetwidgets.real.IslandRest.wanted(context)
                val allowed = n7.fidgetwidgets.real.IslandRest.allowed(context)
                add(Ds.switchRow(context, "Честный счёт", if (asked && !allowed) "Нужен доступ: Настройки → Доступ к данным об использовании → Fidget Widgets. Включи и вернись" else "Считать по экрану телефона: погашен — растёт, горит — складывается", asked) {
                    val rest = n7.fidgetwidgets.real.IslandRest
                    // the island's document (30 cards) takes long to build: off the main thread, or the switch froze the app (ANR, Play vitals 02.12.2026)
                    fun done(on: Boolean) { rest.setWanted(context, on); kotlin.concurrent.thread(name = "island-refresh") { IslandDef.refresh(context) }; changed() }
                    if (!it || rest.allowed(context)) done(it)
                    else {
                        // before the system's page: what is read and why, in plain words (Google Play asks for this for sensitive access), with a way to say no
                        var agreed = false
                        android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                            .setTitle("Честный счёт")
                            .setMessage("Чтобы считать отдых от телефона, острову нужно знать, когда экран был включён и когда погашен.\n\n" +
                                "Для этого приложение просит «Доступ к данным об использовании». Из этих данных оно читает только включение и выключение экрана. " +
                                "Всё считается на телефоне: ничего не сохраняется и никуда не отправляется.\n\n" +
                                "Сейчас откроются настройки: включи там Fidget Widgets и вернись. Доступ можно отозвать в любой момент — остров продолжит работать в простом режиме.")
                            .setPositiveButton("Понятно") { _, _ ->
                                agreed = true
                                done(true)
                                try { context.startActivity(rest.settings()) } catch (t: Throwable) { android.util.Log.w("Island", "no usage access page", t) }
                            }
                            .setNegativeButton("Не надо") { _, _ -> }
                            .setOnDismissListener { if (!agreed) done(false) }
                            .show()
                    }
                })
                add(Ds.divider(context), top = 14, height = 1)
                if (WidgetEngine.debug(context)) {
                    add(Ds.label(context, "Уровень (для проверки): сколько карточек стоит. Через ${Real.ISLAND_DAY_MINUTES} минут сам вернётся на «сам»"), top = 12)
                    val days = listOf(0, 1, 4, 8, 14, 21, 30)
                    add(Ds.segmented(context, days.map { if (it == 0) "сам" else it.toString() }, days.indexOf(Real.islandDay(context)).coerceAtLeast(0)) {
                        Real.setIslandDay(context, days[it])
                        kotlin.concurrent.thread(name = "island-refresh") { IslandDef.refresh(context) }
                        changed()
                    }, top = 8)
                    add(Ds.divider(context), top = 14, height = 1)
                }
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", Real.haptics(context, "island")) {
                    Real.setHaptics(context, "island", it)
                    changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "farm", name = "Загон", group = "Время",
            hint = "Овечка — минута, корова — десять. Тап — пошёл отсчёт, тап — пауза.",
            sizes = listOf(WidgetSize("4×2", FarmWideWidget::class.java, 2f), WidgetSize("2×2", FarmWidget::class.java, 1f)),
            picture = { context, size -> (if (size.provider == FarmWidget::class.java) FarmDef else FarmWideDef).preview(context) },
            document = { context, size, _ -> (if (size.provider == FarmWidget::class.java) FarmDef else FarmWideDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { Farm.minutes(it) },
            catchTap = false,
            settings = { changed ->
                add(Ds.label(context, "Сколько минут"))
                add(Ds.segmented(context, FarmDef.MINUTES.map { it.toString() }, FarmDef.MINUTES.indexOf(Farm.minutes(context)).coerceAtLeast(0)) {
                    Farm.setMinutes(context, FarmDef.MINUTES[it])
                    FarmDef.refresh(context)
                    FarmWideDef.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Отклик на тап", Real.haptics(context, "farm")) {
                    Real.setHaptics(context, "farm", it)
                    changed()
                }, top = 12)
                screenFxRows("Стадо на весь экран", "В конце животные сбегаются в загон со всего экрана", changed, exact = true)
                n7.fidgetwidgets.real.Farm.restoreAlarm(context)   // back from the system's settings with a permission: the herd's alarm for a running timer
            },
        ),
        CatalogEntry(
            id = "excuse", name = "Генератор оправданий", group = "Оракулы",
            hint = "Нажми на табло — получишь новую отмазку.",
            sizes = listOf(WidgetSize("4×2", ExcuseWidget::class.java, ExcuseScene.W / ExcuseScene.H)),
            picture = { context, _ -> ExcuseScene.render(1024, 490, ExcuseState.load(context), ExcuseScene.TOTAL_TIME) },
            document = { context, _, animate ->
                ExcuseScene.document(WidgetEngine.profile(), ExcuseState.load(context), animate)
            },
            tap = {
                ExcuseState.spin(it)
                ExcuseWidget.refresh(it)
            },
            settings = { changed ->
                val apply = {
                    ExcuseWidget.refresh(context)
                    ExcuseWidget.scheduleAuto(context)
                    changed()
                }
                add(Ds.switchRow(
                    context, "Сама придумывает", "Новая отмазка примерно раз в час", ExcuseSettings.auto(context),
                ) {
                    ExcuseSettings.setAuto(context, it)
                    apply()
                })
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.label(context, "Повод"), top = 14)
                add(Ds.segmented(context, ExcuseSettings.HEADER_NAMES, ExcuseSettings.header(context)) {
                    ExcuseSettings.setHeader(context, it)
                    apply()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.settingRow(context, "Цвет точек", Ds.swatches(
                    context, ExcuseSettings.COLORS, ExcuseSettings.COLOR_NAMES, ExcuseSettings.color(context),
                ) {
                    ExcuseSettings.setColor(context, it)
                    apply()
                }), top = 10)
            },
        ),
        CatalogEntry(
            id = "liquid", name = "Вода и песок", group = "Живые",
            hint = "Наклони телефон — вода перельётся, песок съедет.",
            sizes = listOf(
                WidgetSize("2×2", LiquidWidget::class.java, LiquidWidget.ASPECT_SQUARE),
                WidgetSize("4×2", LiquidWideWidget::class.java, LiquidWidget.ASPECT_WIDE),
            ),
            picture = { context, size ->
                val width = (480 * size.aspect).roundToInt()
                val cols = MatterStyle.load(context).columns(size.aspect)
                if (MatterSettings.isSand(context)) SandScene.picture(width, 480, cols, SandScene.Look.load(context))
                else LiquidScene.picture(width, 480, cols, LiquidScene.Look.load(context))
            },
            document = { context, size, _ ->
                LiquidScene.document(WidgetEngine.profile(), MatterStyle.load(context).columns(size.aspect), LiquidScene.Look.load(context))
            },
            // Sand needs memory between frames: on the page it runs in the app itself.
            liveView = { context, size ->
                if (MatterSettings.isSand(context)) SandView(context, MatterStyle.load(context).columns(size.aspect), SandScene.Look.load(context))
                else null
            },
            // Glitch visits the sand (ghost/Visits.SAND): he digs for the odd grain
            visited = true,
            // Which settings exist depends on the filling and on the style.
            layoutKey = { MatterSettings.isSand(it) to MatterStyle.load(it) },
            settings = { changed ->
                val sand = MatterSettings.isSand(context)
                val coloured = MatterStyle.load(context) == MatterStyle.DENSE
                val apply = {
                    LiquidWidget.refresh(context)
                    changed()
                }
                add(Ds.label(context, "Что внутри"))
                add(Ds.segmented(context, listOf("Вода", "Песок"), if (sand) 1 else 0) {
                    MatterSettings.setSand(context, it == 1)
                    apply()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.label(context, "Вид"), top = 14)
                add(Ds.segmented(context, MatterStyle.NAMES, MatterSettings.style(context)) {
                    MatterSettings.setStyle(context, it)
                    apply()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                if (sand) {
                    val settings = MatterSettings.sand
                    if (coloured) {
                        add(Ds.settingRow(context, "Цвет", Ds.swatches(
                            context, SandScene.FILLS.map { it.base }, SandScene.FILLS.map { it.name }, settings.fill(context),
                        ) {
                            settings.setFill(context, it)
                            apply()
                        }), top = 10)
                    } else {
                        add(Ds.text(context, "Цвет выбирается в виде «Плотный».", 12f, Ds.MUTED), top = 12)
                    }
                } else {
                    val settings = MatterSettings.liquid
                    if (coloured) {
                        add(Ds.settingRow(context, "Заливка", Ds.swatches(
                            context, LiquidScene.FILLS.map { it.base }, LiquidScene.FILLS.map { it.name }, settings.fill(context),
                        ) {
                            settings.setFill(context, it)
                            apply()
                        }), top = 10)
                        add(Ds.divider(context), top = 10, height = 1)
                    }
                    add(Ds.label(context, "Кто живёт"), top = 14)
                    add(Ds.segmented(context, LiquidScene.PET_NAMES, settings.pet(context)) {
                        settings.setPet(context, it)
                        apply()
                    }, top = 8)
                }
            },
        ),
        CatalogEntry(
            id = "spinner", name = "Спиннер", group = "Антистресс",
            visited = true,
            hint = "Крути пальцем в любую сторону — он докручивается сам и щёлкает.",
            sizes = listOf(WidgetSize("2×2", SpinnerWidget::class.java, 1f)),
            picture = { context, _ ->
                val motion = Spinner.motion(context)
                SpinnerScene.render(480, 30f + motion.angleAt(motion.age()), Spinner.blades(context), skin = Spinner.skin(context))
            },
            document = { context, _, _ ->
                SpinnerScene.document(WidgetEngine.profile(), Spinner.blades(context), Spinner.haptics(context), skin = Spinner.skin(context))
            },
            // The document takes the finger itself and must not be covered by a tap catcher.
            catchTap = false,
            settings = { changed ->
                val apply = {
                    SpinnerWidget.refresh(context)
                    changed()
                }
                add(Ds.label(context, "Лопасти"))
                add(Ds.segmented(context, Spinner.BLADES.map { it.toString() }, Spinner.bladesIndex(context)) {
                    Spinner.setBlades(context, it)
                    apply()
                }, top = 8)
                add(Ds.label(context, "Цвет"), top = 14)
                add(Ds.segmented(context, n7.fidgetwidgets.spinner.SpinnerSkin.ALL.map { it.name }, Spinner.skinIndex(context)) {
                    Spinner.setSkin(context, it)
                    apply()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Щелчок на каждую лопасть", Spinner.haptics(context)) {
                    Spinner.setHaptics(context, it)
                    apply()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "bottle", name = "Флип ботл", group = "Игры",
            visited = true,
            hint = "Подбрось бутылку так, чтобы она встала. Получится на крышку — тройное очко.",
            sizes = listOf(WidgetSize("2×2", BottleWidget::class.java, 1f)),
            picture = { context, _ ->
                BottleScene.render(480, 0f, 0f, Bottle.streak(context), Bottle.best(context), "", 0, if (Bottle.mode(context) == BottleScene.METER) 0.3f else null, Bottle.level(context))
            },
            document = { context, _, _ ->
                BottleScene.document(WidgetEngine.profile(), Bottle.mode(context), Bottle.level(context), Bottle.haptics(context))
            },
            layoutKey = { Bottle.mode(it) to Bottle.level(it) },
            // The document takes the finger itself.
            catchTap = false,
            settings = { changed ->
                add(Ds.label(context, "Как бросать"))
                add(Ds.segmented(context, BottleScene.MODES, Bottle.mode(context)) {
                    Bottle.setMode(context, it)
                    BottleWidget.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.label(context, "Сложность"), top = 14)
                add(Ds.segmented(context, BottlePhysics.Level.entries.map { it.title }, Bottle.level(context).ordinal) {
                    Bottle.setLevel(context, it)
                    BottleWidget.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Стук о стол, звяк на крышку, шлепок при падении", Bottle.haptics(context)) {
                    Bottle.setHaptics(context, it)
                    BottleWidget.refresh(context)
                    changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "seasick", name = "Укачало", group = "Живые",
            hint = "Потряси телефон или потыкай в лицо. Только не перестарайся.",
            sizes = listOf(WidgetSize("2×2", SickWidget::class.java, 1f)),
            picture = { context, _ -> SickScene().render(480, Seasick(Seasick.hero(context))) },
            liveView = { context, _ -> SickView(context, Seasick.hero(context), Seasick.haptics(context)) },
            layoutKey = { listOf(Seasick.hero(it), Seasick.haptics(it), Seasick.shakeAlways(it)) },
            // The live view takes the finger itself.
            catchTap = false,
            settings = { changed ->
                add(Ds.label(context, "Кого укачивает"))
                add(Ds.segmented(context, Seasick.HEROES, Seasick.hero(context)) {
                    Seasick.setHero(context, it)
                    SickWidget.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.label(context, "Цвет рвоты"), top = 14)
                add(Ds.segmented(context, n7.fidgetwidgets.sick.SickInk.ALL.map { it.name }, Seasick.ink(context)) {
                    Seasick.setInk(context, it)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Икает, когда мутит; рывки и шлепки, когда тошнит", Seasick.haptics(context)) {
                    Seasick.setHaptics(context, it)
                    changed()
                }, top = 12)
                add(Ds.switchRow(context, "Мутит от тряски всегда",
                    if (Seasick.shakeAlways(context)) "Трясёшь телефон — мутит, даже в кармане. Выключи, и тряска будет действовать только после тапа"
                    else "Тряска действует только после тапа по лицу: один раз стошнит — и снова не замечает тряски до следующего тапа",
                    Seasick.shakeAlways(context)) {
                    Seasick.setShakeAlways(context, it)
                    changed()
                }, top = 12)
                screenFxRows("На весь экран", "Тошнит прямо на стекло телефона", changed)
                add(Ds.divider(context), top = 14, height = 1)
                doomscrollRows()
            },
        ),
        CatalogEntry(
            id = "bubbles", name = "Лопай пузырьки", group = "Антистресс",
            visited = true,
            hint = "Лопай пальцем. Через восемь секунд пузырёк надуется обратно.",
            sizes = listOf(WidgetSize("4×2", BubbleWidget::class.java, BubbleScene.CARD_W / BubbleScene.CARD_H)),
            picture = { _, _ -> BubbleScene.picture(1004, 480) },
            document = { context, _, _ -> BubbleScene.document(WidgetEngine.profile(), Bubbles.haptics(context)) },
            // The document takes the finger itself and must not be covered by a tap catcher.
            catchTap = false,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Щелчок на каждый хлопок", Bubbles.haptics(context)) {
                    Bubbles.setHaptics(context, it)
                    BubbleWidget.refresh(context)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "ghost", name = "Глитч", group = "Живые",
            hint = "Наш призрак из строк. Тапни куда угодно — летит туда, хвост вьётся следом. Тапни по нему — пугается. Ночью спит. Сзади часы. Ходит в гости к играм со значком призрака — поставь их рядом.",
            // only the 4×2 panel since 30.11.2026 (the owner): the 2×2 provider stays for copies already placed and for the visits' alarm
            sizes = listOf(WidgetSize("4×2", n7.fidgetwidgets.ghost.GhostWideWidget::class.java, 2f)),
            retired = listOf(WidgetSize("2×2", n7.fidgetwidgets.ghost.GhostWidget::class.java, 1f)),
            picture = { context, size -> (if (size.aspect < 1.5f) n7.fidgetwidgets.ghost.GhostDef else n7.fidgetwidgets.ghost.GhostWideDef).preview(context) },
            document = { context, size, _ -> (if (size.aspect < 1.5f) n7.fidgetwidgets.ghost.GhostDef else n7.fidgetwidgets.ghost.GhostWideDef).document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { listOf(n7.fidgetwidgets.ghost.Ghosts.style(it), n7.fidgetwidgets.ghost.Ghosts.clock(it), Supporter.has(it), ghostLocked) },
            catchTap = false,
            settings = { changed ->
                val G = n7.fidgetwidgets.ghost.Ghosts
                val paid = Supporter.has(context)
                // every look and clock is drawn ahead in the background, so switching does not stall the page
                G.prewarm(context)
                fun pickStyle(id: Int) { G.setStyle(context, id); G.resend(context); changed() }
                fun pickClock(id: Int) { G.setClock(context, id); G.resend(context); changed() }
                val style = G.style(context)
                val clock = G.clock(context)
                add(Ds.label(context, "Тема"))
                add(Ds.segmented(context, G.STYLES, G.STYLE_IDS.indexOf(style)) { pickStyle(G.STYLE_IDS[it]) }, top = 8)
                // the paid row, the second clocks and the scenes show only after the coffee: nothing on this page says
                // that something can be bought (the owner, 01.12.2026); the coffee is offered only by the cup in the gallery
                if (paid) add(Ds.segmented(context, G.PAID_STYLES, G.PAID_STYLE_IDS.indexOf(style)) { pickStyle(G.PAID_STYLE_IDS[it]) }, top = 6)
                add(Ds.label(context, "Часы за спиной"), top = 14)
                add(Ds.segmented(context, G.CLOCKS, G.CLOCK_IDS.indexOf(clock)) { pickClock(G.CLOCK_IDS[it]) }, top = 8)
                if (paid) add(Ds.segmented(context, G.PAID_CLOCKS, G.PAID_CLOCK_IDS.indexOf(clock)) { pickClock(G.PAID_CLOCK_IDS[it]) }, top = 6)
                if (paid) {
                    add(Ds.divider(context), top = 14, height = 1)
                    add(Ds.switchRow(context, "Сценки", "Ловит минуту, ку-ку, жонглёр, прятки, сон на часах, пузырь", G.scenes(context)) {
                        G.setScenes(context, it); G.resend(context); changed()
                    }, top = 14)
                }
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Щелчок на тап и испуг", n7.fidgetwidgets.ghost.Ghosts.haptics(context)) {
                    n7.fidgetwidgets.ghost.Ghosts.setHaptics(context, it)
                    changed()
                })
                // his digital sick (every third time «Укачало» throws up) can come out onto the glass, as the other big moments
                add(Ds.divider(context), top = 14, height = 1)
                screenFxRows("На весь экран", "Когда Глитча мутит от «Укачало», его цифровой блевок летит на стекло", changed)
            },
        ),
        CatalogEntry(
            id = "domino", name = "Домино", group = "Антистресс",
            hint = "Толкни любую костяшку: волна побежит в обе стороны, а потом встанет новый узор. Устрой пять волн подряд.",
            sizes = listOf(WidgetSize("4×2", DominoWidget::class.java, 2f)),
            picture = { context, _ -> DominoDef.preview(context) },
            document = { context, _, _ -> DominoDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Треск костяшек", Toys.haptics(context, "domino")) {
                    Toys.setHaptics(context, "domino", it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "plasma", name = "Плазменный шар", group = "Антистресс",
            hint = "Приложи палец к стеклу и веди вверх-вниз: молнии сбегутся и пойдут за ним. Поиграй подольше, чтобы раскалился, и коснись ещё раз.",
            sizes = listOf(WidgetSize("2×2", PlasmaWidget::class.java, 1f)),
            picture = { context, _ -> PlasmaDef.preview(context) },
            document = { context, _, _ -> PlasmaDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Сухой треск под пальцем", Toys.haptics(context, "plasma")) {
                    Toys.setHaptics(context, "plasma", it)
                    changed()
                })
                add(Ds.divider(context), top = 14, height = 1)
                screenFxRows("На весь экран", "Когда шар перегреется, молнии бьют по всему экрану", changed)
            },
        ),
        CatalogEntry(
            id = "brulee", name = "Крем-брюле", group = "Антистресс",
            hint = "Бей ложкой по корочке: с пятого удара она разлетится. Съешь крем, и приготовится новая порция. А горелку лучше не дразнить.",
            sizes = listOf(WidgetSize("2×2", n7.fidgetwidgets.toys.BruleeWidget::class.java, 1f)),
            picture = { context, _ -> n7.fidgetwidgets.toys.BruleeDef.preview(context) },
            document = { context, _, _ -> n7.fidgetwidgets.toys.BruleeDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Хруст корочки под ложкой", Toys.haptics(context, "brulee")) {
                    Toys.setHaptics(context, "brulee", it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "trap", name = "Мухоловка", group = "Живые",
            hint = "Подожди, пока муха сядет, и тапни: ловушка захлопнется. Поторопишься — улетит. Накорми её пятью мухами.",
            sizes = listOf(WidgetSize("2×2", n7.fidgetwidgets.toys.TrapWidget::class.java, 1f)),
            picture = { context, _ -> n7.fidgetwidgets.toys.TrapDef.preview(context) },
            document = { context, _, _ -> n7.fidgetwidgets.toys.TrapDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Хлопок, и как муха бьётся внутри", Toys.haptics(context, "trap")) {
                    Toys.setHaptics(context, "trap", it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "ferro", name = "Магнитная капля", group = "Антистресс",
            hint = "Чёрное масло тянется к пальцу шипами, а от тапа по нему бежит кольцо. Тапни восемь раз подряд.",
            sizes = listOf(WidgetSize("2×2", FerroWidget::class.java, 1f)),
            picture = { context, _ -> FerroDef.preview(context) },
            document = { context, _, _ -> FerroDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.switchRow(context, "От наклона телефона", "Масло перетекает на нижнюю сторону, от тряски идут кольца. Виджет тогда рисует само приложение: остаются тапы, вести пальцем нельзя, работает фоновая служба", n7.fidgetwidgets.toys.Tilt.on(context, "ferro")) {
                    n7.fidgetwidgets.toys.Tilt.set(context, FerroDef, it)
                    changed()
                })
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Толчок и затихающая волна", Toys.haptics(context, "ferro")) {
                    Toys.setHaptics(context, "ferro", it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "newton", name = "Маятник Ньютона", group = "Антистресс",
            hint = "Тапни по крайнему шару — полетит один, по второму — два, по среднему — три. Тапай ещё, и раскачается до предела.",
            sizes = listOf(WidgetSize("2×2", NewtonWidget::class.java, 1f)),
            picture = { context, _ -> NewtonDef.preview(context) },
            document = { context, _, _ -> NewtonDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.switchRow(context, "Вибрация", "Щелчок на каждый удар шаров", Toys.haptics(context, "newton")) {
                    Toys.setHaptics(context, "newton", it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "jelly", name = "Желе", group = "Антистресс",
            hint = "Ткни в бок, потяни вниз и отпусти. Внутри что-то застряло. Если долго тыкать, желе не выдержит.",
            sizes = listOf(WidgetSize("2×2", JellyWidget::class.java, 1f)),
            picture = { context, _ -> JellyDef.preview(context) },
            document = { context, _, _ -> JellyDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.switchRow(context, "От наклона телефона", "Желе качается и трясётся вместе с телефоном. Виджет тогда рисует само приложение: остаются тапы, вести пальцем нельзя, работает фоновая служба", n7.fidgetwidgets.toys.Tilt.on(context, "jelly")) {
                    n7.fidgetwidgets.toys.Tilt.set(context, JellyDef, it)
                    changed()
                })
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Мягкая дрожь", Toys.haptics(context, "jelly")) {
                    Toys.setHaptics(context, "jelly", it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "coin", name = "Монетка с характером", group = "Оракулы",
            hint = "Спроси и тапни: да или нет. Изредка встаёт на ребро.",
            sizes = listOf(WidgetSize("2×2", CoinWidget::class.java, 1f)),
            picture = { context, _ -> CoinDef.preview(context) },
            document = { context, _, _ -> CoinDef.document(context, WidgetEngine.profile(), homeScreen = false) },
            layoutKey = { Coins.style(it) },
            catchTap = false,
            settings = { changed ->
                add(Ds.label(context, "Стиль"))
                add(Ds.segmented(context, listOf("Бумага", "Точки"), Coins.style(context)) {
                    Coins.setStyle(context, it)
                    CoinDef.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Подброс и стук при падении", Coins.haptics(context)) {
                    Coins.setHaptics(context, it)
                    changed()
                })
            },
        ),
        CatalogEntry(
            id = "advent", name = "Адвент-календарь", group = "Время",
            hint = "Отсчёт до Нового года. В декабре каждый день открывай дверцу: там подарок. Потыкай его пять раз подряд.",
            sizes = listOf(WidgetSize("4×2", AdventWidget::class.java, 2f), WidgetSize("2×2", n7.fidgetwidgets.advent.AdventSqWidget::class.java, 1f)),
            picture = { context, size -> AdventWidget.preview(context, size.aspect < 1.5f) },
            document = { context, size, _ -> AdventScene.document(WidgetEngine.profile(), AdventWidget.spec(context, size.aspect < 1.5f), Advent.haptics(context)) },
            layoutKey = { Advent.testDay(it) },
            // The document takes the finger itself.
            catchTap = false,
            settings = { changed ->
                if (WidgetEngine.debug(context)) {   // looking at other days is for testing: in the release it would open every gift early
                    add(Ds.label(context, "Посмотреть подарок"))
                    val day = Advent.testDay(context)
                    val name = if (day in 1..31) "$day декабря · ${Gifts.all[day - 1].name}" else "Сегодня"
                    fun pick(d: Int) {
                        Advent.setTestDay(context, d)
                        AdventWidget.refresh(context)
                        changed()
                    }
                    // Arrows at their own width, the day between them takes the rest and may wrap;
                    // the way back to today goes on its own line, so nothing is cut on a narrow screen.
                    add(LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = android.view.Gravity.CENTER_VERTICAL
                        addView(Ds.pill(context, "‹", false) { pick(if (day <= 1) 31 else day - 1) })
                        addView(Ds.text(context, name, 16f).apply { gravity = android.view.Gravity.CENTER },
                            LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = context.dp(8); marginEnd = context.dp(8) })
                        addView(Ds.pill(context, "›", false) { pick(if (day >= 31) 1 else day + 1) })
                    }, top = 8)
                    if (day != 0) add(Ds.atEnd(context, Ds.pill(context, "Вернуть сегодня", false) { pick(0) }), top = 10)
                    add(Ds.divider(context), top = 14, height = 1)
                }
                add(Ds.switchRow(context, "Вибрация", "Щелчок дверцы, тычок в подарок, своя дрожь у каждой пасхалки", Advent.haptics(context)) {
                    Advent.setHaptics(context, it)
                    AdventWidget.refresh(context)
                    changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "pet", name = "Питомец", group = "Живые",
            hint = "Кот во дворике. Тапай по всему: миска, клубок, будильник, лампа, куст, лежанка, сам кот. Он просит, чего хочет.",
            sizes = listOf(WidgetSize("4×2", YardWidget::class.java, 2f)),
            picture = { context, _ -> YardWidget.preview(context) },
            document = { context, _, _ ->
                YardScene.document(
                    WidgetEngine.profile(), YardFrames.load(context), PetLife.mood(context), PetLife.want(context), Yard.clock(context), PetLife.haptics(context),
                    YardFrames.budget(context),
                )
            },
            layoutKey = { Yard.clock(it) },
            // The document takes the finger itself.
            catchTap = false,
            settings = { changed ->
                add(Ds.switchRow(context, "Часы", "Будильник во дворике показывает время", Yard.clock(context)) {
                    Yard.setClock(context, it)
                    YardWidget.refresh(context)
                    changed()
                })
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Мурчит, когда гладишь; хрумкает, когда ест", PetLife.haptics(context)) {
                    PetLife.setHaptics(context, it)
                    YardWidget.refresh(context)
                    changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "useless", name = "Бесполезная машина", group = "Антистресс",
            hint = "Включи тумблер. Машина выключит. У неё бывает разное настроение.",
            sizes = listOf(WidgetSize("2×2", UselessWidget::class.java, 1f)),
            picture = { context, _ -> UselessWidget.preview(context) },
            document = { context, _, _ -> UselessScene.document(WidgetEngine.profile(), Useless.haptics(context), skin = Useless.skin(context)) },
            // The document takes the finger itself.
            catchTap = false,
            visited = true,
            settings = { changed ->
                add(Ds.label(context, "Коробка"))
                add(Ds.segmented(context, n7.fidgetwidgets.useless.UselessSkin.ALL.map { it.name }, Useless.skinIndex(context)) {
                    Useless.setSkin(context, it)
                    UselessWidget.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Щелчок тумблера, щелчок руки, хлопок крышки", Useless.haptics(context)) {
                    Useless.setHaptics(context, it)
                    UselessWidget.refresh(context)
                    changed()
                }, top = 12)
            },
        ),
        CatalogEntry(
            id = "crack", name = "Трещины", group = "Антистресс",
            visited = true,
            hint = "Тапай — экран трескается прямо под пальцем. Стекло, лёд или фарфор с золотом.",
            sizes = listOf(WidgetSize("2×2", CrackWidget::class.java, 1f)),
            picture = { context, _ -> CrackWidget.preview(context) },
            document = { context, _, _ -> CrackScene.document(WidgetEngine.profile(), Crack.material(context), Crack.haptics(context)) },
            layoutKey = { Crack.material(it) },
            // The document takes the finger itself.
            catchTap = false,
            settings = { changed ->
                add(Ds.label(context, "Материал"))
                add(Ds.segmented(context, CrackScene.MATERIALS, Crack.material(context)) {
                    Crack.setMaterial(context, it)
                    CrackWidget.refresh(context)
                    changed()
                }, top = 8)
                add(Ds.divider(context), top = 14, height = 1)
                add(Ds.switchRow(context, "Вибрация", "Хруст на каждый удар, раскат, когда разлетается", Crack.haptics(context)) {
                    Crack.setHaptics(context, it)
                    CrackWidget.refresh(context)
                    changed()
                }, top = 12)
            },
        ),
    )

    /** Any widget, also one out of season (a placed advent calendar still opens its page). */
    fun find(id: String?): CatalogEntry? = everything.firstOrNull { it.id == id }
    val everything: List<CatalogEntry> get() = LabHook.entries + all

    /** The latest batch: the tab the app opens on (the owner, 15.12.2026). They stay in their own groups too. The next batch takes their place here. */
    private val NEW = listOf("brulee", "trap", "domino", "plasma", "ferro", "newton", "jelly")
    val newest: List<CatalogEntry> get() = LabHook.entries + entries.filter { it.id in NEW }

    /** Order of the groups on the gallery's filter. */
    val groups = listOf("Игры", "Живые", "Время", "Оракулы", "Антистресс")
}

/**
 * The rows for a moment drawn over the whole screen (engine/ScreenFx.kt), the same in every widget that has one: the
 * permission to draw over other apps, and where (only over the home screen, which needs usage access, or over any app).
 */
private fun LinearLayout.screenFxRows(title: String, subtitle: String, changed: () -> Unit, exact: Boolean = false) {
    // the rows show and hide one another; they live in their own box and are laid out anew in it on every change
    val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    add(box, top = 0)
    fun fill() {
        box.removeAllViews()
        box.screenFxFill(title, subtitle, exact) { fill(); changed() }
    }
    fill()
}

/** One thing a setting needs from the phone: a mark when it is there, else a button to the system's page. */
private fun LinearLayout.need(name: String, why: String, ok: Boolean, open: () -> Unit) {
    val line = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
    line.addView(LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(Ds.text(context, name, 14f))
        addView(Ds.text(context, why, 12f, Ds.MUTED))
    }, LinearLayout.LayoutParams(0, -2, 1f))
    line.addView(if (ok) Ds.text(context, "✓ есть", 14f, Ds.ACCENT) else Ds.pill(context, "Включить", filled = true) { open() },
        LinearLayout.LayoutParams(-2, -2).apply { marginStart = context.dp(12) })
    add(line, top = 8)
}

/** «Против залипания» (sick/Doomscroll.kt): its switch, the limit, what it needs, and a look at how it will be. */
private fun LinearLayout.doomscrollRows() {
    val doom = n7.fidgetwidgets.sick.Doomscroll
    val fx = n7.fidgetwidgets.engine.ScreenFx
    val box = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    add(box, top = 0)
    fun fill() {
        box.removeAllViews()
        with(box) {
            val on = doom.enabled(context)
            add(Ds.switchRow(context, "Против залипания", "Засиделся в ленте — заблюёт экран прямо поверх неё, и дальше всё чаще, пока не отложишь телефон", on) {
                doom.setEnabled(context, it)
                fill()
            }, top = 12)
            if (!on) return
            add(Ds.label(context, "Сколько минут терпит"), top = 14)
            add(Ds.segmented(context, doom.LIMITS.map { it.toString() }, doom.LIMITS.indexOf(doom.limit(context))) { doom.setLimit(context, doom.LIMITS[it]) }, top = 8)
            add(Ds.text(context, "Считает время подряд в TikTok, YouTube, Instagram, VK, X, Reddit, Pinterest и похожих. Отдохнул ${doom.BREAK_MIN} минут — счёт заново. " +
                "Всё считается на телефоне, ничего не сохраняется и не отправляется.", 12f, Ds.MUTED), top = 8)
            add(Ds.text(context, "Что нужно", 12f, Ds.MUTED), top = 14)
            need("«Укачало» на рабочем столе", "пока он стоит, счёт идёт", SickWidget.ids(context).isNotEmpty()) {
                val entry = Catalog.find("seasick") ?: return@need
                PickerPictures.whenQuiet { PickerPictures.pin(context, entry, entry.sizes[0]) }
            }
            need("Поверх других приложений", "рисовать поверх ленты", fx.permitted(context)) {
                try { context.startActivity(fx.askIntent(context)) } catch (t: Throwable) { android.util.Log.w("ScreenFx", "no overlay settings page", t) }
            }
            need("Данные об использовании", "видеть, что открыта лента", fx.usageAllowed(context)) {
                // before the system's page: what is read and why, in plain words (Google Play asks for this for sensitive access)
                android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle("Против залипания")
                    .setMessage("Чтобы понять, что ты засиделся в ленте, приложению нужно знать, какое приложение открыто и как долго.\n\n" +
                        "Для этого оно просит «Доступ к данным об использовании». Из этих данных оно считает только время подряд в лентах: TikTok, YouTube, Instagram, VK и похожих. " +
                        "Ничего не сохраняется и никуда не отправляется.")
                    .setPositiveButton("Понятно") { _, _ -> try { context.startActivity(fx.usageIntent()) } catch (t: Throwable) { android.util.Log.w("ScreenFx", "no usage access page", t) } }
                    .setNegativeButton("Не надо") { _, _ -> }
                    .show()
            }
            if (fx.permitted(context)) add(Ds.link(context, "Показать, как это будет") { doom.show(context, doom.limit(context), 0) }, top = 6)
        }
    }
    fill()
}

private fun LinearLayout.screenFxFill(title: String, subtitle: String, exact: Boolean, changed: () -> Unit) {
    val fx = n7.fidgetwidgets.engine.ScreenFx
    val permitted = fx.permitted(context)
    val on = permitted && fx.enabled(context)
    val note = if (fx.enabled(context) && !permitted) "$subtitle. Нужно разрешение «Поверх других приложений»: включи Fidget Widgets и вернись" else subtitle
    // off: just our own switch, no trip to the system's settings; on: the system's page only when the permission is missing
    add(Ds.switchRow(context, title, note, on) { want ->
        fx.setEnabled(context, want)
        if (want && !permitted) try { context.startActivity(fx.askIntent(context)) } catch (t: Throwable) { android.util.Log.w("ScreenFx", "no overlay settings page", t) }
        changed()
    }, top = 12)
    if (!on) return
    add(Ds.label(context, "Где показывать"), top = 14)
    add(Ds.segmented(context, listOf("Только на рабочем столе", "Поверх всех приложений"), if (fx.everywhere(context)) 1 else 0) {
        fx.setEverywhere(context, it == 1)
        changed()
    }, top = 8)
    // What it needs, as a short list with a mark or a button on each line (the owner, 01.12.2026: he had switched on
    // everything he saw and the herd still never came: the two small links below the switch went unnoticed)
    val home = !fx.everywhere(context)
    add(Ds.text(context, "Что нужно", 12f, Ds.MUTED), top = 14)
    need("Поверх других приложений", "рисовать на весь экран", permitted) {
        try { context.startActivity(fx.askIntent(context)) } catch (t: Throwable) { android.util.Log.w("ScreenFx", "no overlay settings page", t) }
    }
    // a moment at an exact time (the farm's herd): exact alarms are off by default on Android 14+; without them the herd still
    // comes while the app is alive from the tap that started the timer (FarmRushClock), but not after Android has closed it
    if (exact) need("Будильники и напоминания", "чтобы стадо прибежало точно к концу таймера", fx.exactAllowed(context)) {
        try { context.startActivity(fx.exactIntent(context)) } catch (t: Throwable) { android.util.Log.w("ScreenFx", "no exact alarm page", t) }
    }
    // over every app it shows without it, but only on the home screen does the finger play with the scene (wipe the sick,
    // toss an animal): without usage access it cannot tell the home screen, and touches go through (the owner, 01.12.2026:
    // "раньше можно было разводить жижу руками")
    run {
        need("Данные об использовании", if (home) "чтобы знать, что открыт рабочий стол" else "чтобы на рабочем столе можно было трогать пальцем", fx.usageAllowed(context)) {
            // before the system's page: what is read and why, in plain words (Google Play asks for this for sensitive access)
            android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Только на рабочем столе")
                .setMessage("Чтобы показывать анимацию только поверх рабочего стола, приложению нужно знать, какое приложение сейчас открыто.\n\n" +
                    "Для этого оно просит «Доступ к данным об использовании». Из этих данных оно смотрит только одно: открыт ли рабочий стол в момент анимации. " +
                    "Ничего не сохраняется и никуда не отправляется.\n\n" +
                    "Без доступа анимация на весь экран не показывается — виджет играет её внутри себя.")
                .setPositiveButton("Понятно") { _, _ -> try { context.startActivity(fx.usageIntent()) } catch (t: Throwable) { android.util.Log.w("ScreenFx", "no usage access page", t) } }
                .setNegativeButton("Не надо") { _, _ -> }
                .show()
        }
    }
}

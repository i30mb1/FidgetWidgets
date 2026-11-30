# Вибрация в виджетах на рабочем столе (Remote Compose, Android 16+)

Проверено 26.11.2026 на Nothing Phone (A024), Android 17 (SDK 37, сборка C5.0-260924-2115), лаунчер Nothing.
В первых версиях этой заметки система ошибочно называлась Android 16. Есть ли та же заглушка в самом Android 16 — не проверено.

## Проблема

`performHaptic(...)` в документе виджета вибрирует в проигрывателе приложения (страница виджета в
приложении, библиотека `androidx.compose.remote`), но **никогда — на рабочем столе**.

Что проверено:

- `adb shell dumpsys vibrator_manager` показывает каждую вибрацию: приложение и чем кончилось. Щелчки
  со страницы в приложении видны как `finished | usage: TOUCH | n7.fidgetwidgets`. Пузырьки и спиннер
  на рабочем столе **не добавляют ни одной записи**, даже `ignored_*`.
- Дело не в настройках телефона (`haptic_feedback_enabled = 1`, сила касаний MEDIUM, «Не беспокоить»
  выключен) и не в том, где стоит команда: щелчок вне `particlesLoop` или по простой смене счётчика
  тоже пропадает.
- Причина — в самом Android. Вытащил `/system/framework/framework.jar` и прочитал `dexdump -d` (из
  build-tools). Системная копия проигрывателя (`com.android.internal.widget.remotecompose`) всё
  подключает: `RemoteComposePlayer.setDocument` всегда зовёт `HapticSupport.setupHaptics`, а тот
  переводит тип по таблице и зовёт `View.performHapticFeedback`. Но звено между ними,
  `CoreDocument.haptic(int)`, — **пустой метод** (2 слова кода: `return-void`). Цепочка:
  `HapticFeedback.apply` → `RemoteContext.hapticEffect` → `AndroidRemoteContext.hapticEffect` →
  `CoreDocument.haptic` → ничего. В библиотеке тот же метод зовёт `mHapticEngine.haptic(type)`,
  поэтому в приложении всё работает.
- В интернете об этом ничего нет; починено ли в Android 17 — неизвестно.

## Обход, который работает

Документ не может вибрировать, но может **сообщить приложению** о касании, а вибрирует приложение.

1. **Документ:** на касание запускает действие хоста с подписью.

   ```kotlin
   val touchX = createTextFromFloat(Rc.Touch.POSITION_X, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
   val touchY = createTextFromFloat(Rc.Touch.POSITION_Y, 5, 1, Rc.TextFromFloat.PAD_PRE_NONE)
   val where = textMerge(touchX, textCreateId(";"), touchY)
   box(RecordingModifier().fillMaxSize().onClick(HostAction(TOUCH_ACTION, where))) { ... }
   ```

   `HostAction(actionId, textId)` пишет `HostActionMetadataOperation`; системный проигрыватель читает
   текст **в момент срабатывания** (`RemoteContext.getText(id)`), поэтому текст из живых значений
   (здесь — положение пальца) приходит свежим.

   Нужен **`onClick`**:
   - `onTouchDown` срабатывает, но раньше, чем проигрыватель обновит `Rc.Touch.POSITION_X/Y`, и в
     подписи оказывается прошлое касание (первое приходит как `0;0`);
   - `onTouchUp` системный проигрыватель этого телефона (Android 17) не отправляет вовсе;
   - `onClick` (нажал и отпустил) приходит с координатами этого касания. Побочный эффект: на время
     нажатия проигрыватель подсвечивает виджет серым (подсветка клика).

2. **Виджет:** связать номер действия с PendingIntent **на самом RemoteViews с DrawInstructions**
   (не на обёртке вокруг него).

   ```kotlin
   val document = RemoteViews(RemoteViews.DrawInstructions.Builder(listOf(bytes)).build())
   document.setOnClickPendingIntent(
       TOUCH_ACTION,   // любое число: сравнивается с номером действия, а не с id вида
       PendingIntent.getForegroundService(
           context, 77, Intent(context, TapHapticService::class.java).setAction(...),
           PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,   // изменяемый: лаунчер дописывает extras
       ),
   )
   ```

   В Android `RemoteViews.SetDrawInstructionAction.applyActionListener` вешает на проигрыватель
   слушатель действий. Когда документ запускает действие N, он ищет среди действий RemoteViews
   `SetOnClickResponse` с id вида N, кладёт подпись в дополняющий intent строкой
   **`remotecompose_metadata`** и отправляет PendingIntent.

3. **Приложение:** вибрирует из **службы переднего плана**. Вибрацию из фонового приёмника
   рассылок система отбрасывает (`ignored_background` в `dumpsys vibrator_manager`): фону можно
   вибрировать только как будильнику, звонку или уведомлению. Службу, запущенную из виджета, можно
   вывести на передний план (в логе «Background started FGS: Allowed»), и тогда вибрировать можно.
   `TapHapticService` стартует как `shortService`, щёлкает и сама останавливается через 4 с после
   последнего касания. Android несколько секунд не показывает уведомление такой службы, поэтому на
   деле его не видно.

4. **Учёт на стороне приложения:** приложение знает только, где был палец. Пузырёк под ним ищется
   по той же геометрии, что в документе (размер виджета — `OPTION_APPWIDGET_MIN_WIDTH` /
   `MAX_HEIGHT` × плотность экрана), а какие пузырьки лопнуты, приложение ведёт у себя по тем же
   правилам времени, что и документ.

Код: `engine/TapHapticService.kt`, `bubbles/BubbleScene.kt` (`TOUCH_ACTION`, `onClick`),
`bubbles/BubbleWidget.kt` (`refresh`, `touched`, `click`).

## Ограничения

- Щелчок приходит при отпускании пальца, а не при нажатии; задержка заметна, но терпима.
- Пока палец на виджете, проигрыватель подсвечивает его серым (так он показывает клик).
- Одно действие на касание: проведение пальцем по ряду пузырьков щёлкнет один раз — там, где палец
  оторвался.
- Сообщить можно только о касании. Вибрацию от собственного состояния документа (тик спиннера на
  каждую лопасть, пока он докручивается) так не сделать.
- Этот телефон не даёт приложению тонких «примитивов» вибрации (`areAllPrimitivesSupported` = false),
  поэтому щелчки — короткие импульсы разной силы.

## Как переиспользовать

Любой виджет, которому нужен щелчок на касание (взять спиннер, кнопка, переключатель): запустить
`HostAction(id, подпись)` из `onClick`, связать id через `setOnClickPendingIntent` на
RemoteViews с DrawInstructions и вибрировать в `TapHapticService` (добавить действие для нового
виджета).

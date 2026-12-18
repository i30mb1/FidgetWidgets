# Мухоловка: макет (18.12.2026)

Живой макет виджета 2×2: `page/index.html` (открывать через локальный сервер). Растение и муха — шейдеры из
https://github.com/gokayfem/glsl-studies (MIT, `gs/LICENSE`), отрендеренные на компьютере в спрайты: на рабочем столе шейдеры не работают.

Пересобрать картинки (из этой папки; нужны Chrome с видеокартой, numpy, Pillow):

    mkdir -p render/out && python render/make.py && python render/final.py
    for j in a b f j; do bash render/go.sh job_$j.json 110; done
    python render/pack.py

Проверить сцены: `bash render/go.sh x 50 render/check.html` → `render/out/check.png`.

- `trap.webp` — 22 шага закрытия, `near.webp` — то же, но только ближняя створка (рисуется поверх добычи).
- `PATHS` в `trap.js` — куда на карточке попадает точка створки на каждом шаге (считает `render/final.py`).
- Пасхалка: пятая муха → укус экрана двумя челюстями (`jaw_in.webp`, двигаются формулами).
- Картинки для приложения (`assets/trap`) — `render/assets.py`, команды в его начале. Сам виджет — `toys/Trap.kt`.

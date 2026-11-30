// Shared helpers + runner for the live mock-ups. Loaded before w/*.js; boot() is called after them.
var W = [];
var C = { card: "#0b0b0c", seat: "#17191c", open: "#101113", line: "#222428", fg: "#f1efe9", dim: "#8e8c86", faint: "#3a3d43", red: "#ff3b41" };
var DIGITS = {
  "0": "01110 10001 10011 10101 11001 10001 01110", "1": "00100 01100 00100 00100 00100 00100 01110",
  "2": "01110 10001 00001 00010 00100 01000 11111", "3": "01110 10001 00001 00110 00001 10001 01110",
  "4": "00010 00110 01010 10010 11111 00010 00010", "5": "11111 10000 11110 00001 00001 10001 01110",
  "6": "01110 10000 11110 10001 10001 10001 01110", "7": "11111 00001 00010 00100 01000 01000 01000",
  "8": "01110 10001 10001 01110 10001 10001 01110", "9": "01110 10001 10001 01111 00001 00001 01110",
  ":": "0 0 1 0 1 0 0", "-": "00000 00000 00000 11111 00000 00000 00000", " ": "0 0 0 0 0 0 0",
};
/** Dot-matrix text (digits, ':' '-' ' '). Returns the width drawn. */
function dotDigits(g, text, x, y, pitch, colour) {
  var cx = x;
  g.fillStyle = colour || C.fg;
  for (var i = 0; i < String(text).length; i++) {
    var rows = (DIGITS[String(text)[i]] || DIGITS[" "]).split(" ");
    for (var r = 0; r < rows.length; r++) for (var c = 0; c < rows[r].length; c++) if (rows[r][c] === "1") {
      g.beginPath(); g.arc(cx + c * pitch + pitch / 2, y + r * pitch + pitch / 2, pitch * 0.36, 0, Math.PI * 2); g.fill();
    }
    cx += (rows[0].length + 1) * pitch;
  }
  return cx - x - pitch;
}
function label(g, text, x, y, colour, size, align) {
  g.fillStyle = colour || C.dim;
  g.font = (size || 11) + 'px "JetBrains Mono", ui-monospace, Consolas, monospace';
  g.textAlign = align || "left"; g.textBaseline = "alphabetic";
  g.fillText(text, x, y);
}
var _hapticAt = -1;
function haptic() { _hapticAt = performance.now(); }

function boot() {
  var host = document.getElementById("widgets");
  W.sort(function (a, b) { return a.id.localeCompare(b.id); });
  var cards = [];
  W.forEach(function (w) {
    var wide = w.size === "4x2", LW = wide ? 540 : 260, LH = 260;
    var fig = document.createElement("figure"); fig.className = "wcard " + (wide ? "wide" : "sq"); fig.id = "w" + w.id;
    fig.innerHTML = '<div class="whead"><span class="wnum">' + w.id + '</span><h3></h3><span class="wsize">' + w.size.replace("x", "×") + "</span></div>";
    fig.querySelector("h3").textContent = w.title;
    var frame = document.createElement("div"); frame.className = "wframe";
    var cv = document.createElement("canvas"); cv.setAttribute("aria-label", w.title); cv.tabIndex = 0;
    frame.appendChild(cv); fig.appendChild(frame);
    var ctl = document.createElement("div"); ctl.className = "wctl";
    var s = {};
    var eggBtn = document.createElement("button"); eggBtn.type = "button"; eggBtn.textContent = "Пасхалка"; eggBtn.className = "egg";
    eggBtn.onclick = function () { try { w.triggerEgg && w.triggerEgg(s, clock); } catch (e) { console.error(w.id, e); } };
    ctl.appendChild(eggBtn);
    (w.controls || []).forEach(function (c, i) {
      if (c.type === "button") {
        var b = document.createElement("button"); b.type = "button"; b.textContent = c.label;
        b.onclick = function () { try { c.on(s, clock); } catch (e) { console.error(w.id, e); } }; ctl.appendChild(b);
      } else if (c.type === "range") {
        var lab = document.createElement("label"); var id = "w" + w.id + "c" + i; lab.htmlFor = id;
        var span = document.createElement("span"); span.textContent = c.label;
        var r = document.createElement("input"); r.type = "range"; r.id = id; r.min = c.min; r.max = c.max; r.step = c.step || "any"; r.value = c.value;
        var out = document.createElement("output"); out.textContent = c.value;
        r.oninput = function () { out.textContent = (+r.value).toFixed(c.step && c.step >= 1 ? 0 : 1); try { c.on(s, +r.value, clock); } catch (e) { console.error(w.id, e); } };
        lab.appendChild(span); lab.appendChild(r); lab.appendChild(out); ctl.appendChild(lab);
      }
    });
    fig.appendChild(ctl);
    var cap = document.createElement("p"); cap.className = "wabout"; cap.textContent = w.about; fig.appendChild(cap);
    var egg = document.createElement("p"); egg.className = "wegg"; egg.innerHTML = "<b>Пасхалка.</b> "; egg.appendChild(document.createTextNode(w.egg)); fig.appendChild(egg);
    host.appendChild(fig);
    try { w.init && w.init(s); } catch (e) { console.error(w.id, e); }
    (w.controls || []).forEach(function (c) { if (c.type === "range") try { c.on(s, c.value, 0); } catch (e) {} });

    // pointer → tap or vertical swipe (horizontal movement is ignored, as on the home screen)
    var down = null;
    function pos(ev) { var r = cv.getBoundingClientRect(); return { x: (ev.clientX - r.left) * LW / r.width, y: (ev.clientY - r.top) * LH / r.height }; }
    cv.addEventListener("pointerdown", function (ev) { down = pos(ev); down.t = performance.now(); cv.setPointerCapture(ev.pointerId); ev.preventDefault(); });
    cv.addEventListener("pointerup", function (ev) {
      if (!down) return; var p = pos(ev), dx = p.x - down.x, dy = p.y - down.y;
      try {
        if (Math.abs(dy) > 18 && Math.abs(dy) > Math.abs(dx)) { w.swipe && w.swipe(s, down.x, down.y, dy, clock); }
        else if (Math.abs(dx) < 12 && Math.abs(dy) < 12) { w.tap && w.tap(s, down.x, down.y, clock); }
      } catch (e) { console.error(w.id, e); }
      down = null;
    });
    cv.addEventListener("keydown", function (ev) { if (ev.key === "Enter" || ev.key === " ") { ev.preventDefault(); w.tap && w.tap(s, LW / 2, LH / 2, clock); } });
    cards.push({ w: w, s: s, cv: cv, LW: LW, LH: LH, fig: fig, visible: true, hap: -1 });
  });

  var io = new IntersectionObserver(function (es) { es.forEach(function (e) { cards.forEach(function (c) { if (c.fig === e.target) c.visible = e.isIntersecting; }); }); });
  cards.forEach(function (c) { io.observe(c.fig); });

  var clock = 0, last = performance.now();
  function loop(now) {
    var dt = Math.min(0.05, (now - last) / 1000); last = now; clock += dt;
    cards.forEach(function (c) {
      if (!c.visible) return;
      var dpr = Math.min(2, window.devicePixelRatio || 1), cw = c.cv.clientWidth, ch = c.cv.clientHeight;
      if (c.cv.width !== Math.round(cw * dpr) || c.cv.height !== Math.round(ch * dpr)) { c.cv.width = Math.round(cw * dpr); c.cv.height = Math.round(ch * dpr); }
      var g = c.cv.getContext("2d");
      g.setTransform(1, 0, 0, 1, 0, 0);
      var k = c.cv.width / c.LW; g.setTransform(k, 0, 0, k, 0, 0);
      g.fillStyle = C.card; g.fillRect(0, 0, c.LW, c.LH);
      g.save();
      try { c.w.frame(c.s, g, clock, dt); } catch (e) { if (!c.err) { console.error(c.w.id, e); c.err = true; } }
      g.restore();
      if (performance.now() - _hapticAt < 120 && c.lastHap !== _hapticAt && c === active) { c.lastHap = _hapticAt; c.hap = clock; }
      if (clock - c.hap < 0.12) { g.fillStyle = C.red; g.beginPath(); g.arc(c.LW - 12, 12, 4, 0, Math.PI * 2); g.fill(); }
    });
    requestAnimationFrame(loop);
  }
  var active = null;
  cards.forEach(function (c) { c.fig.addEventListener("pointerdown", function () { active = c; }, true); c.fig.addEventListener("click", function () { active = c; }, true); });
  requestAnimationFrame(loop);
}

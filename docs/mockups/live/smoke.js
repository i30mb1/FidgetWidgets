// node smoke.js w/NN.js [more files] — runs each widget on a stub canvas for 10 s of simulated time.
const fs = require("fs"), path = require("path"), vm = require("vm");
function stubCtx() {
  const grad = { addColorStop() {} };
  return new Proxy({}, {
    get(t, k) {
      if (k in t) return t[k];
      if (k === "createLinearGradient" || k === "createRadialGradient" || k === "createConicGradient") return () => grad;
      if (k === "measureText") return () => ({ width: 10 });
      if (k === "getImageData") return () => { throw new Error("getImageData is not allowed per frame"); };
      if (k === "canvas") return { width: 540, height: 260 };
      return () => {};
    },
    set(t, k, v) { t[k] = v; return true; },
  });
}
const sandbox = {
  console, Math, performance: { now: () => Date.now() }, W: [],
  document: { createElement: (tag) => tag === "canvas" ? { width: 0, height: 0, getContext: () => stubCtx() } : {} },
  OffscreenCanvas: function (w, h) { this.width = w; this.height = h; this.getContext = () => stubCtx(); },
};
vm.createContext(sandbox);
vm.runInContext(fs.readFileSync(path.join(__dirname, "harness.js"), "utf8"), sandbox);
vm.runInContext("haptic = function(){ globalThis.__h = (globalThis.__h||0)+1 };", sandbox);
for (const f of process.argv.slice(2)) vm.runInContext(fs.readFileSync(f, "utf8"), sandbox, { filename: f });
let fail = false;
for (const w of sandbox.W) {
  try {
    for (const k of ["id", "title", "size", "about", "egg", "frame"]) if (!w[k]) throw new Error("missing " + k);
    const LW = w.size === "4x2" ? 540 : 260;
    const s = {}; w.init && w.init(s);
    (w.controls || []).forEach(c => c.type === "range" ? c.on(s, c.value, 0) : null);
    const g = stubCtx(); let t = 0;
    for (let i = 0; i < 600; i++) {
      t += 1 / 60; w.frame(s, g, t, 1 / 60);
      if (i % 37 === 0) w.tap && w.tap(s, Math.random() * LW, Math.random() * 260, t);
      if (i % 91 === 0) w.swipe && w.swipe(s, LW / 2, 130, 60, t);
      if (i === 200) w.triggerEgg && w.triggerEgg(s, t);
      if (i === 300) (w.controls || []).forEach(c => c.type === "button" ? c.on(s, t) : c.on(s, c.max, t));
      for (const v of Object.values(s)) if (typeof v === "number" && !isFinite(v)) throw new Error("state went NaN/Infinity at frame " + i);
    }
    console.log("OK", w.id, w.title);
  } catch (e) { fail = true; console.log("FAIL", w.id, e.stack); }
}
process.exit(fail ? 1 : 0);

import glob, os
d = os.path.dirname(os.path.abspath(__file__))
t = open(os.path.join(d, "template.html"), encoding="utf8").read()
h = open(os.path.join(d, "harness.js"), encoding="utf8").read()
ws = ""
for f in sorted(glob.glob(os.path.join(d, "w", "*.js"))):
    src = open(f, encoding="utf8").read().replace("</script", "<\\/script")
    ws += "<script>\n// " + os.path.basename(f) + "\ntry {\n" + src + "\n} catch (e) { console.error('" + os.path.basename(f) + "', e); }\n</script>\n"
out = t.replace("/*HARNESS*/", h).replace("/*WIDGETS*/", ws)
open(os.path.join(d, "index.html"), "w", encoding="utf8").write(out)
print("built", len(out), "bytes")

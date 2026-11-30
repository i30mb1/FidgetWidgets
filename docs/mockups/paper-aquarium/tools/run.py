"""Serve the paper-island folder, open one URL in headless Edge and save whatever the page POSTs.

  python tools/run.py "job=shots"            -> the page renders and POSTs PNGs (see scene.js, section "jobs")
  python tools/run.py "job=export" --timeout 600

Stdlib only. The page reports with POST /save?name=<path under the project> (body: a data: URL or raw bytes),
POST /log (text) and POST /done. Edge runs with its own throwaway profile and is closed when the page says done.
"""
import argparse, base64, http.server, os, shutil, socketserver, subprocess, sys, tempfile, threading, time, urllib.parse

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
EDGE = r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe'
done = threading.Event()
saved = []


class Handler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *a, **k):
        super().__init__(*a, directory=ROOT, **k)

    def log_message(self, *a):
        pass

    def end_headers(self):
        self.send_header('Cache-Control', 'no-store')
        super().end_headers()

    def do_POST(self):
        u = urllib.parse.urlparse(self.path)
        q = urllib.parse.parse_qs(u.query)
        body = self.rfile.read(int(self.headers.get('Content-Length', 0)))
        if u.path == '/log':
            print('[page]', body.decode('utf-8', 'replace'), flush=True)
        elif u.path == '/done':
            done.set()
        elif u.path == '/save':
            name = q['name'][0].replace('\\', '/')
            dst = os.path.abspath(os.path.join(ROOT, name))
            if not dst.startswith(ROOT + os.sep):
                self.send_response(403); self.end_headers(); return
            if body[:5] == b'data:':
                body = base64.b64decode(body.split(b',', 1)[1])
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            with open(dst, 'wb') as f:
                f.write(body)
            saved.append(name)
        self.send_response(200)
        self.send_header('Content-Length', '0')
        self.end_headers()


class Server(socketserver.ThreadingMixIn, http.server.HTTPServer):
    daemon_threads = True


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('query', nargs='?', default='job=shots')
    ap.add_argument('--timeout', type=float, default=240)
    ap.add_argument('--size', default='1560,780')
    ap.add_argument('--swiftshader', action='store_true')
    a = ap.parse_args()
    srv = Server(('127.0.0.1', 0), Handler)
    port = srv.server_address[1]
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    prof = tempfile.mkdtemp(prefix='paper-aquarium-edge-')
    url = f'http://127.0.0.1:{port}/index.html?{a.query}'
    cmd = [EDGE, '--headless=new', f'--user-data-dir={prof}', f'--window-size={a.size}', '--no-first-run', '--disable-extensions',
           '--ignore-gpu-blocklist', '--enable-gpu', '--hide-scrollbars', '--remote-debugging-port=0', '--disable-background-timer-throttling',
           '--disable-renderer-backgrounding', '--disable-backgrounding-occluded-windows']
    if a.swiftshader:
        cmd += ['--use-angle=swiftshader', '--enable-unsafe-swiftshader']
    cmd.append(url)
    t0 = time.time()
    p = subprocess.Popen(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    ok = done.wait(a.timeout)
    p.terminate()
    try:
        p.wait(10)
    except Exception:
        p.kill()
    subprocess.run(['taskkill', '/F', '/T', '/PID', str(p.pid)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(0.5)
    shutil.rmtree(prof, ignore_errors=True)
    print(f'{"done" if ok else "TIMEOUT"} in {time.time() - t0:.1f} s, {len(saved)} files saved', flush=True)
    sys.exit(0 if ok else 2)


if __name__ == '__main__':
    main()

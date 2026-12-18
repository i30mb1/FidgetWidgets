# serves the render page and stores the frames it posts back; stops after /done
import http.server,sys,os,threading
root=os.path.abspath(sys.argv[1]); out=os.path.join(root,'render','out')
class H(http.server.SimpleHTTPRequestHandler):
    def __init__(s,*a,**k): super().__init__(*a,directory=root,**k)
    def log_message(s,*a): pass
    def do_POST(s):
        b=s.rfile.read(int(s.headers['Content-Length'])); n=os.path.basename(s.path)
        s.send_response(200); s.end_headers()
        if n=='log': print(b.decode('utf-8','replace'),flush=True)
        elif n=='done': threading.Thread(target=s.server.shutdown).start()
        else: open(os.path.join(out,n),'wb').write(b)
http.server.ThreadingHTTPServer(('127.0.0.1',int(sys.argv[2])),H).serve_forever()

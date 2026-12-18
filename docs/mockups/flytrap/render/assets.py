# The app's sprites (assets/trap): 14 steps of closing, each cut to what is in it; their places in boxes.txt (units of a 200 x 200 card).
#   python render/make.py && python render/final.py && python render/assets.py jobs
#   for j in aa ab; do bash render/go.sh job_$j.json 110; done; (j and f as for the mock-up)
#   python render/assets.py pack
import json,sys,glob
N,S=14,440
if sys.argv[1]=='jobs':
    for p in 'ab':
        j=json.load(open(f'render/job_{p}.json')); u=j['frames'][0]['u']
        j['size']=S; j['frames']=[dict(name=f'{p}{p}{i:02d}',u={**u,'uC':i/(N-1)}) for i in range(N)]
        json.dump(j,open(f'render/job_a{p}.json','w'))
    sys.exit()
from PIL import Image,ImageFilter
import numpy as np,os
out='../../../app/src/main/assets/trap'; os.makedirs(out,exist_ok=True); boxes=[]; mem=0
def cut(im,name,full,q=84,m=1):
    global mem
    a=np.asarray(im)[...,3]>6; ys=np.where(a.any(1))[0]; xs=np.where(a.any(0))[0]
    x0,y0,x1,y1=max(xs[0]-m,0),max(ys[0]-m,0),min(xs[-1]+1+m,im.width),min(ys[-1]+1+m,im.height)
    c=im.crop((x0,y0,x1,y1)); c.save(f'{out}/{name}.webp',quality=q,method=6); k=full/im.width; mem+=c.width*c.height*4
    boxes.append(f'{name} {x0*k:.2f} {y0*k:.2f} {(x1-x0)*k:.2f} {(y1-y0)*k:.2f}')
for p,n in(('aa','trap'),('bb','near')):
    for i in range(N): cut(Image.open(f'render/out/{p}{i:02d}.png').convert('RGBA'),f'{n}_{i}',200)
cut(Image.open('render/out/j_in.png').convert('RGBA').resize((480,480),Image.LANCZOS),'jaw',224)
fl=Image.open('page/fly.webp').convert('RGBA')
for k in range(3): cut(fl.crop((k*512,0,k*512+256,256)).resize((212,212),Image.LANCZOS),f'fly_{k}',86)
s=fl.crop((0,0,256,256)).resize((56,56),Image.LANCZOS); s.save(out+'/mark.webp',quality=88)
g=np.asarray(s).astype(float); l=g[...,:3].mean(2,keepdims=True); d=np.dstack([np.repeat(l*.6+90,3,2).clip(0,255),g[...,3:]*.3]).astype('uint8'); Image.fromarray(d).save(out+'/none.webp',quality=88)
y,x=np.mgrid[0:96,0:96]; r=np.hypot(x-47.5,y-47.5)/48; a=(1-r).clip(0,1)**1.3*.36*255
Image.fromarray(np.dstack([np.full_like(a,72),np.full_like(a,96),np.full_like(a,30),a]).astype('uint8')).save(out+'/glow.webp',quality=90)
open(out+'/boxes.txt','w',newline='\n').write('\n'.join(boxes)+'\n')
print('decoded MB',round(mem/1e6,1),'files KB',sum(os.path.getsize(f) for f in glob.glob(out+'/*'))//1024)
Image.new('RGBA',(8,8),(16,2,5,255)).save(out+'/dark.webp',lossless=True)
# the stem goes on past the picture's edge (a card wider than tall, a plant thrown about): its first column, carried on along its own slope
a=np.asarray(Image.open('render/out/aa00.png').convert('RGBA')).astype(float); mid=lambda x:(a[:,x,3]*np.arange(S)).sum()/a[:,x,3].sum()
slope=(mid(22)-mid(2))/20; L,c=180,mid(2); top=int(c-20); H=int(40+abs(slope)*L); e=np.zeros((H,L,4))
for x in range(L):
    yy=np.arange(H)+top+slope*(L-1-x)
    for k in range(4): e[:,x,k]=np.interp(yy,np.arange(S),a[:,2,k],0,0)
Image.fromarray(e.astype('uint8')).save(out+'/stem.webp',quality=90)
k=200/S; open(out+'/boxes.txt','a',newline='\n').write(f'stem {-(L-2)*k:.2f} {top*k:.2f} {L*k:.2f} {H*k:.2f}\n'); print('stem slope',round(slope,2))

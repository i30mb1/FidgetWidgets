# The app's pictures (assets/brulee) and their places in boxes.txt. After make.py and go.sh job.json, pack.py:
#   bash render/go.sh x 30 render/sprites.html && python render/assets.py
# Units: the mock-up's card, 200 x 200. The bowl's picture is 190 units wide, 768 px in render/out.
from PIL import Image,ImageFilter
import numpy as np,os,glob,math
out='../../../app/src/main/assets/brulee'; os.makedirs(out,exist_ok=True)
for f in glob.glob(out+'/*'): os.remove(f)
boxes=[]; mem=0
SIZE,K,MID,FLAT,UP=190,190/2.85,102,.913,.126; PX=768/SIZE; SY0=MID-UP*K; D=2.4   # D: pixels a unit in the app
sx=lambda x:100+x*K; sy=lambda z:SY0+z*FLAT*K
o=lambda n:Image.open(f'render/out/{n}.png').convert('RGBA')
def save(im,name,box=None,q=80):
    global mem; im.save(f'{out}/{name}.webp',quality=q,method=6); mem+=im.width*im.height*4
    if box: boxes.append(name+' '+' '.join(f'{v:.2f}' for v in box))
def region(im,x0,y0,x1,y1):  # units of the card -> a crop of a bowl picture
    P=200; q=Image.new('RGBA',(im.width+2*P,im.height+2*P)); q.paste(im,(P,P)); f=lambda u,m:(u-m+SIZE/2)*PX+P
    return q.resize((round((x1-x0)*D),round((y1-y0)*D)),Image.LANCZOS,box=(f(x0,100),f(y0,MID),f(x1,100),f(y1,MID)))
# ---- the food: what the bowl's opening shows. Everything round it is the frame's
FX,FY,FM=79.5,72.5,95.5; BOX=(100-FX,FM-FY,100+FX,FM+FY)
def oval(w,h,r,soft): yy,xx=np.mgrid[0:h,0:w]; d=np.hypot((xx+.5-w/2)/(D*77),(yy+.5-h/2)/(D*69.5)); return np.clip((r-d)/soft+.5,0,1)   # 1: the opening's edge
def food(n,grow=True):   # grow: carried on a little under the rim
    i=region(o(n),*BOX)
    if not grow: return i
    a=np.asarray(i).astype(float); own=np.asarray(region(o('rim'),*BOX))[...,3]<8; own&=a[...,3]>200
    f=np.asarray(Image.fromarray(np.dstack([a[...,:3]*own[...,None],own*255.]).astype('uint8')).filter(ImageFilter.GaussianBlur(5))).astype(float); f=f[...,:3]/np.maximum(f[...,3:]/255,.004)
    return Image.fromarray(np.dstack([np.where(own[...,None],a[...,:3],f.clip(0,255)),np.full(own.shape,255.)]).astype('uint8'))
def alpha(im,a): b=np.asarray(im).copy(); b[...,3]=(np.asarray(a)*255).astype('uint8'); return Image.fromarray(b)
wh=(BOX[0],BOX[1],BOX[2]-BOX[0],BOX[3]-BOX[1])
for n in('crust','crust2','burnt','bite1','bite2','bite3'): i=food(n,n!='bite3'); save(alpha(i,oval(*i.size,1.03,.015)),n,wh)
cream=food('cream'); m=oval(*cream.size,1.015,.03); save(alpha(cream,m),'cream',wh)
# sugar: the cream gone white under grains, each with its own shade below
rg=np.random.default_rng(5); a=np.asarray(cream).astype(float); a[...,:3]=a[...,:3]*.42+np.array([253,249,240])*.58
for _ in range(2600):
    x,y=rg.integers(2,cream.width-3),rg.integers(2,cream.height-3); v=rg.choice([255,255,236]); a[y+1,x:x+2,:3]=a[y+1,x:x+2,:3]*.45+np.array([196,172,120])*.55; a[y,x:x+2,:3]=v
save(alpha(Image.fromarray(a.clip(0,255).astype('uint8')),m),'sugar',wh)
# ---- the frame: the card's glow, the bowl and its shadow, with a hole for the food; it hides whatever reaches past the rim
F=(-20,-20,220,220); N=round(240*2.3); yy,xx=np.mgrid[0:N,0:N]; ux=xx/N*240-20; uy=yy/N*240-20
bg=np.ones((N,N,3))*np.array([20,20,22.]); g=np.clip(1-np.hypot(ux-100,uy-100)/112,0,1)**1.5*.36; bg=bg*(1-g[...,None])+np.array([150,80,20])*g[...,None]
s=np.clip(1-np.hypot((ux-100)/104,(uy-MID-60)/44),0,1)**1.1*.85; bg*=1-s[...,None]
f=lambda u,mm:(u-mm+SIZE/2)*PX
def full(n):
    im=Image.new('RGBA',(round(240*PX),)*2); im.paste(o(n),(round((100-SIZE/2+20)*PX),round((MID-SIZE/2+20)*PX))); return np.asarray(im.resize((N,N),Image.LANCZOS)).astype(float)/255
bowl,rim=full('crust'),full('rim'); ins=Image.fromarray((bowl[...,3]>.96).astype('uint8')*255); ins=np.asarray(ins.filter(ImageFilter.MinFilter(3)))>0
ra=rim[...,3]; hard=rim[...,:3]
wide=np.asarray(Image.fromarray((np.dstack([hard*(ra>.96)[...,None],ra>.96])*255).astype('uint8')).filter(ImageFilter.GaussianBlur(1.6))).astype(float)/255; fill=wide[...,:3]/np.maximum(wide[...,3:],.02)
col=np.where((ra>.96)[...,None],hard,fill)
c=np.where(ins[...,None],col*255,bg*(1-bowl[...,3:])+bowl[...,:3]*255*bowl[...,3:]); al=np.where(ins,ra,1.)
edge=np.clip((122-np.maximum(abs(ux-100),abs(uy-100)))/10,0,1); al=al*edge
save(Image.fromarray(np.dstack([c.clip(0,255),al*255]).astype('uint8')),'frame',(-20,-20,240,240),88)
# ---- the blows, seen from straight above: 2 units of the bowl across
def cut(im,name,w,cx=.5,cy=.5,q=82):   # w: units across; the place is told from the middle
    a=np.asarray(im)[...,3]>5; ys=np.where(a.any(1))[0]; xs=np.where(a.any(0))[0]; x0,y0,x1,y1=xs[0],ys[0],xs[-1]+1,ys[-1]+1; k=w/im.width
    save(im.crop((x0,y0,x1,y1)),name,(x0*k-w*cx,y0*k-w*cy*im.height/im.width,(x1-x0)*k,(y1-y0)*k),q)
for k in range(3): cut(o(f'blow{k}').resize((300,300),Image.LANCZOS),f'blow{k}',2*K)
CELL=[.667,.816,.915,.877,.972,.9,.862,.953,.892,.846,1.003,.751]
for s,n in(('shards','shard'),('shards_burnt','ash')):
    im=Image.open(f'page/{s}.webp').convert('RGBA')
    for i in range(12): cut(im.crop((150*i,0,150*i+150,150)),f'{n}_{i}',CELL[i]*K)
# ---- soft patches of crust, each shown when the flame has passed it
rnd=lambda n:(lambda s:s-math.floor(s))(math.sin(n*127.1+11.7)*43758.5453)
flame=lambda b:(22+156*min(1,max(0,(b-.06)/.8)),sy(.05)+math.sin(b*34)*52); n=0; R=42
for i in range(6):
    for j in range(5):
        x=33+i*27+(j%2)*9-6+rnd(i*9+j)*6; y=SY0-56+j*28+rnd(i*5+j+40)*7-3
        if math.hypot((x-100)/K,(y-SY0)/K/FLAT)>1.12: continue
        d,w=min((math.hypot(flame(b)[0]-x,flame(b)[1]-y),b) for b in np.arange(.05,.9,.005))
        for skin in('crust','crust2'):
            im=region(o(skin),x-R,y-R,x+R,y+R).resize((104,104),Image.LANCZOS); yy,xx=np.mgrid[0:104,0:104]; e=1-np.clip((np.hypot(xx-51.5,yy-51.5)/52-.28)/.7,0,1); e=e*e*(3-2*e)
            save(alpha(im,e*(np.asarray(im)[...,3]/255)),f'{"p" if skin=="crust" else "q"}_{n}',(x-R,y-R,2*R,2*R) if skin=='crust' else None,72)
        boxes.append(f'when_{n} {w+d*.0006:.3f} 0 0 0'); n+=1
print('patches',n)
# ---- the cream in front of the one who sits in it
gx,gy=sx(-.42),sy(.18); L=(gx-32,gy-2,gx+32,gy+52); im=region(o('cream'),*L); yy,xx=np.mgrid[0:im.height,0:im.width]; ux=xx/D+L[0]-gx; uy=yy/D+L[1]-gy
arc=3+9*np.sqrt(np.clip(1-(ux/27)**2,0,1)); a=np.clip((uy-arc)/1.2+.5,0,1)*np.clip((29-abs(ux))/4,0,1)*np.clip((50-uy)/6,0,1); save(alpha(im,a*(np.asarray(im)[...,3]/255)),'lip',(L[0],L[1],64,54),88)
# ---- the spoon and what the mock-up draws on the fly
sp=Image.open('page/spoon.webp').convert('RGBA'); save(sp,'spoon',(-87,-58,722,115),84)
p=Image.new('RGBA',(sp.width+60,sp.height+60)); p.paste(sp,(30,30)); a=np.asarray(p.filter(ImageFilter.GaussianBlur(9)))[...,3]*.3; save(Image.fromarray(np.dstack([np.zeros(a.shape+(3,)),a]).astype('uint8')).resize((p.width//4,p.height//4)),'shadow',(-117,-88,p.width,p.height))
t=lambda n:Image.open(f'render/out/s_{n}.png').convert('RGBA')
save(t('lump'),'lump',(-80,-66,152,108),88); save(t('torch'),'torch',(-4,-13,230,26),86); save(t('jet'),'jet',(-50,-10,53,20),86); save(t('mouth'),'mouth',(-1.2,-1.2,2.4,2.4),86); save(t('mouthfire'),'mouthfire',(-.8,-.8,1.6,1.6),86)
for n in('hot','ember','smoke'): save(t(n),n,q=86)
save(t('soot'),'soot',(-60,-60,320,320),86)
fi=Image.open('page/fire.webp').convert('RGBA')
for i in range(3): save(fi.crop((180*i,0,180*i+180,260)).resize((144,208),Image.LANCZOS),f'fire_{i}',None,80)
Image.new('RGBA',(8,8),(74,14,0,255)).save(out+'/red.webp',lossless=True)
open(out+'/boxes.txt','w',newline='\n').write('\n'.join(boxes)+'\n'); import shutil; shutil.copy('gs/LICENSE',out+'/LICENSE.txt')
print('decoded MB',round(mem/1e6,1),'files KB',sum(os.path.getsize(f) for f in glob.glob(out+'/*'))//1024)

# render/out -> page/*.webp
from PIL import Image,ImageDraw,ImageFilter
import numpy as np,math,random
o=lambda n:Image.open(f'render/out/{n}.png').convert('RGBA')
def save(i,n,q=86): i.save(f'page/{n}.webp',quality=q,method=6); print(n,i.size,end='  ')
for n in ('crust','crust2','burnt','cream','bite1','bite2','bite3','rim'): save(o(n).resize((600,600),Image.LANCZOS),n)
for k in range(3): save(o(f'blow{k}').resize((420,420),Image.LANCZOS),f'blow{k}')
sp=o('spoon'); bb=sp.getbbox(); print('spoon box',bb); save(sp.crop(bb),'spoon')
# shards: the crust seen from above cut into pieces, with a thick amber edge; ten of them in a row, 150 px each
random.seed(4); S=768; k=S/2.85; c=S/2
pts=[(0,0)]+[(math.cos(a)*r,math.sin(a)*r) for a,r in [(i*math.tau/4+.4,.48) for i in range(4)]+[(i*math.tau/7+.1,.95) for i in range(7)]]
yy,xx=np.mgrid[0:S,0:S]; X=(xx-c)/k; Y=(yy-c)/k
wob=.05*np.sin(X*9+Y*5)+.04*np.sin(Y*13-X*4)
d=np.array([np.hypot(X+wob-p[0],Y-wob-p[1]) for p in pts]); own=d.argmin(0); inside=np.hypot(X,Y)<1.06
info=[]
for src,name in (('top','shards'),('topburnt','shards_burnt')):
    a=np.asarray(o(src)); sheet=Image.new('RGBA',(150*len(pts),150))
    for i in range(len(pts)):
        m=((own==i)&inside); ys,xs=np.where(m); x0,x1,y0,y1=xs.min(),xs.max(),ys.min(),ys.max()
        mk=Image.fromarray((m*255).astype('uint8')).filter(ImageFilter.GaussianBlur(1.1)); e=Image.fromarray((m*255).astype('uint8')).filter(ImageFilter.MinFilter(9)).filter(ImageFilter.GaussianBlur(2))
        im=a.astype(float).copy(); t=np.asarray(e)[...,None]/255.; im[...,:3]=im[...,:3]*t+np.array([232,140,40])*(1-t)*(1 if src=='top' else .35); im[...,3]=np.asarray(mk)
        q=Image.fromarray(im.clip(0,255).astype('uint8')).crop((x0-2,y0-2,x1+3,y1+3)); f=146/max(q.size) if max(q.size)>146 else 1; q=q.resize((int(q.width*f),int(q.height*f)),Image.LANCZOS)
        sheet.alpha_composite(q,(150*i+75-q.width//2,75-q.height//2))
        if src=='top': info.append([round(((x0+x1)/2-c)/k,3),round(((y0+y1)/2-c)/k,3),round(150/f/k,3)])
    save(sheet,name)
print('\nSHARDS',info)
# tongues of fire: a drop bent by noise, coloured by how hot it is
def noise(h,w,f,seed):
    g=np.random.default_rng(seed); s=np.zeros((h,w)); a=1
    for _ in range(4):
        n=Image.fromarray((g.random((int(f*h/w)+2,int(f)+2))*255).astype('uint8')).resize((w,h),Image.BICUBIC); s+=a*(np.asarray(n)/255.-.5); a*=.55; f*=2
    return s
W,H=180,260; sh=Image.new('RGBA',(W*3,H))
for i in range(3):
    y,x=np.mgrid[0:H,0:W]; v=1-y/H; u=(x-W/2)/(W/2)+noise(H,W,4,i*7+1)*(.25+v)*.75
    wid=.62*np.sqrt(np.clip(v*6,0,1))*np.clip(1-v,0,1)**.75+1e-3; heat=np.clip(1-np.abs(u)/wid,0,1)**.8*np.clip((1-v)*1.5+.25,0,1)*np.clip(v*9,0,1); heat=np.clip(heat*(1+.8*noise(H,W,6,i*9+3)),0,1)
    ramp=np.array([[120,10,0],[235,60,0],[255,140,10],[255,214,80],[255,250,215]]); p=heat*3.999; j=p.astype(int).clip(0,3); rgb=ramp[j]+(ramp[j+1]-ramp[j])*(p-j)[...,None]
    sh.paste(Image.fromarray(np.dstack([rgb,np.clip(heat*2.6,0,1)*255]).astype('uint8')),(W*i,0))
save(sh,'fire')

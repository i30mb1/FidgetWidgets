# render/out -> the app's assets/nixie: each lamp 133 x 177 units at 2 px a unit (the lamp is 106 wide, the rest is room for its light)
from PIL import Image
import numpy as np,os,shutil
out='../../../app/src/main/assets/nixie'; os.makedirs(out,exist_ok=True); size=0
def put(i,n):
    global size
    i.save(f'{out}/{n}.webp',quality=86,method=6); size+=i.width*i.height*4
for n in ['off']+[f'd{k}' for k in range(10)]:
    put(Image.open(f'render/out/{n}.png').convert('RGBA').crop((95,0,673,768)).resize((266,354),Image.LANCZOS),n)
y,x=np.mgrid[0:354,0:142]+.5
def colon(lit):
    c=np.zeros((354,142,4))
    for cy in (132,214):
        r=np.hypot(x-71,y-cy); core=np.clip(11.5-r,0,1)
        if lit:
            glow=np.exp(-(np.maximum(r-8,0)/13)**1.2)*.75; a=np.maximum(core,glow)
            rgb=np.where((r<11.5)[...,None],np.array([255,196,74])*(1-.12*(r/11.5)[...,None]),np.array([255,74,14]))
        else:
            a=core*.8; rgb=np.ones((354,142,3))*np.array([58,44,40])
            rgb=rgb+np.exp(-(np.hypot(x-67,y-cy+4)/3.2)**2)[...,None]*110
        c[...,:3]=np.where((a>c[...,3]/255)[...,None],rgb,c[...,:3]); c[...,3]=np.maximum(c[...,3],a*255)
    return Image.fromarray(c.clip(0,255).astype('uint8'))
put(colon(0),'colon_off'); put(colon(1),'colon_on'); shutil.copy('gs/LICENSE',out+'/LICENSE.txt')
print('decoded MB',size/1e6,'files KB',sum(os.path.getsize(out+'/'+f) for f in os.listdir(out))//1024)

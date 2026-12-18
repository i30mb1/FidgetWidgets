from PIL import Image
import numpy as np,glob,os
def atlas(p,out):
    fs=sorted(glob.glob(f'render/out/{p}[0-9][0-9].png')); s=448; o=Image.new('RGBA',(6*s,4*s),(0,0,0,0))
    for i,f in enumerate(fs): o.paste(Image.open(f).convert('RGBA'),(i%6*s,i//6*s))
    o.save(out,quality=84,method=4)
atlas('a','page/trap.webp'); atlas('b','page/near.webp')
fl=Image.new('RGBA',(6*256,256))
for k in range(6):
    b=np.asarray(Image.open(f'render/out/f{k}_b.png').convert('RGB'))/255.; w=np.asarray(Image.open(f'render/out/f{k}_w.png').convert('RGB'))/255.
    W=w[2,2]; a=np.clip(1-((w-b)/W).mean(2),0,1); c=np.where(a[...,None]>.01,b/np.maximum(a[...,None],.01),0)
    fl.paste(Image.fromarray((np.dstack([np.clip(c*1.15,0,1),a])*255).astype('uint8')),(k*256,0))
fl.save('page/fly.webp',quality=86)
for n in('in','out'): Image.open(f'render/out/j_{n}.png').save(f'page/jaw_{n}.webp',quality=86)
o=Image.new('RGB',(1700,900),(20,20,22))
def put(im,x,y,s):
    im=im.convert('RGBA').resize(s); o.paste(im,(x,y),im)
put(Image.open('page/trap.webp'),0,0,(1000,666)); put(Image.open('page/fly.webp'),0,680,(1200,200))
put(Image.open('page/jaw_in.webp'),1010,0,(340,340)); put(Image.open('page/jaw_out.webp'),1355,0,(340,340)); put(Image.open('page/near.webp'),1010,350,(680,453))
o.save('render/sheet.png')
for n in('spinner','bubble','bottle','useless','sick'):
    im=Image.open(f'D:/AndroidProject/essential_widgets/app/src/main/res/drawable-nodpi/preview_{n}widget.webp'); print(n,im.size)

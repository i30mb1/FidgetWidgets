# puts the app's pictures together the way the widget does, to look at: render/out/c.png
from PIL import Image
A='../../../app/src/main/assets/brulee/'; B={l.split()[0]:[float(v) for v in l.split()[1:]] for l in open(A+'boxes.txt')}
S=3; o=Image.new('RGB',(200*S*3,200*S*2),(20,20,22))
def put(c,n,dx=0,dy=0,b=None):
    b=b or B[n]; i=Image.open(A+n+'.webp').convert('RGBA').resize((round(b[2]*S),round(b[3]*S)),Image.LANCZOS); c.paste(i,(round((b[0]+dx)*S),round((b[1]+dy)*S)),i)
for k,l in enumerate([['crust','frame'],['bite3','frame'],['sugar']+['q_%d'%i for i in range(0,14)]+['frame'],['cream','lip','frame'],['burnt','frame','soot'],[]]):
    c=Image.new('RGB',(200*S,200*S),(20,20,22))
    for n in l: put(c,n,b=B['p'+n[1:]] if n[:2]=='q_' else None)
    if not l:
        put(c,'torch',30,30); put(c,'jet',60,70); put(c,'shard_3',60,110); put(c,'blow1',140,120)
        for n,x in(('mouth',0),('mouthfire',0),('hot',70),('fire_0',130)): i=Image.open(A+n+'.webp').convert('RGBA'); c.paste(i,(x*S+20,420 if n!='mouthfire' else 460),i)
    o.paste(c,(k%3*200*S,k//3*200*S))
o.save('render/out/c.png')

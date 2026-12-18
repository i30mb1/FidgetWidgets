import json,math
N=22; eye=[-1.15,1.3,.28]; tgt=[-.007,.27,.016]; F=1.3
v=dict(uEye=eye,uTarget=tgt,uFrame=F,uHair=0,uLayer=0,uGape=0,uExp=.82)
cs=[i/(N-1) for i in range(N)]
json.dump(dict(shader='trap.glsl',size=448,frames=[dict(name=f'a{i:02d}',u={**v,'uC':c}) for i,c in enumerate(cs)]),open('render/job_a.json','w'))
J=dict(uEye=[-1,.3,0],uTarget=[0,.33,0],uFrame=.92,uHair=0,uGape=0,uExp=.82)
json.dump(dict(shader='trap.glsl',size=448,frames=[dict(name=f'b{i:02d}',u={**v,'uC':c,'uLayer':1}) for i,c in enumerate(cs)]),open('render/job_b.json','w'))
json.dump(dict(shader='trap.glsl',size=640,frames=[dict(name='j_in',u={**J,'uC':.75,'uLayer':2}),dict(name='j_out',u={**J,'uC':1,'uLayer':1})]),open('render/job_j.json','w'))
s=open('render/fly.glsl',encoding='utf-8').read().replace('px=.62/','px=.94/').replace('uv=screen(o)+','uv=screen(o)+vec2(-.03,.03)+')
open('render/fly2.glsl','w',encoding='utf-8').write(s)
json.dump(dict(shader='fly2.glsl',size=256,frames=[dict(name=f'f{k}_{n}',u=dict(uBack=b,uTime=.1+k*.0834,uOpen=1)) for k in range(6) for n,b in(('b',0),('w',.5))]),open('render/job_f.json','w'))
# where points of the far lobe and of the gap land on the card (0..1), for every step of closing
def norm(a): l=math.sqrt(sum(x*x for x in a)); return [x/l for x in a]
def cross(a,b): return [a[1]*b[2]-a[2]*b[1],a[2]*b[0]-a[0]*b[2],a[0]*b[1]-a[1]*b[0]]
def ss(a,b,x): x=min(1,max(0,(x-a)/(b-a))); return x*x*(3-2*x)
e=norm(eye); r=norm(cross([0,1,0],e)); u_=cross(e,r); dot=lambda a,b:sum(x*y for x,y in zip(a,b))
def lobe(side,c,u,z,h):
    an=.96+(.122-.96)*c; bk=-.32+1.32*ss(.1,.83,c); zn=z/.54; w=.428*(1+.07*zn); x=min(1,u/w)
    n=-.274*bk*x*max(0,1-zn*zn-x*x)+h
    q=[u*math.sin(an)-n*math.cos(an),u*math.cos(an)+n*math.sin(an)-.05*(1-zn*zn)]
    p=[side*q[0]-tgt[0],q[1]-tgt[1],z-tgt[2]]; return [round(.5+dot(p,r)/F,4),round(.5-dot(p,u_)/F,4)]
out=dict(seat=[lobe(1,c,.25,.02,.03) for c in cs],left=[lobe(1,c,.22,-.2,.03) for c in cs],right=[lobe(1,c,.22,.22,.03) for c in cs],
 gap=[[round((a+b)/2,4) for a,b in zip(lobe(1,c,.42,.0,0),lobe(-1,c,.42,.0,0))] for c in cs])
json.dump(out,open('render/path.json','w')); print(out['seat'][0],out['seat'][-1],out['gap'][-1],out['left'][0],out['right'][0])

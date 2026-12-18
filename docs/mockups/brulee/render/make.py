# Creme brulee for the cracks widget: the bowl (crust / cream / bites / empty), blows on the crust seen from straight above, a spoon.
# From this folder: mkdir -p render/out && python render/make.py && bash render/go.sh job.json 60 && python render/pack.py
import json
t=open('gs/brulee.glsl',encoding='utf-8').read()
def r(a,b,n=1):
    global t
    assert t.count(a)==n,(t.count(a),a); t=t.replace(a,b)
r('uniform int uLightMode;\nuniform int uCamMode;','uniform float uW,uCrust,uFill,uBite,uBlow,uTilt,uFrame,uSeed,uSpoon,uBurn,uRim;uniform vec2 uJit,uTurn;const int uLightMode=0,uCamMode=0;')
r('const vec2 IMPACT_CENTER = vec2(0.09, 0.18);','const vec2 IMPACT_CENTER = vec2(0.);')
# a blow: turned and bent differently by its seed; without it the crust is whole; uCrust 0: no crust at all
r('float fracture(vec2 x,out float sink){\n vec2 p=x-IMPACT_CENTER;','float fracture(vec2 x,out float sink){\n if(uCrust<.5){sink=0.;return -1.;}\n if(uBlow<.5){sink=0.;return 1.;}\n vec2 p=mat2(uTurn.x,-uTurn.y,uTurn.y,uTurn.x)*x;')
r('vnoise2(x*7.),vnoise2(x*6.+41.)','vnoise2(x*7.+uSeed),vnoise2(x*6.+41.+uSeed)')
# the cream's height: uFill 1 full .. 0 nearly nothing; bites dug into it
r(' float cream=p.y-mix(base,soft,smoothstep(.002,.043,-seam))-.009*smoothstep(.0,.067,-seam);',''' float cream=p.y-mix(base,soft,smoothstep(.002,.043,-seam))-.009*smoothstep(.0,.067,-seam);
 if(uCrust<.5){
  cream=p.y-(.782+.007*(vnoise2(p.xz*9.)-.5)+.02*smoothstep(1.02,1.14,r));
  if(uBite>.5){vec3 q=(p-vec3(-.42,.86,.18))*vec3(1.,1.5,1.25);cream=smax(cream,.47-length(q)-.012*vnoise2(p.xz*24.),.05);}
  if(uBite>1.5){vec3 q=(p-vec3(.36,.84,-.3))*vec3(1.05,1.45,1.2);cream=smax(cream,.5-length(q)-.012*vnoise2(p.xz*21.),.05);}
  if(uBite>2.5){cream=p.y-.03-.34*sq(vnoise2(p.xz*2.6+3.))*(.35+.65*smoothstep(.2,1.,r));}
 }''')
r(' float bound=max(max(r-1.14,p.y-.854),.39-p.y);',' float wall=r-mix(1.02,1.14,smoothstep(.1,.9,p.y/RAMEKIN_H));float bound=max(max(wall,p.y-.854),.1-p.y);')
r('max(max(.39-p.y,r-1.14)','max(max(.1-p.y,wall)')
r('vec3(1.,.82,.47)','vec3(1.,.74,.35)'); r('+.095*windowLight(reflect(-V,N),p,.23)','+.04*windowLight(reflect(-V,N),p,.23)')
r('float heat=clamp(1.02*large','float heat=clamp(uBurn+1.02*large')
r('float large=fbm2(x*3.8+5.);','float large=fbm2(x*3.8+5.+uSeed);')
# the spoon: a bowl and a handle, steel
r('vec2 scene(vec3 p){\n float d=sdRamekin(p);','''float spoon(vec3 p){
 // lies along x: the bowl at the origin, the handle goes to +x and up a little
 float L=clamp(p.x,0.,3.1);
 vec3 q=p; float lift=.20*smoothstep(.3,1.,p.x)+.05*p.x*step(0.,p.x);
 q.y-=lift;
 float e=length(q/vec3(.44,.21,.30));
 float outer=(e-1.)*.21, inner=(length((q-vec3(0.,.035,0.))/vec3(.42,.20,.28))-1.)*.2;
 float b=max(max(outer,-inner),q.y-.0);
 float wd=mix(.052,.105,smoothstep(1.2,3.1,p.x));
 vec3 h=abs(vec3(p.x-1.75,q.y+.005,p.z))-vec3(1.4,.016,wd-.02);
 float hd=length(max(h,0.))+min(max(h.x,max(h.y,h.z)),0.)-.02;
 return smin(b,hd,.06)*.6;
}
vec2 scene(vec3 p){
 if(uSpoon>.5)return vec2(spoon(p-vec3(0.,.8,0.)),6.);
 float d=sdRamekin(p);''')
r(' if(id==3){\n  float depth;',''' if(id==6){
  vec3 R=reflect(-V,N); float g=.5+.5*R.y;
  vec3 c=mix(vec3(.05,.045,.045),vec3(.62,.64,.68),smoothstep(.2,.95,g))+windowLight(R,vec3(0,.8,0),.02)*1.1;
  c+=.35*exp(-sq((R.x+.5)*5.))*vec3(1.,.93,.85); c*=.55+.45*sh;
  return c*(.75+.4*max(0.,N.y));
 }
 if(id==3){
  float depth;''')
# camera: uTilt from straight above, no wandering; nothing behind the bowl
a=t.index(' float phase=TAU*fract(uTime/3.);'); b=t.index(' vec3 w=normalize(target-ro)')
t=t[:a]+' bool macro=false; vec3 target=vec3(uSpoon>.5?1.36:0.,uSpoon>.5?.8:.55,0.); vec3 ro=target+14.*vec3(0.,cos(uTilt),sin(uTilt)+1e-4);\n'+t[b:]
r('vec3 rd=normalize(w*(macro?3.45:2.07)+uv.x*u+uv.y*cross(u,w));','vec3 rd=normalize(w*14.+(uv.x*u+uv.y*cross(u,w))*uFrame);')
r('(.91-ro.y)/rd.y','((uSpoon>.5?1.4:.91)-ro.y)/rd.y')
r('vec3 render(vec2 uv){','float seen;\nvec3 render(vec2 uv){\n seen=0.;'); r('c=shade(p,-rd,int(hit.y));break;','c=shade(p,-rd,int(hit.y));seen=1.;hitP=p;hitId=hit.y;break;')
r('vec3 key;','vec3 key,hitP;float hitId;'); r(' if(c.r==0.)c=bench((ro+end*rd).xz);\n',''); r(' c=acesFilm(c*(1.-.4*dot(uv,uv)));',' c=acesFilm(c*1.12);')
i=t.index('void main(){'); t=t[:i]+'''void main(){
 key=normalize(vec3(-.67,.96,-.62));
 vec3 c=render((gl_FragCoord.xy+uJit-.5*uResolution)/uResolution.y);
 float a=seen;
 if(uRim>.5&&hitId!=2.)a=0.;
 // a blow alone: the broken middle and the cracks, thinning out to nothing where the crust is whole
 if(uBlow>.5){
  float s;float g=fracture(hitP.xz,s); float r=length(hitP.xz);
  a*=max(smoothstep(.0,.03,s),1.-smoothstep(.0,.02,g))*(1.-smoothstep(.72,.95,r));
  if(hitId==2.)a=0.;
 }
 fragColor=vec4(c*a,a)*uW;
}
'''
open('render/brulee.glsl','w',encoding='utf-8').write(t)
import math
v=dict(uCrust=1,uBlow=0,uBite=0,uTilt=.42,uFrame=2.85,uSeed=0,uSpoon=0,uBurn=0,uRim=0,uTurn=[1,0],uOpen=0)
f=[dict(name='crust',u=v),dict(name='crust2',u={**v,'uSeed':37}),dict(name='burnt',u={**v,'uBurn':.42}),dict(name='cream',u={**v,'uCrust':0})]
f+=[dict(name=f'bite{k}',u={**v,'uCrust':0,'uBite':k}) for k in(1,2,3)]
f+=[dict(name=f'blow{k}',u={**v,'uBlow':1,'uTilt':0,'uFrame':2.,'uSeed':k*13.7,'uTurn':[math.cos(k*2.1),math.sin(k*2.1)],'uOpen':o}) for k,o in((0,.0),(1,.5),(2,1.))]
f+=[dict(name='rim',u={**v,'uRim':1}),dict(name='top',u={**v,'uTilt':0}),dict(name='topburnt',u={**v,'uTilt':0,'uBurn':.42})]
f+=[dict(name='spoon',u={**v,'uSpoon':1,'uFrame':3.9,'uTilt':.3})]
json.dump(dict(shader='brulee.glsl',size=768,frames=f),open('render/job.json','w'))

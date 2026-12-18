# The lamp clock behind Glitch: one nixie tube with each digit lit, and unlit. From this folder:
#   mkdir -p render/out && python render/make.py && bash render/go.sh job.json 60 && python render/pack.py
import json
t=open('gs/nixie.glsl',encoding='utf-8').read()
def r(a,b,n=1):
    global t
    assert t.count(a)>=1,a; t=t.replace(a,b)
r('uniform int uLightMode;\nuniform int uCamMode;','uniform float uN,uW;uniform vec2 uJit;const int uLightMode=0,uCamMode=0;')
# the front cathode is any digit; the two behind it stay a dark 3 and 8
r('float hexEdgeDist(','''float sdDigit(vec2 p){
    int n=int(uN+.5);
    if(n==9){p=-p;n=6;}
    if(n==0){vec2 q=abs(p)-vec2(0.,.165);return abs(length(vec2(p.x,max(q.y,0.)))-.18);}
    if(n==1)return min(sdSegment2D(p,vec2(.03,.345),vec2(.03,-.345)),sdSegment2D(p,vec2(.03,.345),vec2(-.09,.235)));
    if(n==2){float d=sdArc2D(p,vec2(0.,.165),.18,-.6,2.95);d=min(d,sdSegment2D(p,vec2(.1486,.0634),vec2(-.18,-.34)));return min(d,sdSegment2D(p,vec2(-.18,-.34),vec2(.185,-.34)));}
    if(n==3)return sdDigit3_2D(p+vec2(0.,0.));
    if(n==4){float d=sdSegment2D(p,vec2(.07,-.345),vec2(.07,.345));d=min(d,sdSegment2D(p,vec2(.07,.345),vec2(-.19,-.13)));return min(d,sdSegment2D(p,vec2(-.19,-.13),vec2(.19,-.13)));}
    if(n==5){float d=sdSegment2D(p,vec2(.15,.335),vec2(-.13,.335));d=min(d,sdSegment2D(p,vec2(-.13,.335),vec2(-.1415,.0257)));return min(d,sdArc2D(p,vec2(-.01,-.135),.208,-2.55,2.254));}
    if(n==6){float d=abs(length(p-vec2(0.,-.155))-.19);return min(d,sdSegment2D(p,vec2(-.172,-.074),vec2(.06,.345)));}
    if(n==8)return sdDigit8_2D(p*.94-vec2(0.,.008))/.94;
    return sdDigit7_2D(p);
}
float hexEdgeDist(''')
r('1.13','SCL'); r('const vec3 amber','const float SCL=1.36;\nconst vec3 amber')
r('sdDigit7_2D(v)','sdDigit(v)')
r('vec2(-.08475,.105)','vec2(0.,.105)')
r('.000484-r*r','.00135-r*r'); r('.00011-r*r','.00022-r*r'); r('path*36.','path*19.'); r('bell(r/.031)','bell(r/.047)')
r('.27*exp(-r*22.)+.047*exp(-r*7.)','.34*exp(-r*15.)+.07*exp(-r*5.)')
# a thinner cage: at the size of a clock it is only noise
r('c=mix(c,wire,mask*(side>0.?.53:1.));','c=mix(c,wire,mask*(side>0.?.2:.6));')
a=t.index('vec3 render(vec2 uv){'); b=t.index('    if(abs(uv.x)>(macro')
t=t[:a]+'''// through: how much of what is behind the lamp is seen\nfloat through;\nvec3 render(vec2 uv){
    vec3 eye=vec3(.35,1.75,9.);
    vec3 fw=normalize(vec3(0,1.008,0)-eye);
    vec3 right=normalize(cross(fw,vec3(0,1,0)));
    vec3 d=normalize(fw*9.04+(right*uv.x+cross(right,fw)*uv.y)*2.16);
    vec3 c=vec3(0); float floorT=1e3; through=1.;
'''+t[b:]
r('if(abs(uv.x)>(macro?.67:.307))return c;','if(abs(uv.x)>.31)return c;')
r('if(hit.x<.00028)c=shade(','if(hit.x<.00028)through=0.;\n        if(hit.x<.00028)c=shade(')
r('+env*F+ghost+flare;','+env*F+ghost+flare;\n        through*=exp(-.075/max(.13,mu))*(1.-F);')
r('else if(hit.y>.5)c=','else if(hit.y>.5){through=0.;c=')
r('d,hit.y);\n    return c;','d,hit.y);}\n    return c;')
i=t.index('vec3 sampleTube('); t=t[:i]+'''void main(){
    drive=vec3(uN>-.5?1.:0.,0.,0.); px=2.16/uResolution.y;
    vec2 uv=(gl_FragCoord.xy+uJit-.5*uResolution)/uResolution.y;
    vec3 k=pow(acesToneMap(max(render(uv)*1.25,vec3(0))),vec3(1./2.2));
    fragColor=vec4(k,max(1.-pow(through,1./2.2),max(k.r,max(k.g,k.b))))*uW;
}
'''
open('render/nixie.glsl','w',encoding='utf-8').write(t)
json.dump(dict(shader='nixie.glsl',size=768,frames=[dict(name='off' if n<0 else f'd{n}',u=dict(uN=n)) for n in range(-1,10)]),open('render/job.json','w'))

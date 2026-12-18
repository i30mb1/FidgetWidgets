import re,json,sys
t=open('gs/trap.glsl',encoding='utf-8').read()
t=t.replace('uniform int   uLightMode;\nuniform int   uCamMode;','uniform float uExp,uC,uHair,uLayer,uGape,uW;uniform vec3 uEye,uTarget;uniform float uFrame;\nconst int uLightMode=0,uCamMode=0;')
a=t.index('void pose(){'); b=t.index('float blade(')
t=t[:a]+'''void pose(){
    float c=uC;
    openAng=mix(.96+uGape,.122,c);
    buckle=mix(-.32,1.,smoothstep(.1,.83,c));
    ciliaTilt=mix(.54,.79,c);
}
'''+t[b:]
# the touched hairs lean over
t=t.replace('vec3 hTip = hBase + hDir * 0.081;','hDir=normalize(hDir+vec3(0.,0.,uHair)); vec3 hTip = hBase + hDir * 0.095;')
# layers: 0 all, 1 only the near half (side -1), for what sits in front of the prey
t=t.replace("matId=a<b?mr:ml;auxOut=a<b?ar:al;\n","if(uLayer>.5)a=1e3;\n    matId=a<b?mr:ml;auxOut=a<b?ar:al;\n")
t=t.replace("if(dPet<min(a,b))","if(uLayer>.5)dPet=1e3;\n    if(dPet<min(a,b))")
t=t.replace('vec3 photo(vec2 uv){','vec4 photo(vec2 uv){')
t=t.replace('vec3 target=vec3(0,.254,.045);\n    vec3 eye=normalize(vec3(-1.06,.96,1.02));\n    float frame=1.175;','vec3 target=uTarget;\n    vec3 eye=normalize(uEye);\n    float frame=uFrame;')
t=t.replace('if(t<0.)return bog(uv*frame*.83);','if(t<0.)return vec4(0);')
i=t.index('void main(){'); body=t[:i]
k=body.rindex('return col;'); body=body[:k]+'return vec4(pow(acesFilm(col*uExp),vec3(1./2.2)),1.);'+body[k+11:]
t=body+'''void main(){
    pose();
    vec4 s=vec4(0);
    for(int j=0;j<3;j++)for(int i=0;i<3;i++)
        s+=photo((gl_FragCoord.xy+(vec2(i,j)-1.)/3.-.5*uResolution)/uResolution.y);
    fragColor=s/9.*uW;
}
'''
open('render/trap.glsl','w',encoding='utf-8').write(t)
v=dict(uEye=[-1.06,.96,1.02],uTarget=[0,.2,.045],uFrame=1.3,uHair=0,uLayer=0,uGape=0)
fr=[dict(name='t_open',u={**v,'uC':0}),dict(name='t_half',u={**v,'uC':.5}),dict(name='t_shut',u={**v,'uC':1}),
 dict(name='t_near',u={**v,'uC':0,'uLayer':1}),
 dict(name='t_top',u={**v,'uC':0,'uEye':[-.75,1.35,.75],'uGape':.15}),dict(name='t_topshut',u={**v,'uC':1,'uEye':[-.75,1.35,.75]})]
json.dump(dict(shader='trap.glsl',size=512,frames=fr),open('render/job_test.json','w'))
t=t.replace('uniform float uExp','uniform float uExp') if 'uExp,uC' in t else t
# layer 2: only the far half, without the stalk
t=t.replace("if(uLayer>.5)a=1e3;","if(uLayer>.5&&uLayer<1.5)a=1e3; if(uLayer>1.5)b=1e3;")
open('render/trap.glsl','w',encoding='utf-8').write(t)
v.update(uExp=.82)
E1,E2=[-1.15,1.3,.28],[-1.05,1.15,.5]
fr=[dict(name='u1_open',u={**v,'uC':0,'uEye':E1}),dict(name='u2_open',u={**v,'uC':0,'uEye':E2,'uGape':.1}),
 dict(name='u3_shut',u={**v,'uC':1,'uEye':E1}),dict(name='u4_shut',u={**v,'uC':1,'uEye':E2}),
 dict(name='u5_jawtop',u={**v,'uC':.35,'uEye':[-.001,1,0],'uLayer':2,'uTarget':[0,.2,0]}),
 dict(name='u6_jawbot',u={**v,'uC':.35,'uEye':[-.001,1,0],'uLayer':1,'uTarget':[0,.2,0]})]
json.dump(dict(shader='trap.glsl',size=512,frames=fr),open('render/job_t2.json','w'))
# the insect alone, on black and on white, to get its transparency back
s=open('gs/visitor.glsl',encoding='utf-8').read()
s=s.replace('uniform int uLightMode,uCamMode;','uniform float uW,uBack;const int uLightMode=0,uCamMode=0;')
i=s.index('void main(){'); j=s.index(' float span=',i); m=s[i:j]
m+=''' shut=0.;px=.62/uResolution.y;
 float phi=2.25;D=vec3(0,sin(phi),cos(phi));N=-vec3(0,cos(phi),-sin(phi));
 vec3 o=local(F);vec3 sum=vec3(0);
 for(int j=0;j<3;j++)for(int i=0;i<3;i++){
  uv=screen(o)+(gl_FragCoord.xy+(vec2(i,j)-1.)/3.-.5*uResolution)*px;
  B=uv.x*R+uv.y*U;depth=-5.;col=vec3(uBack);
  insect();
  sum+=pow(max(col*1.5,0.),vec3(.4545));
 }
 frag=vec4(sum/9.,1)*uW;
}
'''
open('render/fly.glsl','w',encoding='utf-8').write(s[:i]+m)
json.dump(dict(shader='fly.glsl',size=256,frames=[dict(name=f'f{k}_{n}',u=dict(uBack=b,uTime=.1+k*.0834,uOpen=1)) for k in range(6) for n,b in(('b',0),('w',.5))]),open('render/job_fly.json','w'))

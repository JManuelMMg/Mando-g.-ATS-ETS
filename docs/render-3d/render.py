import bpy,math,sys,os
from math import sin,cos,pi,radians
OUT=os.path.join(os.path.dirname(os.path.abspath(__file__)),'salida','')
os.makedirs(OUT,exist_ok=True)
S=None
def reset():
    global S
    bpy.ops.wm.read_factory_settings(use_empty=True)
    S=bpy.context.scene
    S.render.engine='CYCLES'; S.cycles.device='CPU'; S.cycles.use_denoising=True
    S.cycles.max_bounces=6; S.view_settings.view_transform='AgX'; S.view_settings.look='AgX - Medium High Contrast'
    S.view_settings.exposure=.35
    w=bpy.data.worlds.new('w'); S.world=w; w.use_nodes=True; n=w.node_tree.nodes; l=w.node_tree.links
    tc=n.new('ShaderNodeTexCoord'); m=n.new('ShaderNodeMapping'); m.inputs['Rotation'].default_value=(0,0,.5)
    wv=n.new('ShaderNodeTexWave'); wv.inputs['Scale'].default_value=.55; wv.inputs['Distortion'].default_value=1.5; wv.inputs['Phase Offset'].default_value=1.1
    r=n.new('ShaderNodeValToRGB'); r.color_ramp.elements[0].position=.25; r.color_ramp.elements[0].color=(.02,.022,.027,1); r.color_ramp.elements[1].position=.85; r.color_ramp.elements[1].color=(.95,.93,.9,1)
    l.new(tc.outputs['Generated'],m.inputs[0]); l.new(m.outputs[0],wv.inputs[0]); l.new(wv.outputs['Color'],r.inputs[0]); l.new(r.outputs[0],n['Background'].inputs[0]); n['Background'].inputs[1].default_value=.55
    for loc,e,size in (((-5,5,7),520,3),((6,2,8),130,5)):
        d=bpy.data.lights.new('a','AREA'); d.energy=e; d.size=size; d.color=(1,.95,.88)
        o=bpy.data.objects.new('a',d); S.collection.objects.link(o); o.location=loc
        from mathutils import Vector
        o.rotation_euler=(-Vector(loc)).to_track_quat('-Z','Y').to_euler()
def shot(name,w,h,transparent=True,samples=40,k=3,cx=0,cy=0):
    c=bpy.data.cameras.new('c'); c.type='ORTHO'; c.ortho_scale=max(w,h)/100
    o=bpy.data.objects.new('c',c); S.collection.objects.link(o); o.location=(cx,cy,20); S.camera=o
    S.render.resolution_x=int(w*k); S.render.resolution_y=int(h*k); S.render.film_transparent=transparent; S.cycles.samples=samples
    S.render.image_settings.file_format='PNG'; S.render.image_settings.color_mode='RGBA' if transparent else 'RGB'
    S.render.filepath=OUT+name+'.png'; bpy.ops.render.render(write_still=True); print('OK',name,flush=True)
def mat(base,rough=.5,metal=0,coat=0,emit=None,bump=None):
    m=bpy.data.materials.new('m'); m.use_nodes=True; t=m.node_tree; b=t.nodes['Principled BSDF']
    b.inputs['Base Color'].default_value=(*base,1); b.inputs['Roughness'].default_value=rough; b.inputs['Metallic'].default_value=metal; b.inputs['Coat Weight'].default_value=coat; b.inputs['Coat Roughness'].default_value=.06
    if emit: b.inputs['Emission Color'].default_value=(*emit[0],1); b.inputs['Emission Strength'].default_value=emit[1]
    if bump:
        kind,scale,stren=bump
        tc=t.nodes.new('ShaderNodeTexCoord'); mp=t.nodes.new('ShaderNodeMapping'); t.links.new(tc.outputs['Object'],mp.inputs[0])
        if kind=='leather': x=t.nodes.new('ShaderNodeTexVoronoi'); x.inputs['Scale'].default_value=scale; out=x.outputs['Distance']
        else:
            x=t.nodes.new('ShaderNodeTexNoise'); x.inputs['Scale'].default_value=scale; out=x.outputs[0]
            if kind=='brush': mp.inputs['Scale'].default_value=(1,30,1)
        t.links.new(mp.outputs[0],x.inputs['Vector'])
        bp=t.nodes.new('ShaderNodeBump'); bp.inputs['Strength'].default_value=stren; bp.inputs['Distance'].default_value=.01
        t.links.new(out,bp.inputs['Height']); t.links.new(bp.outputs[0],b.inputs['Normal'])
    return m
def M():
    return dict(leather=mat((.014,.013,.013),.4,bump=('leather',38,.5)),chrome=mat((.86,.87,.88),.07,1),alu=mat((.62,.63,.65),.3,1,bump=('brush',14,.25)),
      rubber=mat((.012,.012,.013),.62,bump=('noise',60,.2)),gloss=mat((.01,.01,.011),.18,0,.9),thread=mat((.72,.6,.42),.7),amber=mat((1,.42,.03),.4,emit=((1,.4,.02),.35)),dark=mat((.008,.008,.009),.75),
      grey=mat((.2,.2,.21),.35),red=mat((.55,.012,.01),.25,0,.8),yellow=mat((.9,.5,.01),.28,0,.8))
def wood():
    m=mat((.1,.03,.01),.35,0,1); t=m.node_tree; N=t.nodes.new; b=t.nodes['Principled BSDF']
    tc=N('ShaderNodeTexCoord'); mp=N('ShaderNodeMapping'); mp.inputs['Scale'].default_value=(.22,2.3,1)
    n=N('ShaderNodeTexNoise'); n.inputs['Scale'].default_value=1.5; n.inputs['Detail'].default_value=9; n.inputs['Distortion'].default_value=1.6
    w=N('ShaderNodeTexWave'); w.bands_direction='Y'; w.inputs['Scale'].default_value=1.5; w.inputs['Distortion'].default_value=9; w.inputs['Detail'].default_value=5; w.inputs['Detail Scale'].default_value=1.2
    mx=N('ShaderNodeMix'); mx.inputs[0].default_value=.2
    r=N('ShaderNodeValToRGB'); e=r.color_ramp.elements; e[0].position=.25; e[0].color=(.016,.006,.003,1); e[1].position=.8; e[1].color=(.17,.06,.02,1); q=e.new(.52); q.color=(.07,.022,.008,1)
    L=t.links.new; L(tc.outputs['Object'],mp.inputs[0]); L(mp.outputs[0],n.inputs['Vector']); L(mp.outputs[0],w.inputs['Vector']); L(n.outputs[0],mx.inputs[2]); L(w.outputs['Fac'],mx.inputs[3]); L(mx.outputs[0],r.inputs[0]); L(r.outputs[0],b.inputs['Base Color'])
    return m
def obj(data,m,loc=(0,0,0),rot=(0,0,0),sc=(1,1,1)):
    o=bpy.data.objects.new('o',data); S.collection.objects.link(o); o.location=loc; o.rotation_euler=rot; o.scale=sc
    if m and not data.materials: data.materials.append(m)
    return o
def shape(loops,m,ext=.05,bev=.015,loc=(0,0,0),rot=(0,0,0),fill='BOTH'):
    c=bpy.data.curves.new('c','CURVE'); c.dimensions='2D'; c.fill_mode=fill; c.extrude=ext; c.bevel_depth=bev; c.bevel_resolution=4; c.offset=-bev if fill=='BOTH' else 0
    for p in loops:
        s=c.splines.new('POLY'); s.points.add(len(p)-1); s.use_cyclic_u=True
        for i,(x,y) in enumerate(p): s.points[i].co=(x,y,0,1)
    return obj(c,m,loc,rot)
def rr(x0,y0,x1,y1,r,n=8):
    P=[]
    for cx,cy,a in ((x1-r,y1-r,0),(x0+r,y1-r,90),(x0+r,y0+r,180),(x1-r,y0+r,270)):
        for i in range(n+1): t=radians(a+90*i/n); P.append((cx+r*cos(t),cy+r*sin(t)))
    return P
def circ(x,y,r,n=40): return [(x+r*cos(2*pi*i/n),y+r*sin(2*pi*i/n)) for i in range(n)]
def ring(loop,m,d=.025,z=0):
    c=bpy.data.curves.new('c','CURVE'); c.dimensions='3D'; c.bevel_depth=d; c.bevel_resolution=6
    s=c.splines.new('POLY'); s.points.add(len(loop)-1); s.use_cyclic_u=True
    for i,(x,y) in enumerate(loop): s.points[i].co=(x,y,0,1)
    return obj(c,m,(0,0,z))
def lathe(prof,m,n=96,**k):
    V=[];F=[]
    for r,z in prof: V+=[(r*cos(2*pi*i/n),r*sin(2*pi*i/n),z) for i in range(n)]
    for j in range(len(prof)-1):
        for i in range(n): a=j*n+i;b=j*n+(i+1)%n; F.append((a,b,b+n,a+n))
    F.append(tuple(range((len(prof)-1)*n,len(prof)*n)))
    me=bpy.data.meshes.new('m'); me.from_pydata(V,[],F); me.update()
    for p in me.polygons: p.use_smooth=True
    return obj(me,m,**k)
def dome(R,h,z0=0,n=14): return [(R*cos(t),z0+h*sin(t)) for t in [pi/2*i/n*.985 for i in range(n+1)]]
def torus(R,r,m,z=0,a0=0,a1=2*pi,n=180):
    k=28;V=[];F=[];full=abs(a1-a0-2*pi)<1e-6;c=n if full else n+1
    for i in range(c):
        a=a0+(a1-a0)*i/n
        for j in range(k): b=2*pi*j/k; V.append(((R+r*cos(b))*cos(a),(R+r*cos(b))*sin(a),r*sin(b)))
    for i in range(n):
        for j in range(k):
            a=i*k;b=((i+1)%c)*k; F.append((a+j,b+j,b+(j+1)%k,a+(j+1)%k))
    me=bpy.data.meshes.new('t'); me.from_pydata(V,[],F); me.update()
    for p in me.polygons:p.use_smooth=True
    return obj(me,m,(0,0,z))

def wheel():
    reset(); m=M(); torus(1.31,.165,m['leather'],.25); torus(1.31,.169,m['amber'],.25,radians(86),radians(94),12)
    st=None
    for i in range(170):
        a=2*pi*i/170; rr_=1.31-.11
        if st is None: st=lathe([(.001,0),(.008,.004),(.008,.046),(.001,.05)],m['thread'],8).data; S.collection.objects.unlink(S.collection.objects[-1])
        obj(st,None,(rr_*cos(a),rr_*sin(a),.25+.128),(pi/2,0,a+(.55 if i%2 else -.55)))
    for s in (1,-1):
        P=[(s*.3,.3),(s*.75,.2),(s*1.22,.34),(s*1.26,0),(s*1.22,-.34),(s*.75,-.2),(s*.3,-.3)]
        H=[circ(s*x,0,r) for x,r in ((.62,.075),(.84,.085),(1.06,.1))]
        shape([P]+H,mat((.75,.76,.78),.2,1,bump=('brush',14,.12)),.02,.022,(0,0,.2))
    P=[(-.2,-.3),(.2,-.3),(.27,-1.24),(0,-1.28),(-.27,-1.24)]
    shape([P]+[circ(0,-y,r) for y,r in ((.64,.07),(.85,.08),(1.06,.09))],mat((.75,.76,.78),.2,1,bump=('brush',14,.12)),.02,.022,(0,0,.2))
    lathe([(.56,.1),(.56,.24),(.5,.28),(.1,.28)],m['alu']); shot('wheel',300,300,samples=48)
def hub():
    reset(); m=M(); lathe(dome(.43,.16,.1),m['leather']); torus(.455,.04,m['chrome'],.1); 
    ring(circ(0,0,.33,60),m['thread'],.006,.1+.16*sin(math.acos(.33/.43))+.002); shot('hub',100,100,k=4)
def knob():
    reset(); m=M(); lathe([(.3,0),(.33,.1),(.335,.25),(.31,.4),(.24,.5),(.235,.49),(.01,.49)],m['gloss']); torus(.235,.014,m['chrome'],.5); torus(.33,.018,m['chrome'],.12); shot('knob',72,72,k=5)
def sel_range(hi): # 1 alto, 0 bajo, .5 medio (Raiden 21)
    reset(); m=M(); R=(-pi/2,0,0)
    lathe([(.01,-.4),(.1,-.4),(.1,-.33)],m['chrome'],rot=R,loc=(0,0,.3)); lathe([(.1,-.34),(.13,-.3),(.13,-.25),(.145,-.2),(.19,.1),(.215,.2),(.215,.33),(.18,.385),(.1,.4),(.01,.4)],m['gloss'],rot=R,loc=(0,0,.3))
    for y in (-.28,.12): t=torus(.135 if y<0 else .2,.011,m['chrome'],.3); t.rotation_euler=R; t.location=(0,y,.3)
    y=-.03+.22*hi
    shape([rr(-.075,-.085,.075,.085,.04)],m['red'],.05,.02,(0,y,.56),(radians(22-44*hi),0,0))
    shape([rr(-.1,-.16,.1,.26,.06)],m['rubber'],.02,.01,(0,.03,.47)); shot('range_'+{1:'hi',.5:'mid',0:'lo'}[hi],60,84,k=5)
def sel_split(h):
    reset(); m=M(); o=lathe(dome(.32,.3,.05),m['gloss'],sc=(1.12,1,1),loc=(.05,0,0)); t=torus(.325,.016,m['chrome'],.06); t.scale=(1.12,1,1); t.location=(.05,0,.06)
    t=torus(.17,.01,m['chrome'],.05+.3*.85); t.scale=(1.12,1,1); t.location=(.05,0,.3)
    shape([rr(-.06,-.19,.06,.19,.05)],m['rubber'],.06,.015,(-.33,0,.16))
    shape([rr(-.06,-.08,.06,.08,.035)],m['grey'] if 0 else m['red'],.05,.018,(-.35,.1 if h else -.1,.24)); shot('split_'+('h' if h else 'l'),90,76,k=5)
def pedal(name,w,h,gas):
    reset(); m=M(); a=w/200-.03;b=h/200-.03
    if gas:
        shape([rr(-a,-b,a,b,.1)],m['alu'],.04,.03,(0,0,.1)); n=8
        for i in range(n): y=-b+.16+(2*b-.5)*i/(n-1); shape([rr(-a+.08,y-.028,a-.08,y+.028,.025)],m['rubber'],.025,.012,(0,0,.18))
    else:
        shape([rr(-a,-b,a,b,.13)],m['chrome'],.03,.03,(0,0,.08)); shape([rr(-a+.055,-b+.055,a-.055,b-.055,.1)],m['rubber'],.04,.025,(0,0,.13)); n=5
        for i in range(n): y=-b+.17+(2*b-.56)*i/(n-1); shape([rr(-a+.1,y-.03,a-.1,y+.03,.025)],m['rubber'],.025,.014,(0,0,.21))
    shot(name,w,h,k=4)
def rocker(on):
    reset(); m=M(); shape([rr(-.55,-.59,.55,.59,.1)],m['dark'],.05,.025,(0,0,.05)); ring(rr(-.535,-.575,.535,.575,.09),m['chrome'],.014,.11)
    t=radians(9 if on else -9); o=shape([rr(-.46,-.49,.46,.49,.07)],m['rubber'],.08,.035,(0,0,.13),(t,0,0))
    led=mat((1,.35,.02),.3,emit=((1,.32,.01),9)) if on else mat((.12,.05,.02),.2,0,1)
    l=shape([rr(-.16,-.03,.16,.03,.028)],led,.02,.008,(0,.39,.13+.39*sin(t)+.115),(t,0,0)); shot('rocker_'+('on' if on else 'off'),114,122,k=4)
def valve(name,key,pts):
    reset(); m=M(); lathe([(.2,0),(.2,.3)],m['chrome']); shape([pts],m[key],.07,.05,(0,0,.38)); torus(.2,.02,m[key],.5); lathe(dome(.17,.06,.49),m[key]); shot(name,120,120,k=4)
def motor(on):
    reset(); m=M(); lathe([(.56,0),(.56,.08),(.52,.13),(.46,.13),(.44,.07),(.1,.07)],m['chrome']); torus(.41,.022,mat((1,.35,.02),.3,emit=((1,.33,.01),7)) if on else m['dark'],.09); lathe([(.37,.05),(.37,.15),(.34,.18),(.01,.165)],m['gloss']); shot('motor_'+('on' if on else 'off'),116,116,k=4)
def bg(name,wells,screws,dark=()):
    reset(); m=M(); X=lambda x:x/100-4.575; Y=lambda y:2.06-y/100
    L=[rr(X(x),Y(y+h),X(x+w),Y(y),r/100) for x,y,w,h,r in wells]
    shape([rr(-4.9,-2.4,4.9,2.4,.05)]+L,wood(),.12,.02,(0,0,-.12)); shape([rr(-5,-2.5,5,2.5,.05)],m['rubber'],.01,0,(0,0,-.34))
    for p in L: ring(p,m['chrome'],.028,.012)
    for x,y in screws:
        lathe(dome(.05,.03,.01),m['chrome'],loc=(X(x),Y(y),0)); shape([rr(-.035,-.007,.035,.007,.003)],m['dark'],.002,0,(X(x),Y(y),.042),(0,0,x*.7+y))
    shot(name,915,412,False,32,2.4)
J={'wheel':wheel,'hub':hub,'knob':knob,'mid':lambda:sel_range(.5),'sel':lambda:[sel_range(1),sel_range(0),sel_split(1),sel_split(0)],
'ped':lambda:[pedal('pedal',62,112,0),pedal('gas',62,156,1)],'tab':lambda:[rocker(1),rocker(0),valve('park','yellow',[(0,.56),(.56,0),(0,-.56),(-.56,0)][::-1]),valve('trail','red',[(.54*cos(radians(22.5+45*i)),.54*sin(radians(22.5+45*i))) for i in range(8)]),motor(1),motor(0)],
'bg1':lambda:bg('bg1',[(13,13,68,386,16),(754,13,68,386,16),(834,13,68,386,16),(403,13,339,386,16),(93,13,60,46,12),(161,13,96,46,12),(265,13,60,46,12),(333,13,58,46,12)],[(104,82),(380,82),(104,388),(380,388)]),
'bg2':lambda:bg('bg2',[(13,13,168,187,16),(13,212,168,187,16),(692,13,210,170,16),(692,195,210,96,16),(692,303,210,96,16)],[])}
for a in sys.argv[1:]: J[a]()

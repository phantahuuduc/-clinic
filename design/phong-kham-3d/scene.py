# Phòng khám tư nhân: một sảnh, bốn phòng. Đơn vị mét, x sang phải, y vào trong, z lên trên.
import bpy, bmesh, math, os, random
from mathutils import Vector, Matrix, Euler
HERE=os.path.dirname(os.path.abspath(__file__)); T=HERE+'/tex/'
bpy.ops.wm.read_factory_settings(use_empty=True); SC=bpy.context.scene; random.seed(3)
M={}; GROUPS={}; CUR='lobbyF'
def mat(name,col=(1,1,1),rough=.5,metal=0,tex=None,scale=1,alpha=False,emit=0,trans=0,coat=0):
    m=bpy.data.materials.new(name); n=m.node_tree or None
    if n is None: m.use_nodes=True; n=m.node_tree
    p=n.nodes.get('Principled BSDF') or n.nodes.new('ShaderNodeBsdfPrincipled')
    p.inputs['Base Color'].default_value=(*col,1); p.inputs['Roughness'].default_value=rough; p.inputs['Metallic'].default_value=metal; p.inputs['Coat Weight'].default_value=coat
    if tex:
        t=n.nodes.new('ShaderNodeTexImage'); t.image=bpy.data.images.load(T+tex,check_existing=True); n.links.new(t.outputs['Color'],p.inputs['Base Color'])
        if alpha: n.links.new(t.outputs['Alpha'],p.inputs['Alpha'])
        if emit: n.links.new(t.outputs['Color'],p.inputs['Emission Color']); p.inputs['Emission Strength'].default_value=emit
    elif emit: p.inputs['Emission Color'].default_value=(*col,1); p.inputs['Emission Strength'].default_value=emit
    if trans: p.inputs['Transmission Weight'].default_value=trans; p.inputs['Alpha'].default_value=.999
    m['scale']=scale; M[name]=m; return m
mat('wall',(.86,.87,.865),.75); mat('white',(.88,.89,.89),.32,coat=.15); mat('ceil',(.9,.9,.9),.9); mat('floor',tex='terrazzo.jpg',rough=.24,scale=.62); mat('oak',tex='oak.jpg',rough=.46,scale=1.1)
mat('blue',(.035,.155,.27),.42); mat('fabric',tex='fabric.jpg',rough=.85,scale=4); mat('chrome',(.72,.74,.76),.22,1); mat('steel',(.5,.52,.54),.38,1); mat('black',(.018,.022,.027),.35); mat('dark',(.09,.105,.12),.5)
mat('vinyl',(.10,.27,.38),.38,coat=.1); mat('paper',(.93,.94,.94),.8); mat('sage',(.42,.55,.47),.6); mat('sand',(.78,.70,.58),.6); mat('leaf',(.045,.135,.05),.42,coat=.1); mat('leaf2',(.075,.19,.075),.45); mat('soil',(.05,.035,.025),.95); mat('pot',(.80,.80,.78),.55)
mat('curtain',(.72,.79,.82),.85); mat('light',(1,.975,.94),emit=15); mat('led',(1,.93,.82),emit=5); mat('green',(.1,.8,.4),emit=1.5); mat('red',(.6,.08,.07),.4)
g=mat('glass',(.93,.97,.98),.02,trans=1); f=mat('frost',(.86,.92,.94),.55); f.node_tree.nodes['Principled BSDF'].inputs['Transmission Weight'].default_value=.0
for s in 'brand tiepdon thuphi door1 door2 door3 door4'.split(): mat('s_'+s,tex=s+'.png',alpha=True,rough=.4)
for s in 'poster1 poster2 poster3 height qr'.split(): mat('s_'+s,tex=s+'.png',rough=.6)
for s,e in (('screen',1.1),('ecg',1.3),('tv',1.25)): mat('s_'+s,tex=s+'.png',rough=.2,emit=e)
def grp(n): global CUR; CUR=n
def obj(me,m,loc=(0,0,0),rot=(0,0,0),smooth=False,parent=None):
    o=bpy.data.objects.new(me.name,me); SC.collection.objects.link(o); o.matrix_world=(parent or Matrix())@Matrix.Translation(loc)@Euler(rot).to_matrix().to_4x4()
    me.materials.append(M[m]); GROUPS.setdefault(CUR,[]).append(o)
    if smooth:
        for p in me.polygons:p.use_smooth=True
    return o
P=None
def box(w,d,h,m,x,y,z,r=.0,rot=(0,0,0),seg=3): # tâm đáy
    me=bpy.data.meshes.new('b'); b=bmesh.new(); bmesh.ops.create_cube(b,size=1); bmesh.ops.scale(b,vec=(w,d,h),verts=b.verts); 
    if r: bmesh.ops.bevel(b,geom=b.edges[:],offset=min(r,w*.49,d*.49,h*.49),segments=seg,profile=.5,affect='EDGES')
    bmesh.ops.translate(b,vec=(0,0,h/2),verts=b.verts); b.to_mesh(me); b.free(); o=obj(me,m,(x,y,z),rot,parent=P)
    if r:
        for p in me.polygons:p.use_smooth=True
        me.set_sharp_from_angle(angle=math.radians(50))
    return o
def cyl(r1,r2,h,m,x,y,z,rot=(0,0,0),n=28,bev=0):
    me=bpy.data.meshes.new('c'); b=bmesh.new(); bmesh.ops.create_cone(b,cap_ends=True,segments=n,radius1=r1,radius2=r2,depth=h); 
    if bev: bmesh.ops.bevel(b,geom=[e for e in b.edges if abs(e.verts[0].co.z-e.verts[1].co.z)<1e-6],offset=bev,segments=3,profile=.5,affect='EDGES')
    bmesh.ops.translate(b,vec=(0,0,h/2),verts=b.verts); b.to_mesh(me); b.free(); o=obj(me,m,(x,y,z),rot,True,P); me.set_sharp_from_angle(angle=math.radians(40)); return o
def ball(r,m,x,y,z,s=(1,1,1)):
    me=bpy.data.meshes.new('s'); b=bmesh.new(); bmesh.ops.create_uvsphere(b,u_segments=24,v_segments=16,radius=r); bmesh.ops.scale(b,vec=s,verts=b.verts); b.to_mesh(me); b.free(); return obj(me,m,(x,y,z),(0,0,0),True,P)
def tube(pts,r,m,n=10,res=6):
    cu=bpy.data.curves.new('t','CURVE'); cu.dimensions='3D'; cu.bevel_depth=r; cu.bevel_resolution=3; sp=cu.splines.new('BEZIER'); sp.bezier_points.add(len(pts)-1); cu.resolution_u=res
    for q,p in zip(sp.bezier_points,pts): q.co=p; q.handle_left_type=q.handle_right_type='AUTO'
    o=bpy.data.objects.new('t',cu); SC.collection.objects.link(o); bpy.context.view_layer.update(); me=bpy.data.meshes.new_from_object(o); bpy.data.objects.remove(o); return obj(me,m,(0,0,0),(0,0,0),True,P)
def plane(w,h,m,x,y,z,face,name=None): # tấm phẳng dựng đứng, face: hướng nhìn (độ quanh z, 0 = nhìn về -y)
    me=bpy.data.meshes.new('p'); me.from_pydata([(-w/2,0,0),(w/2,0,0),(w/2,0,h),(-w/2,0,h)],[],[(0,1,2,3)]); u=me.uv_layers.new(name='UVMap'); 
    for l,c in zip(u.data,[(0,0),(1,0),(1,1),(0,1)]): l.uv=c
    o=obj(me,m,(x,y,z),(0,0,math.radians(face)),parent=P); o['keepuv']=1
    if name: o.name=name
    return o
def at(x,y,rz=0,z=0):
    global P; P=Matrix.Translation((x,y,z))@Matrix.Rotation(math.radians(rz),4,'Z')
def home():
    global P; P=None
# ---------- Vỏ công trình ----------
W,D,H=14.0,6.6,3.0; RY,RD=6.75,4.25; RX=[.35+3.35*i for i in range(4)]; RW=3.2
def wallx(y,x0,x1,h=H,z=0,t=.15): box(x1-x0,t,h,'wall',(x0+x1)/2,y,z)
def wally(x,y0,y1,h=H,z=0,t=.15): box(t,y1-y0,h,'wall',x,(y0+y1)/2,z)
grp('shell')
box(W+.4,D+RD+.7,.1,'floor',W/2,(D+RD)/2+.1,-.1)
wally(-.075,-.1,D+.05); wallx(D+RD+.35,-.1,W+.1); wally(-.075,D,D+RD+.3); wally(W+.075,D,D+RD+.3)
DX=[x+2.55 for x in RX]; DW=1.0; DH=2.2 # tim cửa từng phòng
xs=[-.1]+[v for x in DX for v in (x-DW/2,x+DW/2)]+[W+.1]
for a,b in zip(xs[::2],xs[1::2]): wallx(D+.075,a,b)
for x in DX: wallx(D+.075,x-DW/2,x+DW/2,H-DH,DH)
for x in RX[1:]: wally(x-.075,D+.1,D+RD+.3)
# mặt đông: cửa kính ra vào; mặt nam: vách kính lấy sáng
wally(W+.075,-.1,1.7); wally(W+.075,4.5,D); wally(W+.075,1.7,4.5,H-2.45,2.45)
wallx(-.075,-.1,W+.1,.42); wallx(-.075,-.1,W+.1,.32,H-.32)
for x in (0.1,2.4,4.7,7.0,9.3,11.6,13.9): box(.09,.13,2.26,'white',x,-.075,.42)
for i in range(4): # tường sau từng phòng có cửa sổ (khoét bằng cách ghép)
    pass
grp('shell'); 
for k in range(60): box(.045,.04,2.62,'oak',.03,.5+k*.0915,.12) # lam gỗ sau quầy
box(.02,5.6,2.75,'oak',.005,3.2,.06)
box(.03,W,.0001,'white',0,0,-5)
for y in (D-.012,): 
    xs2=[0]+[v for x in DX for v in (x-DW/2-.06,x+DW/2+.06)]+[W]
    for a,b in zip(xs2[::2],xs2[1::2]): box(b-a,.024,.09,'oak',(a+b)/2,y,0)
# ---------- Trần ----------
grp('ceil')
def rect(x0,y0,x1,y1,z,m,n):
    me=bpy.data.meshes.new(n); me.from_pydata([(x0,y0,z),(x0,y1,z),(x1,y1,z),(x1,y0,z)],[],[(0,1,2,3)]); return obj(me,m)
rect(-.1,-.1,W+.1,D+RD+.4,H,'ceil','ceil')
for x in (2.2,4.9,7.6,10.3,12.6): box(.12,4.6,.03,'light',x,3.4,H-.03)
box(.035,5.4,.02,'led',.12,3.2,H-.02)
for x in RX: box(1.5,.6,.03,'light',x+1.5,D+2.5,H-.03,.0)
for x in DX: cyl(.05,.05,.02,'light',x,D-.55,H-.02)
# ---------- Kính ----------
grp('glass')
for a,b in zip((0.1,2.4,4.7,7.0,9.3,11.6),(2.4,4.7,7.0,9.3,11.6,13.9)): box(b-a-.09,.012,2.26,'glass',(a+b)/2,-.075,.42)
for y in (2.4,3.8): box(.012,1.36,2.42,'glass',W+.075,y,.02)
for o in GROUPS['glass']: o.visible_shadow=False
# ---------- Đồ sảnh ----------
grp('lobbyF')
for y in (1.72,3.1,4.48): box(.07,.05,2.45,'steel',W+.075,y,0)
box(.09,2.8,.07,'steel',W+.075,3.1,2.4); 
for y in (2.95,3.25): cyl(.014,.014,1.1,'chrome',W-.0,y,.7)
box(1.1,2.2,.012,'dark',W-.75,3.1,.0,.004) # thảm
# cửa phòng: khung gỗ, cánh trượt, biển số, màn hình gọi số
for i,x in enumerate(DX):
    for s in (-1,1): box(.07,.2,DH+.07,'oak',x+s*(DW/2+.0),D+.075,0,.004)
    box(DW+.07,.2,.07,'oak',x,D+.075,DH,.004)
    dx=x-(1.02 if i==0 else 0); box(DW+.04,.045,DH-.02,'white',dx,D-.035,.01,.004); box(.16,.05,1.5,'frost',dx+.22,D-.036,.45,.003)
    for f in (-1,): cyl(.013,.013,.42,'chrome',dx-.38,D-.085,.9); [cyl(.007,.007,.04,'chrome',dx-.38,D-.045,z,(math.pi/2,0,0)) for z in (.95,1.27)]
    box(2.2 if i==0 else 1.2,.05,.07,'steel',x-(.5 if i==0 else 0),D-.035,DH+.0,.004)
    sx=x-1.28 if i else x-2.12; box(.78,.03,.56,'blue',sx,D-.016,1.62,.006); plane(.70,.478,'s_door%d'%(i+1),sx+.02,D-.034,1.655,0)
    box(.44,.045,.27,'black',sx,D-.024,1.24,.008); plane(.41,.235,'s_tv',sx,D-.048,1.258,0,'call%d'%(i+1)); GROUPS['scr']=GROUPS.get('scr',[])+[GROUPS['lobbyF'].pop()]
# màn hình lớn
# biển hiệu trên lam gỗ
box(.035,2.75,.72,'white',.075,3.2,1.78,.008); plane(2.5,.513,'s_brand',.095,3.2,1.885,90)
# quầy: mặt đá trắng, ốp gỗ, hai vị trí
def desk():
    L=4.3; y=3.2; x=2.35
    box(.62,L,.07,'white',x,y,1.06,.012); box(.05,L-.03,1.055,'white',x+.283,y,0,.01); box(.03,L-.5,.62,'oak',x+.325,y,.24,.006); box(.012,L-.5,.02,'led',x+.327,y,.2)
    for s in (-1,1): box(.62,.05,1.058,'white',x-.004,y+s*(L/2-.028),0,.01)
    box(.75,L-.1,.035,'oak',x-.42,y,.72,.006); [box(.6,.03,.72,'white',x-.42,y+s*(L/2-.1),0) for s in (-1,0,1)]
    for yy,s in ((y-1.05,'tiepdon'),(y+1.05,'thuphi')):
        box(.012,1.05,.27,'blue',x+.345,yy,.42,.004); plane(.98,.21,'s_'+s,x+.353,yy,.45,90)
        box(.03,.6,.36,'black',x-.42,yy,.90,.008,(0,.12,0)); box(.05,.05,.16,'black',x-.40,yy,.755); box(.18,.24,.012,'black',x-.41,yy,.755,.004); plane(.57,.32,'s_screen',x-.445,yy,.925,-90); box(.15,.44,.018,'dark',x-.66,yy,.757,.005)
        at(x-1.25,yy,-90); officechair(); home()
    # đồ trên quầy
    box(.12,.09,.05,'black',x+.08,y+1.42,1.13,.01,(0,.25,0)); box(.09,.075,.008,'green',x+.09,y+1.42,1.178,.002,(0,.25,0)) # máy quẹt thẻ
    box(.15,.24,.012,'white',x+.12,y+.62,1.13,.004); box(.012,.21,.29,'white',x+.10,y+.62,1.14,.004,(0,-.14,0)); o=plane(.195,.273,'s_qr',x+.112,y+.62,1.15,90); o.matrix_world=o.matrix_world@Matrix.Rotation(-.14,4,'X')
    cyl(.035,.035,.13,'white',x+.1,y-.32,1.13,bev=.008); cyl(.01,.01,.05,'white',x+.1,y-.32,1.26); box(.07,.02,.015,'white',x+.125,y-.32,1.30,.004) # nước rửa tay
    box(.24,.33,.03,'oak',x+.06,y-1.75,1.13,.004); box(.21,.3,.012,'paper',x+.06,y-1.75,1.155)
    at(x+.02,y+1.95,0,1.13); pot(.075,.11,.34,9); home()
def officechair():
    box(.48,.46,.075,'blue',0,0,.46,.035,seg=4); box(.44,.06,.52,'blue',0,.235,.60,.03,(-.12,0,0),4); cyl(.028,.028,.36,'chrome',0,0,.1)
    for k in range(5):
        a=k*2*math.pi/5; box(.28,.035,.028,'chrome',.14*math.cos(a),.14*math.sin(a),.07,.008,(0,0,a)); ball(.03,'black',.27*math.cos(a),.27*math.sin(a),.032)
    for s in(-1,1): box(.045,.24,.03,'dark',s*.27,.03,.68,.01); box(.03,.03,.2,'dark',s*.27,.1,.5,.006)
def pot(r,h,H2,n):
    cyl(r*.78,r,h,'pot',0,0,0,n=36,bev=r*.06); cyl(r*.9,r*.9,.01,'soil',0,0,h-.02)
    for k in range(n):
        a=k*2.4+random.random()*.5; l=H2*random.uniform(.7,1.05); sp=random.uniform(.25,.62)*H2; pts=[Vector((math.cos(a)*sp*t*t+math.cos(a)*r*.3,math.sin(a)*sp*t*t+math.sin(a)*r*.3,h-.02+l*(t-.18*t*t))) for t in [i/8 for i in range(9)]]
        tube([pts[0],pts[4],pts[8]],r*.028,'leaf2',res=4); V=[];F=[]
        for j in range(2,9):
            d=(pts[j]-pts[j-1]).normalized(); side=d.cross(Vector((0,0,1))).normalized(); up=side.cross(d); L=H2*.2*(1-abs(j-5)*.09)
            for s in(-1,1):
                b=pts[j]; di=(side*s+d*.75+up*.15).normalized(); wd=di.cross(up).normalized()*L*.23; i0=len(V); V+=[b,b+di*L*.35+wd-up*L*.02,b+di*L*.72+wd*.72-up*L*.07,b+di*L-up*L*.16,b+di*L*.72-wd*.72-up*L*.07,b+di*L*.35-wd-up*L*.02,b+di*L*.5+up*L*.035]; F+=[(i0,i0+1,i0+6),(i0+1,i0+2,i0+6),(i0+2,i0+3,i0+6),(i0+3,i0+4,i0+6),(i0+4,i0+5,i0+6),(i0+5,i0,i0+6)]
        me=bpy.data.meshes.new('leaf'); me.from_pydata(V,[],F); obj(me,'leaf' if k%3 else 'leaf2',smooth=True,parent=P)
desk()
def bench(n):
    w=.58
    box(n*w+.02,.06,.05,'chrome',0,.02,.33,.01)
    for s in(-1,1): 
        x=s*(n*w/2-.28); box(.05,.05,.3,'chrome',x,.02,.03,.01); box(.05,.52,.03,'chrome',x,.02,0,.01)
    for k in range(n):
        x=(k-(n-1)/2)*w; box(.52,.5,.085,'fabric',x,-.03,.40,.035,(.05,0,0),4); box(.52,.075,.46,'fabric',x,.255,.49,.034,(-.2,0,0),4); box(.42,.3,.02,'chrome',x,.0,.375,.006)
    for k in range(n+1): x=(k-n/2)*w; box(.035,.34,.025,'oak',x,.02,.64,.01); box(.022,.03,.28,'chrome',x,.16,.36,.004)
for x,y,rz in ((6.3,.72,180),(9.5,.72,180),(6.3,2.75,180),(9.5,2.75,180)): at(x,y,rz); bench(4)
home(); 
for x,y in ((7.9,.7),(7.9,2.72)): cyl(.26,.26,.025,'oak',x,y,.46,bev=.006); cyl(.02,.02,.44,'chrome',x,y,.02); cyl(.16,.16,.015,'chrome',x,y,0)
box(.2,.27,.012,'paper',7.86,.7,.486,.0,(0,0,.3)); box(.2,.27,.01,'sage',7.95,2.74,.486,.0,(0,0,-.4))
at(12.0,.6); pot(.24,.42,1.1,18); at(4.35,.6); pot(.22,.38,1.0,18); at(13.55,5.9); pot(.24,.42,1.2,20); home()
box(.32,.34,1.12,'white',13.7,5.05,0,.03); cyl(.13,.13,.34,'frost',13.7,5.05,1.13,bev=.03); box(.02,.2,.12,'dark',13.535,5.05,.78,.005) # máy nước
box(.03,.5,.72,'oak',13.985,5.75,1.3,.004)
# ---------- Phòng khám ----------
def bed(m='vinyl',L=1.9):
    box(.68,L,.09,m,0,0,.62,.035,seg=4); box(.68,.36,.07,m,0,L/2-.2,.70,.03,(.18,0,0),4); box(.5,L*.72,.004,'paper',0,-.12,.711)
    box(.6,L-.12,.05,'white',0,0,.56,.01)
    for sx in(-1,1):
        for sy in(-1,1): box(.045,.045,.56,'chrome',sx*.27,sy*(L/2-.16),0,.006)
    box(.52,L-.4,.02,'chrome',0,0,.2,.004)
def workdesk():
    box(1.5,.7,.035,'oak',0,0,.72,.006); box(.03,.62,.72,'white',-.7,0,0); box(.42,.6,.66,'white',.5,0,.04,.006); [box(.36,.012,.012,'chrome',.5,-.306,z,.003) for z in(.2,.4,.58)]
    box(.6,.03,.36,'black',-.12,.16,.90,.008); box(.05,.05,.16,'black',-.12,.18,.755); box(.24,.18,.012,'black',-.12,.17,.755,.004); plane(.57,.32,'s_screen',-.12,.143,.92,0); box(.44,.15,.018,'dark',-.12,-.1,.757,.005); box(.21,.3,.012,'paper',.42,-.06,.757,0,(0,0,.15)); cyl(.035,.03,.1,'white',.32,.22,.755)
def stool(m='blue'): cyl(.18,.18,.07,m,0,0,.46,bev=.02); cyl(.025,.025,.42,'chrome',0,0,.05); [box(.24,.035,.025,'chrome',.12*math.cos(a),.12*math.sin(a),.04,.006,(0,0,a)) for a in[k*2*math.pi/5 for k in range(5)]]; [ball(.025,'black',.23*math.cos(a),.23*math.sin(a),.027) for a in[k*2*math.pi/5 for k in range(5)]]
def basin():
    box(1.2,.5,.84,'white',0,0,.04,.006); box(1.24,.53,.035,'white',0,-.01,.88,.008); [box(.012,.012,.6,'chrome',s*.04,-.262,.2,.003) for s in(-1,1)]; cyl(.19,.16,.09,'white',-.28,-.02,.915,bev=.01); tube([(-.28,.16,.91),(-.28,.16,1.14),(-.28,.10,1.2),(-.28,.02,1.14)],.012,'chrome')
    box(1.2,.32,.62,'white',0,.09,1.55,.006); box(.006,.33,.6,'steel',0,.085,1.56); box(.24,.1,.2,'white',.42,.2,1.1,.01); box(.1,.09,.2,'frost',.16,.2,1.12,.01)
def trolley(): 
    for z in(.18,.5,.82): box(.5,.38,.02,'steel',0,0,z,.005)
    for sx in(-1,1):
        for sy in(-1,1): cyl(.011,.011,.9,'chrome',sx*.235,sy*.175,.05); ball(.035,'black',sx*.235,sy*.175,.035)
def window(x):
    box(1.76,.06,.05,'white',x,0,1.0,.006)
for i,x0 in enumerate(RX):
    grp('roomF'); yb=D+RD+.27; at(x0,D+.15)
    # khung cửa sổ sáng phía sau
    box(1.7,.03,1.25,'light',1.6,4.35,1.05); GROUPS['roomF'].pop(); o=bpy.context.scene.collection.objects[-1]; o.name='win%d'%i; GROUPS.setdefault('win',[]).append(o)
    for z in [1.07+k*.062 for k in range(20)]: box(1.68,.045,.004,'white',1.6,4.28,z,0,(.5,0,0))
    [box(.05,.08,1.32,'white',1.6+s*.87,4.31,1.01,.004) for s in(-1,1)]; [box(1.8,.09,.05,'white',1.6,4.31,z,.004) for z in(1.0,2.3)]
    base=P.copy()
    def pl(x,y,rz=0,z=0):
        global P; P=base@Matrix.Translation((x,y,z))@Matrix.Rotation(math.radians(rz),4,'Z')
    pl(.42,2.1,90); workdesk(); pl(1.15,2.0,75); officechair(); pl(1.25,1.15); stool()
    pl(.85,.33,180) if False else pl(.95,4.02); 
    pl(2.72,.42,-90) if False else None
    if i!=2: pl(2.78,2.9); bed('vinyl' if i!=1 else 'sage',1.9 if i!=1 else 1.55)
    if i==0:
        pl(2.02,3.75); cyl(.2,.22,.03,'black',0,0,0); cyl(.012,.012,1.1,'chrome',0,0,.03); box(.17,.06,.3,'white',0,-.02,1.08,.012); box(.135,.006,.2,'dark',0,-.052,1.14,.004); tube([(.06,-.02,1.1),(.14,-.06,.8),(.1,-.05,.62),(.02,-.05,.75)],.009,'black') # máy đo huyết áp
        pl(2.05,2.2,0); trolley(); box(.36,.28,.1,'white',0,0,.84,.015); box(.34,.03,.26,'white',0,.1,.94,.012,(-.2,0,0)); q=plane(.3,.21,'s_ecg',0,.077,.97,0); q.matrix_world=q.matrix_world@Matrix.Rotation(-.2,4,'X')
        pl(.015,3.05,90); plane(.62,.868,'s_poster1',0,0,1.2,0)
    if i==1:
        pl(.015,3.2,90); plane(.34,1.417,'s_height',0,0,.62,0); pl(2.35,3.85); box(.42,.42,.05,'white',0,0,0,.015); cyl(.018,.018,1.0,'chrome',0,.18,.05); box(.2,.05,.13,'white',0,.17,1.05,.012)
        pl(1.75,3.6); box(.8,.5,.03,'oak',0,0,.42,.012); [box(.04,.04,.42,'oak',a*.36,b*.2,0,.006) for a in(-1,1) for b in(-1,1)]
        for k,(a,b,c,m) in enumerate(((-.2,.05,0,'sand'),(-.1,.06,0,'sage'),(-.15,.05,.085,'vinyl'),(.18,-.08,0,'oak'))): box(.08,.08,.08,m,a,b,.451+c,.006,(0,0,k*.4))
        pl(1.75,3.0); [box(.28,.28,.03,'sage',s*.24,0,.26,.012) and [box(.03,.03,.26,'oak',s*.24+a*.11,b*.11,0,.004) for a in(-1,1) for b in(-1,1)] for s in(-1,1)]
        pl(2.78,2.05); 
    if i==2:
        pl(2.35,2.75,0); cyl(.32,.34,.05,'white',0,0,0,bev=.01); cyl(.1,.1,.4,'chrome',0,0,.05); box(.58,.56,.13,'vinyl',0,0,.46,.05,seg=4); box(.56,.14,.74,'vinyl',0,.33,.56,.055,(-.22,0,0),4); box(.3,.1,.22,'vinyl',0,.475,1.17,.045,(-.22,0,0),4); [box(.07,.42,.05,'dark',s*.34,.0,.74,.018) and box(.04,.05,.26,'white',s*.34,.14,.5,.008) for s in(-1,1)]; box(.42,.1,.44,'vinyl',0,-.33,.12,.04,(.35,0,0),4); box(.4,.24,.03,'steel',0,-.5,.08,.008)
        pl(2.95,3.6,-55); box(.75,.5,.86,'white',0,0,.05,.02); box(.72,.47,.02,'steel',0,0,.92,.006); [cyl(.02,.016,.16,'chrome',-.25+k*.09,-.12,.93) for k in range(5)]; cyl(.02,.02,.7,'chrome',.25,.15,.92); box(.52,.04,.34,'black',.18,.13,1.38,.01); plane(.49,.31,'s_ecg',.18,.108,1.395,0); tube([(-.34,-.1,.95),(-.45,-.35,.8),(-.2,-.42,.6),(0,-.27,.7)],.011,'black')
        pl(.015,3.05,90); plane(.62,.868,'s_poster2',0,0,1.2,0)
    if i==3:
        pl(2.02,3.3); [box(.26,.04,.03,'white',.13*math.cos(a),.13*math.sin(a),.05,.008,(0,0,a)) for a in[k*2*math.pi/5 for k in range(5)]]; cyl(.018,.018,1.15,'white',0,0,.06); tube([(0,0,1.2),(.05,-.05,1.5),(.3,-.15,1.52),(.52,-.25,1.3)],.014,'white')
        me=bpy.data.meshes.new('ring'); b=bmesh.new(); bmesh.ops.create_circle(b,segments=8,radius=.022); bmesh.ops.rotate(b,verts=b.verts,matrix=Matrix.Rotation(math.pi/2,3,'X')); bmesh.ops.translate(b,verts=b.verts,vec=(.12,0,0)); bmesh.ops.spin(b,geom=b.edges[:]+b.verts[:],axis=(0,0,1),cent=(0,0,0),steps=40,angle=2*math.pi); bmesh.ops.remove_doubles(b,verts=b.verts,dist=.0005); b.to_mesh(me); b.free(); obj(me,'white',(.56,-.28,1.24),(.25,.15,0),True,P); me=bpy.data.meshes.new('lens'); b=bmesh.new(); bmesh.ops.create_circle(b,cap_ends=True,segments=32,radius=.105); b.to_mesh(me); b.free(); obj(me,'led',(.56,-.28,1.24),(math.pi+.25,.15,0),parent=P)
        pl(2.05,2.15); trolley(); box(.34,.26,.2,'white',0,0,.84,.02); plane(.2,.12,'s_ecg',0,-.133,.88,0); tube([(.15,-.1,.95),(.28,-.2,.8),(.2,-.24,.62)],.01,'black')
        pl(.015,3.05,90); plane(.62,.868,'s_poster3',0,0,1.2,0)
    pl(.62,3.98); basin() if i in(0,1,2,3) else None
    # rèm cuốn quanh giường
    if i in(0,3):
        P=base; n=46; V=[];F=[]
        for k in range(n+1):
            yy=3.98-k*.0125*1.0; xx=2.28+.035*math.sin(k*1.15); V+=[(xx,yy,.35),(xx,yy,2.2)]
            if k: F.append((2*k-2,2*k,2*k+1,2*k-1))
        me=bpy.data.meshes.new('cur'); me.from_pydata(V,[],F); obj(me,'curtain',smooth=True,parent=P); tube([(2.28,4.1,2.24),(2.28,3.0,2.24),(2.28,1.75,2.24)],.012,'chrome')
    pl(3.05,.35,0); cyl(.13,.15,.42,'white',0,0,0,bev=.01); cyl(.14,.14,.03,'dark',0,0,.42)
home()
# ---------- UV vật liệu theo mét ----------
def uvs():
    for g,l in GROUPS.items():
        for o in l:
            if o.get('keepuv'): continue
            me=o.data; m=me.materials[0]; s=m.get('scale',1); u=me.uv_layers.get('UVMap') or me.uv_layers.new(name='UVMap'); off=random.random()*3 if m.name=='oak' else 0; mw=o.matrix_world; ex=[max((mw.to_3x3()@v.co)[k] for v in me.vertices)-min((mw.to_3x3()@v.co)[k] for v in me.vertices) for k in range(3)] if me.vertices else [0]*3; long=ex.index(max(ex))
            for p in me.polygons:
                n=(mw.to_3x3()@p.normal); ax=max(range(3),key=lambda k:abs(n[k])); a,b=[k for k in range(3) if k!=ax]
                if m.name=='oak' and a==long: a,b=b,a
                for li in p.loop_indices: c=mw@me.vertices[me.loops[li].vertex_index].co; u.data[li].uv=(c[a]*s+off,c[b]*s+off)
uvs()
# ---------- Ánh sáng ----------
w=bpy.data.worlds.new('w'); SC.world=w; nt=w.node_tree
if nt is None: w.use_nodes=True; nt=w.node_tree
bg=nt.nodes.get('Background') or nt.nodes.new('ShaderNodeBackground'); bg.inputs[0].default_value=(.80,.90,1,1); bg.inputs[1].default_value=2.4
su=bpy.data.lights.new('sun','SUN'); su.energy=6; su.angle=.03; su.color=(1,.93,.83); so=bpy.data.objects.new('sun',su); so.rotation_euler=(math.radians(52),0,math.radians(-28)); SC.collection.objects.link(so)
def area(n,x,y,z,a,b,e,rot,c=(1,1,1)):
    l=bpy.data.lights.new(n,'AREA'); l.shape='RECTANGLE'; l.size=a; l.size_y=b; l.energy=e; l.color=c; o=bpy.data.objects.new(n,l); o.location=(x,y,z); o.rotation_euler=rot; o.visible_camera=False; SC.collection.objects.link(o)
area('south',7,-.25,1.6,13.6,2.2,560,(math.radians(90),0,0),(.86,.93,1))
for i,x in enumerate(RX): area('rw%d'%i,x+1.6,D+RD+.0,1.7,1.6,1.2,42,(math.radians(-90),0,0),(.88,.94,1))
area('fill',7,3.3,2.9,11,4,150,(0,0,0),(1,.98,.95))
cam=bpy.data.objects.new('cam',bpy.data.cameras.new('cam')); SC.collection.objects.link(cam); SC.camera=cam
def look(a,b,fov): cam.location=a; cam.rotation_euler=(Vector(b)-Vector(a)).to_track_quat('-Z','Y').to_euler(); cam.data.angle=math.radians(fov); cam.data.clip_start=.03
R=D+.15
VIEWS={'hero':((11.9,2.05,1.62),(3.2,4.55,1.28),64),'desk':((5.9,2.2,1.55),(1.6,3.35,1.2),58),'wait':((4.1,5.6,1.62),(9.4,1.2,.78),62),'pay':((3.75,3.35,1.62),(2.2,4.35,1.08),52),'aerial':((7,3.2,20),(7,5.45,0),44)}
for i,x in enumerate(RX): VIEWS['room%d'%(i+1)]=((x+2.45,R+.1,1.58),(x+1.42,R+3.6,.95),70)
SC.render.engine='CYCLES'; c=SC.cycles; c.use_denoising=True; c.max_bounces=8; c.diffuse_bounces=5; c.glossy_bounces=4; c.transmission_bounces=6; c.sample_clamp_indirect=6; c.use_adaptive_sampling=True; c.adaptive_threshold=.03; c.caustics_reflective=c.caustics_refractive=False
SC.view_settings.view_transform='AgX'; SC.view_settings.look='AgX - Medium High Contrast'; SC.view_settings.exposure=-.8
def shot(name,path,w=1400,h=900,spp=96):
    look(*VIEWS[name]); SC.render.resolution_x=w; SC.render.resolution_y=h; c.samples=spp; al=name=='aerial'
    for g in('ceil','glass'): 
        for o in GROUPS[g]: o.hide_render=al
    SC.render.film_transparent=al; SC.render.image_settings.file_format='PNG'; SC.render.filepath=path; bpy.ops.render.render(write_still=True)

import time,sys; import numpy as np
src=open('scene.py').read().replace("os.path.abspath(__file__)","os.path.abspath('scene.py')"); exec(src)
SIZE={'ceil':512,'lobbyF':3072,'shell':2048,'roomF':2048}
# phòng 2–4 đóng cửa trên bản web nên chỉ cần đồ đạc phòng 1
for g in ('roomF','win'):
    for o in list(GROUPS[g]):
        if o.matrix_world.translation.x+sum(v[0] for v in o.bound_box)/8*(1 if o.matrix_world.translation.length<.01 else 0)>RX[1]-.1: GROUPS[g].remove(o); bpy.data.objects.remove(o)
def join(n,l):
    bpy.ops.object.select_all(action='DESELECT'); 
    for o in l:o.select_set(True)
    bpy.context.view_layer.objects.active=l[0]; bpy.ops.object.join(); o=bpy.context.view_layer.objects.active; o.name=n; bpy.ops.object.transform_apply(location=True,rotation=True,scale=True); return o
SC.cycles.diffuse_bounces=4; SC.cycles.max_bounces=5
J={n:join(n,GROUPS[n]) for n in SIZE}
SC.cycles.use_adaptive_sampling=False
for n,o in J.items():
    t=time.time(); me=o.data; u=me.uv_layers.new(name='LM'); me.uv_layers.active=u; bpy.ops.object.select_all(action='DESELECT'); o.select_set(True); bpy.context.view_layer.objects.active=o
    bpy.ops.object.mode_set(mode='EDIT'); bpy.ops.mesh.select_all(action='SELECT'); bpy.ops.uv.smart_project(angle_limit=math.radians(60),island_margin=.0012 if n!='shell' else .002,area_weight=0,correct_aspect=True,scale_to_bounds=False); bpy.ops.object.mode_set(mode='OBJECT')
    if len(sys.argv)>2 and n not in sys.argv[2:]: me.uv_layers.active=me.uv_layers['UVMap']; me.uv_layers['UVMap'].active_render=True; continue
    im=bpy.data.images.new('lm_'+n,SIZE[n],SIZE[n],float_buffer=True,alpha=True)
    for m in me.materials:
        nt=m.node_tree; k=nt.nodes.new('ShaderNodeTexImage'); k.image=im; k.name='BK'; nt.nodes.active=k; k.select=True
        for q in nt.nodes: q.select=q==k
    SC.cycles.samples=int(sys.argv[1]) if n!='ceil' else 64; SC.render.bake.margin=6; SC.render.bake.use_pass_color=False; SC.render.bake.use_pass_direct=True; SC.render.bake.use_pass_indirect=True
    bpy.ops.object.bake(type='DIFFUSE',pass_filter={'DIRECT','INDIRECT'},margin=6,use_clear=True)
    a=np.empty(SIZE[n]**2*4,np.float32); im.pixels.foreach_get(a); np.save(f'/tmp/lm_{n}.npy',a.reshape(SIZE[n],SIZE[n],4)[::-1]); print('BAKED',n,round(time.time()-t),float(np.percentile(a.reshape(-1,4)[:,:3],99)),flush=True)
    for m in me.materials: m.node_tree.nodes.remove(m.node_tree.nodes['BK'])
    me.uv_layers.active=me.uv_layers['UVMap']; me.uv_layers['UVMap'].active_render=True
bpy.ops.object.select_all(action='DESELECT')
for o in list(J.values())+GROUPS['glass']+GROUPS['win']+GROUPS['scr']: o.select_set(True)
bpy.ops.export_scene.gltf(filepath='/tmp/clinic.glb',use_selection=True,export_format='GLB',export_image_format='AUTO',export_apply=False,export_texcoords=True,export_normals=True,export_yup=True)
print('DONE',os.path.getsize('/tmp/clinic.glb'))

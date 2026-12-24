# Khử nhiễu lightmap, nén ảnh, gom thành thư mục model/
import oidn, numpy as np, json, os, subprocess, cv2, sys
S=4.0; out='../../web/public/model/'; dev=oidn.NewDevice(); oidn.CommitDevice(dev); maps=['shell','lobbyF','roomF','ceil']
for n in maps:
    a=np.load(f'/tmp/lm_{n}.npy'); c=a[...,:3].astype(np.float32); m=(a[...,3]>0).astype(np.float32) if a[...,3].min()<1 else (c.sum(-1)>0).astype(np.float32)
    # lấp vùng trống trước khi lọc để viền không bị tối
    k=(9,9); f=c.copy(); mm=m.copy()
    for _ in range(6): b=cv2.GaussianBlur(f*mm[...,None],k,3); q=cv2.GaussianBlur(mm,k,3); fill=b/np.maximum(q,1e-4)[...,None]; f=np.where(mm[...,None]>0,f,fill); mm=np.maximum(mm,(q>.02).astype(np.float32))
    e=np.clip(f/S,0,1); srgb=np.where(e<=.0031308,e*12.92,1.055*np.power(np.maximum(e,1e-6),1/2.4)-.055).astype(np.float32)
    srgb=np.ascontiguousarray(srgb); o=np.zeros_like(srgb); H,W=srgb.shape[:2]; F=oidn.NewFilter(dev,'RT'); oidn.SetSharedFilterImage(F,'color',srgb,oidn.FORMAT_FLOAT3,W,H); oidn.SetSharedFilterImage(F,'output',o,oidn.FORMAT_FLOAT3,W,H); oidn.CommitFilter(F); oidn.ExecuteFilter(F); print(n,oidn.GetDeviceError(dev))
    if n=='shell': # mảng tường sau quầy, sát dải đèn, còn lốm đốm: trung bình có che phần khuất
        y0,y1,x0,x1=718,1138,199,387; c0=o[y0:y1,x0:x1].copy(); g=(cv2.erode((c0.mean(-1)>.35).astype(np.uint8),np.ones((3,3),np.uint8))).astype(np.float32); a=cv2.GaussianBlur(c0*g[...,None],(0,0),6); q=cv2.GaussianBlur(g,(0,0),6); o[y0:y1,x0:x1]=np.where((g>0)[...,None],a/np.maximum(q,1e-4)[...,None],c0)
    cv2.imwrite(f'/tmp/lm-{n}.png',(np.clip(o,0,1)[...,::-1]*255+.5).astype(np.uint8))
    from PIL import Image; Image.open(f'/tmp/lm-{n}.png').save(out+f'lm-{n}.webp',quality=95,method=5)
subprocess.run(['npx','gltf-transform','optimize','/tmp/clinic.glb',out+'clinic.glb','--compress','quantize','--texture-compress','webp','--join','false','--flatten','false','--simplify','false','--palette','false','--instance','false','--prune-attributes','false'],cwd=os.path.dirname(os.path.abspath(__file__)),check=True)
b={f:os.path.getsize(out+f) for f in ['clinic.glb']+[f'lm-{n}.webp' for n in maps]}; json.dump({'maps':maps,'scale':S,'bytes':b},open(out+'info.json','w')); print(b)

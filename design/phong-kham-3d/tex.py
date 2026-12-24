import numpy as np
from PIL import Image, ImageFilter
r=np.random.default_rng(4)
def per(n,f,o=4,ax=1.0,ay=1.0): # nhiễu lặp được
    F=np.fft.fft2(r.normal(size=(n,n)));y,x=np.meshgrid(np.fft.fftfreq(n)*n,np.fft.fftfreq(n)*n,indexing='ij');k=np.hypot(x*ax,y*ay);a=1/(1+(k/f)**o);z=np.fft.ifft2(F*a).real;return (z-z.mean())/z.std()
n=1024
# gỗ sồi sáng, vân dọc theo trục v
warp=per(n,3,4,1,3);fine=per(n,160,3,1,34);mid=per(n,26,3,1,20);x=np.arange(n)/n
rings=np.sin(2*np.pi*(x[None,:]*9+warp*.55));t=.5+.13*rings+.10*mid+.09*fine
c1=np.array([176,136,96.]);c2=np.array([222,188,148.]);im=c1+(c2-c1)*np.clip(t,0,1)[...,None];pore=(per(n,200,3,1,24)>1.9)[...,None];im=np.where(pore,im*.86,im)
Image.fromarray(im.clip(0,255).astype('uint8')).save('tex/oak.jpg',quality=92)
# sàn terrazzo sáng
base=np.ones((n,n,3))*np.array([218,219,216.])+per(n,20,3)[...,None]*2.2
from PIL import ImageDraw
im=Image.fromarray(base.clip(0,255).astype('uint8'));d=ImageDraw.Draw(im)
pal=[(196,196,192),(182,184,183),(236,236,233),(205,196,184),(170,176,180),(228,224,216)]
for i in range(3400):
    cx,cy=r.uniform(0,n,2);s=r.choice([3,4,6,9],p=[.45,.3,.18,.07])*r.uniform(.7,1.3);k=r.integers(5,8);a=np.sort(r.uniform(0,2*np.pi,k));q=s*r.uniform(.6,1.1,k);c=pal[r.integers(6)]
    for ox in(-n,0,n):
        for oy in(-n,0,n):
            if -20<cx+ox<n+20 and -20<cy+oy<n+20:d.polygon([(cx+ox+u*np.cos(v),cy+oy+u*np.sin(v)) for u,v in zip(q,a)],fill=c)
im.filter(ImageFilter.GaussianBlur(.6)).save('tex/terrazzo.jpg',quality=92)
# vải bọc ghế
g=np.indices((512,512)).sum(0);w=((np.indices((512,512))[0]//4+np.indices((512,512))[1]//4)%2)*8-4;f=per(512,120,2)*5+w
Image.fromarray((np.array([62,112,143.])+f[...,None]).clip(0,255).astype('uint8')).save('tex/fabric.jpg',quality=90)

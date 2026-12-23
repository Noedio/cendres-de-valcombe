"""Scènes du launcher : le village et ses personnages, en blocs, rendus avec Cycles. Aucune texture de Mojang."""
import bpy, json, base64, math, os, sys, random, numpy as np
from mathutils import Vector
PERSOS=json.load(open(os.environ.get('PERSONNAGES','personnages.json')))
def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True); MATS.clear()
MATS={}
def image(nom,a):
    h,w=a.shape[:2]
    if a.shape[2]==3: a=np.dstack([a,np.ones((h,w))])
    im=bpy.data.images.new(nom,w,h,alpha=True); im.pixels.foreach_set(np.flipud(a).astype(np.float32).ravel()); im.pack(); return im
def mat(nom,im,emit=0,emitim=None,rough=.9,alpha=False,color=None):
    m=bpy.data.materials.new(nom); m.use_nodes=True; t=m.node_tree; b=t.nodes['Principled BSDF']; b.inputs['Roughness'].default_value=rough; b.inputs['Specular IOR Level'].default_value=.25
    if im:
        n=t.nodes.new('ShaderNodeTexImage'); n.image=im; n.interpolation='Closest'; t.links.new(n.outputs[0],b.inputs['Base Color'])
        if alpha: t.links.new(n.outputs[1],b.inputs['Alpha'])
        if emit and nom=='braise': t.links.remove(b.inputs['Base Color'].links[0]); b.inputs['Base Color'].default_value=(0,0,0,1); b.inputs['Specular IOR Level'].default_value=0
        if emit: t.links.new(n.outputs[0],b.inputs['Emission Color']); b.inputs['Emission Strength'].default_value=emit
    if color: b.inputs['Base Color'].default_value=(*color,1); 
    if color and emit: b.inputs['Emission Color'].default_value=(*color,1); b.inputs['Emission Strength'].default_value=emit
    return m
# ---------- textures en 16 pixels ----------
def h(c): return np.array([int(c[i:i+2],16)/255 for i in (0,2,4)])
def bruit(base,var,seed,n=16):
    r=np.random.RandomState(seed); a=np.tile(h(base),(n,n,1)); k=np.round(r.uniform(-1,1,(n,n))*2)/2*var; return np.clip(a+k[...,None],0,1)
def tex(nom):
    r=np.random.RandomState(abs(hash(nom))%999 if False else sum(map(ord,nom)))
    if nom=='crepi':
        a=bruit('d9cbb0',.03,1); 
        for _ in range(7): y,x=r.randint(0,15,2); a[y,x:x+2]*=.91
    elif nom=='poutre':   # bois debout
        a=bruit('5a3d28',.025,2); a[:,::4]*=.78; a[:,2::5]*=.92
    elif nom=='poutreh':
        return np.transpose(tex('poutre'),(1,0,2))
    elif nom=='planche':
        a=bruit('86603c',.025,3); a[3::4]*=.68; 
        for i in range(4): a[i*4:i*4+4,(i*7+3)%16]*=.75
    elif nom=='pierre':
        a=bruit('7d7c7f',.03,4); a[7]*=.68; a[15]*=.68; a[0:7,7]*=.68; a[8:15,15]*=.68; a[0]*=1.12; a[8]*=1.12
    elif nom=='pave':
        a=bruit('74747a',.04,5)
        for (y,x,hh,w) in [(0,0,5,7),(0,7,5,9),(5,0,6,4),(5,4,6,7),(5,11,6,5),(11,0,5,8),(11,8,5,8)]:
            a[y:y+hh,x:x+w]*=r.uniform(.82,1.12); a[y+hh-1,x:x+w]*=.62; a[y:y+hh,x+w-1]*=.62; a[y,x:x+w-1]*=1.12
    elif nom=='tuile':
        a=bruit('4d3440',.03,6)
        for i in range(4): a[i*4+3]*=.55; a[i*4]*=1.18; a[i*4:i*4+4,(i%2)*4::8]*=.7
    elif nom=='ardoise':
        a=bruit('3c4660',.03,6)
        for i in range(4): a[i*4+3]*=.55; a[i*4]*=1.18; a[i*4:i*4+4,(i%2)*4::8]*=.7
    elif nom=='herbe': a=bruit('4f7040',.06,7)
    elif nom=='terre': a=bruit('6b4d36',.05,8)
    elif nom=='feuille':
        a=bruit('3f5f38',.09,9); a=np.dstack([a,(r.uniform(0,1,(16,16))>.18)*1.])
    elif nom=='vitre':
        a=np.tile(h('ffb347'),(16,16,1)); a[2:14,2:14]=h('ffd27a'); a[5:11,5:11]=h('ffe6a8'); a[:,7:9]=h('4a3020'); a[7:9]=h('4a3020'); a[[0,15]]=h('4a3020'); a[:,[0,15]]=h('4a3020')
    elif nom=='vitren':
        a=np.tile(h('26334a'),(16,16,1)); a[2:7,2:5]=h('3a4c69'); a[:,7:9]=h('4a3020'); a[7:9]=h('4a3020'); a[[0,15]]=h('4a3020'); a[:,[0,15]]=h('4a3020')
    elif nom=='portehaut' or nom=='portebas':
        a=bruit('4b3324',.02,10); a[:,3::4]*=.7; a[2 if nom=='portehaut' else 12]=h('26262b'); 
        if nom=='portebas': a[3:5,12:14]=h('c79a45')
    elif nom=='cadran':
        n=48; a=bruit('d8c79c',.02,11,n); y,x=np.mgrid[:n,:n]-23.5; d=np.hypot(x,y); a=np.dstack([a,(d<23)*1.])
        a[d>20,:3]=h('b78a3c'); 
        for i in range(12):
            t=i*math.pi/6; 
            for q in np.linspace(14,18,9): 
                X=int(round(23.5+math.sin(t)*q-.5)); Y=int(round(23.5-math.cos(t)*q-.5)); a[Y:Y+2,X:X+2,:3]=h('3a2022')
        for t,L in ((-.09,15),(-.6,9)):
            for q in np.linspace(0,L,40):
                X=int(23.5+math.sin(t)*q-.5); Y=int(23.5-math.cos(t)*q-.5); a[Y:Y+2,X:X+2,:3]=h('3a2022')
    elif nom=='braise':
        a=bruit('f4590a',.05,12); a[r.uniform(0,1,(16,16))>.5]=h('ffb020')
    elif nom=='fer': a=bruit('33353b',.02,13)
    elif nom=='bache': a=bruit('8c2f33',.02,14); a[:,8:]=bruit('e2d5ba',.02,15)[:,8:]
    elif nom=='foin':
        a=bruit('c49a3c',.06,16); a[:,::3]*=.85; a[[4,5,11,12]]=h('8c3a2c')
    return a
def M(nom):
    if nom not in MATS:
        a=tex(nom); MATS[nom]=mat(nom,image(nom,a),emit={'vitre':VITRE,'braise':BRAISE}.get(nom,0),alpha=a.shape[2]==4)
    return MATS[nom]
VITRE=2.2; BRAISE=1.0
# ---------- blocs ----------
class Monde:
    def __init__(s): s.b={}; s.q={}
    def set(s,x,y,z,m): s.b[(x,y,z)]=m
    def boite(s,x0,y0,z0,x1,y1,z1,m):
        for x in range(x0,x1+1):
            for y in range(y0,y1+1):
                for z in range(z0,z1+1): s.b[(x,y,z)]=m
    def quad(s,m,P): s.q.setdefault(m,[]).append(P)
    def pave(s,x0,y0,z0,x1,y1,z1,m,faces=None):
        """Boîte de taille libre, textures à l'échelle des blocs."""
        P=[(x0,y0),(x1,y0),(x1,y1),(x0,y1)]
        for i in range(4):
            a,b=P[i],P[(i+1)%4]; w=math.hypot(b[0]-a[0],b[1]-a[1])
            s.quad(m,([(a[0],a[1],z0),(b[0],b[1],z0),(b[0],b[1],z1),(a[0],a[1],z1)],[(0,0),(w,0),(w,z1-z0),(0,z1-z0)]))
        s.quad(m,([(x0,y0,z1),(x1,y0,z1),(x1,y1,z1),(x0,y1,z1)],[(0,0),(x1-x0,0),(x1-x0,y1-y0),(0,y1-y0)]))
        s.quad(m,([(x0,y1,z0),(x1,y1,z0),(x1,y0,z0),(x0,y0,z0)],[(0,0),(x1-x0,0),(x1-x0,y1-y0),(0,y1-y0)]))
    def toit(s,x0,y0,x1,y1,z,m,axe='x',pignon='crepi',pas=.5):
        """Toit à deux pans en escalier (demi-blocs), débordant d'un demi-bloc."""
        if axe=='x': n=(y1-y0)
        else: n=(x1-x0)
        k=0; d=-.5
        while d<n/2:
            e=.5
            if axe=='x':
                for a,b in ((y0+d,y0+d+1),(y1-d-1,y1-d)): s.pave(x0-.5,a,z+k*.5,x1+.5,b,z+k*.5+.5,m)
                if d>=0:
                    for X in (x0,x1-1): s.pave(X+.02,y0+d+.5,z+k*.5-.5,X+.98,y1-d-.5,z+k*.5,pignon)
            else:
                for a,b in ((x0+d,x0+d+1),(x1-d-1,x1-d)): s.pave(a,y0-.5,z+k*.5,b,y1+.5,z+k*.5+.5,m)
                if d>=0:
                    for Y in (y0,y1-1): s.pave(x0+d+.5,Y+.02,z+k*.5-.5,x1-d-.5,Y+.98,z+k*.5,pignon)
            d+=.5; k+=1
    def objet(s):
        V={ (1,0,0):[(1,0,0),(1,1,0),(1,1,1),(1,0,1)],(-1,0,0):[(0,1,0),(0,0,0),(0,0,1),(0,1,1)],(0,1,0):[(1,1,0),(0,1,0),(0,1,1),(1,1,1)],(0,-1,0):[(0,0,0),(1,0,0),(1,0,1),(0,0,1)],(0,0,1):[(0,0,1),(1,0,1),(1,1,1),(0,1,1)]}
        for (x,y,z),m in s.b.items():
            for d,c in V.items():
                v=s.b.get((x+d[0],y+d[1],z+d[2]))
                if v and v!='feuille': continue
                s.quad(m,([(x+a,y+b,z+e) for a,b,e in c],[(0,0),(1,0),(1,1),(0,1)]))
        for m,Q in s.q.items():
            me=bpy.data.meshes.new(m); vs=[p for q in Q for p in q[0]]; me.from_pydata(vs,[],[list(range(i*4,i*4+4)) for i in range(len(Q))])
            u=me.uv_layers.new(); u.data.foreach_set('uv',[c for q in Q for t in q[1] for c in t]); me.materials.append(M(m)); bpy.context.scene.collection.objects.link(bpy.data.objects.new(m,me))
def maison(w,x,y,L,P,H,axe='x',toit='tuile',portes=(1,),fen=1.,seed=0,face='y0'):
    """Maison à colombages : soubassement de pierre, étage de crépi et de poutres."""
    r=random.Random(seed)
    x1,y1=x+L-1,y+P-1
    for X in range(x,x1+1):
        for Y in range(y,y1+1):
            bord=X in(x,x1) or Y in (y,y1)
            if not bord: continue
            coin=X in (x,x1) and Y in (y,y1)
            for z in range(H):
                m='pierre' if z==0 else 'crepi'
                if coin or (z>0 and ((X-x)%4==0 if Y in (y,y1) else (Y-y)%4==0)): m='poutre' if z else 'pierre'
                if z in (3,H-1) and z>0: m='poutreh'
                w.set(X,Y,z,m)
    for Y in (y,y1):
        for X in range(x+1,x1):
            if (X-x)%4==2:
                for z in ([1] if H>1 else [])+([4] if H>5 else []): 
                    w.set(X,Y,z,'vitre' if r.random()<fen else 'vitren')
    for X in (x,x1):
        for Y in range(y+1,y1):
            if (Y-y)%4==2:
                for z in ([1])+([4] if H>5 else []): w.set(X,Y,z,'vitre' if r.random()<fen else 'vitren')
    w.toit(x,y,x+L,y+P,H,toit,axe)
def arbre(w,x,y,H=5,s=0):
    r=random.Random(s); w.boite(x,y,0,x,y,H,'poutre')
    for a in range(-2,3):
        for b in range(-2,3):
            for c in range(H-2,H+2):
                R=2 if c<H else 1
                if abs(a)<=R and abs(b)<=R and not (abs(a)==R and abs(b)==R and r.random()<.7) and (x+a,y+b,c) not in w.b: w.set(x+a,y+b,c,'feuille')
def lanterne(w,x,y,z=0,force=60,poteau=2):
    if poteau: w.pave(x+.4,y+.4,z,x+.6,y+.6,z+poteau,'poutre')
    z+=poteau; w.pave(x+.32,y+.32,z,x+.68,y+.68,z+.06,'fer'); w.pave(x+.36,y+.36,z+.06,x+.64,y+.64,z+.42,'braise'); w.pave(x+.3,y+.3,z+.42,x+.7,y+.7,z+.5,'fer')
    if force: lampe((x+.5,y+.5,z+.9),force,(1,.62,.28),.12)
def lampe(p,W,c,r=.1):
    l=bpy.data.lights.new('l','POINT'); l.energy=W; l.color=c; l.shadow_soft_size=r; o=bpy.data.objects.new('l',l); o.location=p; bpy.context.scene.collection.objects.link(o); return o
def soleil(e,c,rot,ang=.01):
    l=bpy.data.lights.new('s','SUN'); l.energy=e; l.color=c; l.angle=ang; o=bpy.data.objects.new('s',l); o.rotation_euler=rot; bpy.context.scene.collection.objects.link(o)
# ---------- personnages ----------
U=[('tete',(0,28,0),(8,8,8),0,0),('corps',(0,18,0),(8,12,4),16,16),('bd',(6,18,0),(4,12,4),40,16),('bg',(-6,18,0),(4,12,4),32,48),('jd',(2,6,0),(4,12,4),0,16),('jg',(-2,6,0),(4,12,4),16,48)]
SUR={'tete':(32,0),'corps':(16,32),'bd':(40,32),'bg':(48,48),'jd':(0,32),'jg':(0,48)}
def png(nom,d):
    if nom in bpy.data.images: return bpy.data.images[nom]
    f=f'px/{nom}.png'; os.makedirs('px',exist_ok=True); open(f,'wb').write(base64.b64decode(d.split(',')[1])); im=bpy.data.images.load(f); im.name=nom; im.pack(); return im
def boite(u,v,l,h_,p,e):
    x,y,z=l/2+e,h_/2+e,p/2+e; F=[]
    def f(q,a,b,w,k): a+=.02;b+=.02;w-=.04;k-=.04; F.append((q,[(a,b),(a+w,b),(a+w,b+k),(a,b+k)]))
    f([(x,y,-z),(-x,y,-z),(-x,-y,-z),(x,-y,-z)],u+p,v+p,l,h_); f([(-x,y,z),(x,y,z),(x,-y,z),(-x,-y,z)],u+2*p+l,v+p,l,h_)
    f([(x,y,z),(x,y,-z),(x,-y,-z),(x,-y,z)],u,v+p,p,h_); f([(-x,y,-z),(-x,y,z),(-x,-y,z),(-x,-y,-z)],u+p+l,v+p,p,h_)
    f([(x,y,z),(-x,y,z),(-x,y,-z),(x,y,-z)],u+p,v,l,p); f([(x,-y,z),(-x,-y,z),(-x,-y,-z),(x,-y,-z)],u+p+l,v,l,p); return F
def perso(role,pos,cap=0,pose={},echelle=.94/16,skin=None):
    """pose : membre -> (rx,ry,rz) en degrés, autour de l'épaule, de la hanche ou du cou."""
    D=PERSOS[role]; r=bpy.data.objects.new(role,None); bpy.context.scene.collection.objects.link(r); r.location=pos; r.rotation_euler=(0,0,math.radians(cap)); r.scale=(echelle,)*3; objs=[]
    ms=mat(role,png('skin_'+role,D['skin']),alpha=True)
    conv=lambda p:(p[0],-p[2],p[1])
    piv={}
    for n,c,(l,h_,p),u,v in U:
        ha=(c[0],22,0) if n[0]=='b' else (c[0],12,0) if n[0]=='j' else (0,24,0)
        e=bpy.data.objects.new(n,None); bpy.context.scene.collection.objects.link(e); e.parent=r; e.location=conv(ha); a=pose.get(n,(0,0,0)); e.rotation_euler=[math.radians(q) for q in a]; piv[n]=e
        F=boite(u,v,l,h_,p,0)+boite(*SUR[n],l,h_,p,.5 if n=='tete' else .27)
        me=bpy.data.meshes.new(n); o=(c[0]-ha[0],c[1]-ha[1],c[2]); me.from_pydata([conv((q[0]+o[0],q[1]+o[1],q[2]+o[2])) for f in F for q in f[0]],[],[list(range(i*4,i*4+4)) for i in range(len(F))])
        me.uv_layers.new().data.foreach_set('uv',[k for f in F for (a_,b_) in f[1] for k in (a_/64,1-b_/64)]); me.materials.append(ms); ob=bpy.data.objects.new(n,me); ob.parent=e; bpy.context.scene.collection.objects.link(ob); objs.append(ob)
    for n,b,o in (('tete','tete',(0,0,0)),('droite','bd',(0,-9,0)),('gauche','bg',(0,-9,0))):
        d=D.get(n)
        if not isinstance(d,dict): continue
        P=np.array(d['p']).reshape(-1,3)+o; T=np.array(d['u']).reshape(-1,2); T[:,1]=1-T[:,1]
        me=bpy.data.meshes.new(n); me.from_pydata([conv(p) for p in P],[],[list(range(i*4,i*4+4)) for i in range(len(P)//4)]); me.uv_layers.new().data.foreach_set('uv',T.ravel()); me.materials.append(mat(role+n,png(f'{role}_{n}',d['t']),alpha=True)); ob=bpy.data.objects.new(n,me); ob.parent=piv[b]; bpy.context.scene.collection.objects.link(ob); objs.append(ob)
    return objs
def ombre_seule(objs):
    for o in objs: o.visible_camera=False; o.visible_diffuse=False; o.visible_glossy=False
def sans_ombre(objs):
    for o in objs: o.visible_shadow=False
def ciel(haut,bas,force):
    s=bpy.context.scene; w=bpy.data.worlds.new('w'); s.world=w; w.use_nodes=True; t=w.node_tree; bg=t.nodes['Background']; g=t.nodes.new('ShaderNodeTexGradient'); g.gradient_type='LINEAR'; c=t.nodes.new('ShaderNodeTexCoord'); mp=t.nodes.new('ShaderNodeMapping'); mp.inputs['Rotation'].default_value=(0,math.radians(90),0)
    sep=t.nodes.new('ShaderNodeSeparateXYZ'); t.links.new(c.outputs['Generated'],sep.inputs[0]); r=t.nodes.new('ShaderNodeValToRGB'); r.color_ramp.elements[0].color=(*bas,1); r.color_ramp.elements[1].color=(*haut,1); r.color_ramp.elements[0].position=0.0; r.color_ramp.elements[1].position=.45
    t.links.new(sep.outputs[2],r.inputs[0]); t.links.new(r.outputs[0],bg.inputs[0]); bg.inputs[1].default_value=force
def camera(p,vers,focale=35,dec=(0,0)):
    c=bpy.data.cameras.new('c'); c.lens=focale; c.shift_x,c.shift_y=dec; o=bpy.data.objects.new('c',c); o.location=p; o.rotation_euler=(Vector(vers)-Vector(p)).to_track_quat('-Z','Y').to_euler(); bpy.context.scene.collection.objects.link(o); bpy.context.scene.camera=o
def rendre(f,l,h_,n=64,fond=False,expo=0):
    s=bpy.context.scene; s.render.engine='CYCLES'; s.cycles.device='CPU'; s.cycles.samples=n; s.cycles.use_denoising=True; s.cycles.max_bounces=5; s.cycles.transparent_max_bounces=12; s.cycles.sample_clamp_indirect=4
    s.render.resolution_x=l; s.render.resolution_y=h_; s.render.film_transparent=fond; s.view_settings.view_transform='Khronos PBR Neutral'; s.view_settings.exposure=expo; s.render.filepath=f; s.render.image_settings.file_format='PNG'; bpy.ops.render.render(write_still=True)

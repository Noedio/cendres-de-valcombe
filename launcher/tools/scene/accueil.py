import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__))); from village import *
def feu(l,h_,n,f):
    reset(); w=village(); 
    for x,y in ((-13,3),(-5,14),(-13,24),(-5,32)): lanterne(w,x,y,0,45,2)
    w.objet(); s=bpy.context.scene
    ciel((.006,.014,.045),(.035,.055,.12),1.0); soleil(.55,(.50,.66,1),(math.radians(50),0,math.radians(-55)))
    # le groupe, tourné vers le feu
    F=(9.6,-.2)
    G=[('sonneur',(6.60,1.70),{'bd':(-70,0,-10),'bg':(-62,0,10),'tete':(4,0,0)}),('aubergiste',(7.50,3.10),{'bd':(-25,0,0),'tete':(0,0,-8)}),('fleuriste',(8.75,2.60),{'bg':(-25,0,0),'tete':(0,0,16)}),('commere',(10.30,2.90),{'bg':(-30,0,0),'tete':(0,0,-6)}),('astrologue',(11.90,3.00),{'bd':(-15,0,0),'tete':(0,0,12)}),('templier',(13.10,1.90),{'bg':(-12,0,0),'tete':(0,0,8)})]
    for r,(x,y),po in G:
        c=math.degrees(math.atan2(F[1]-y,F[0]-x))-90   # -z du modèle devient +y : 0 = regarde vers +y
        o=perso(r,(x,y,0),c,po)
        if r=='commere':
            sans_ombre(o); ombre_seule(perso('goule',(x+.1,y+.1,-.1),c,{'bd':(-10,-50,0),'bg':(-10,55,0)},echelle=1.02/16))
    # le feu
    k=Monde()
    for d in (-.32,.12): k.pave(F[0]+d,F[1]-.5,0,F[0]+d+.22,F[1]+.5,.2,'poutre'); k.pave(F[0]-.5,F[1]+d,.2,F[0]+.5,F[1]+d+.22,.4,'poutre')
    r=random.Random(3)
    for i in range(16):
        X,Y=r.uniform(-.3,.2),r.uniform(-.3,.2); H=.75-1.3*(X*X+Y*Y)**.5+r.uniform(0,.45); k.pave(F[0]+X,F[1]+Y,.3,F[0]+X+.125,F[1]+Y+.125,.3+max(.2,H),'braise')
    for i in range(38): X,Y,Z=r.gauss(0,.55),r.gauss(0,.4),r.uniform(1,4.2); q=.03; k.pave(F[0]+X,F[1]+Y,Z,F[0]+X+q,F[1]+Y+q,Z+q,'braise')
    n0=set(bpy.data.objects); k.objet()
    for o_ in set(bpy.data.objects)-n0: o_.visible_shadow=False
    lampe((F[0],F[1],.8),700,(1,.50,.20),.09)
    # lune et étoiles
    r=random.Random(8)
    et=Monde()
    for i in range(170): 
        x=r.uniform(-130,60); z=r.uniform(12,95); q=r.choice([.16,.16,.24,.34]); et.quad('etoile',([(x,150,z),(x+q,150,z),(x+q,150,z+q),(x,150,z+q)],[(0,0),(1,0),(1,1),(0,1)]))
    monde.MATS['etoile']=mat('etoile',None,emit=2.2,color=(.8,.88,1)); monde.MATS['lune']=mat('lune',image('lune',tex_lune()),emit=.75)
    et.quad('lune',([(-62,140,60),(-51,140,60),(-51,140,71),(-62,140,71)],[(0,0),(1,0),(1,1),(0,1)])); et.objet()
    camera((4.0,-7.0,1.75),(7.0,5,2.9),25); rendre(f,l,h_,n,expo=.55)
def tex_lune():
    a=bruit('dfe4ee',.03,3,8); a[2:4,1:3]*=.8; a[5,4:7]*=.82; a[1,5]*=.8; return a

def nuit(l,h_,n,f):
    reset(); w=village(1.4,.12)
    for x,y in ((-13,3),(-5,14),(-13,24)): lanterne(w,x,y,0,0,2)
    w.objet(); ciel((.008,.018,.055),(.05,.085,.17),1.3); soleil(2.2,(.42,.60,1),(math.radians(52),0,math.radians(-38)),.02)
    camera((4.0,-7.0,1.75),(7.0,5,2.9),25); rendre(f,l,h_,n,expo=.3)
def jour(l,h_,n,f):
    reset(); w=village(0,0); w.objet(); ciel((.16,.36,.78),(.62,.76,.92),.9); soleil(3.6,(1,.90,.74),(math.radians(48),0,math.radians(-38)),.01)
    camera((4.0,-7.0,1.75),(7.0,5,2.9),25); rendre(f,l,h_,n,expo=-.1)
if __name__=='__main__': a=sys.argv; globals()[a[5]](int(a[1]),int(a[2]),int(a[3]),a[4])

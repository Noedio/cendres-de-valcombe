"""Six villageois ordinaires, sans signe de leur rôle : la partie d'essai du launcher les montre avant la révélation."""
import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__))); import monde; from monde import *
def peau(peau_,chev,haut,bas,yeux,long_=False,tablier=None,barbe=False,seed=0):
    r=np.random.RandomState(seed); a=np.zeros((64,64,4))
    def p(x,y,w,h_,c,v=.03): k=np.round(r.uniform(-1,1,(h_,w))*2)/2*v; a[y:y+h_,x:x+w,:3]=np.clip(h(c)+k[...,None],0,1); a[y:y+h_,x:x+w,3]=1
    # tête
    p(0,8,32,8,peau_); p(8,0,16,8,chev); p(16,0,8,8,peau_)
    p(0,8,32,3,chev); p(24,8,8,8 if long_ else 6,chev); p(0,8,3,6,chev); p(21,8,3,6,chev); p(8,11,1,1,chev); p(15,11,1,1,chev); p(11,11,2,1,chev)
    if long_: p(0,8,5,8,chev); p(19,8,5,8,chev); p(8,11,1,4,chev); p(15,11,1,4,chev)
    for x in (9,13): a[12,x+(0 if x==9 else 1),:3]=1; a[12,x+(1 if x==9 else 0),:3]=h(yeux)
    p(11,13,2,1,peau_,0); a[13,11:13,:3]*=.86; a[14,11:13,:3]=h('b5605a')
    if long_: p(4,8,4,8,chev); p(20,14,1,4,chev); p(27,14,1,4,chev)
    if barbe: p(8,14,8,2,chev); p(9,13,1,1,chev); p(14,13,1,1,chev); a[14,11:13,:3]=h(peau_)*.6
    # corps
    p(16,16,24,16,haut); p(16,28,24,1,'4a3322',.01); p(20,20,8,1,'e8dfca',.02); p(23,20,2,2,peau_); 
    if tablier: p(21,23,6,9,tablier)
    for x,y in ((40,16),(32,48)): p(x,y,16,16,haut); p(x,y+12,16,4,peau_); p(x+8,y,4,4,peau_)
    for x,y in ((0,16),(16,48)): p(x,y,16,16,bas); p(x,y+13,16,3,'33261f'); p(x+8,y,4,4,'33261f')
    return a
V={'josephine':('e8b993','8a3f22','6e7f3e','5a4634','3c6b4a',True,'e6dcc4',False),'bastien':('d9a47c','3a2a20','8a5a32','40392f','4a3322',False,None,True),'dorian':('e3b48e','1f1c22','4c4a63','2f3040','43608c',False,None,False),'eloise':('c98d63','2b1c16','a24a55','6b4d3a','3a2a1c',True,None,False),'clemence':('f0c9a6','d9b35a','3f6f86','4b4a55','4f7fae',True,'d8cfb8',False),'aurore':('e9bd98','b9b4ad','74583d','4d5a45','5a6a58',False,None,False)}
def rendre_villageois(noms):
    import portraits
    for i,n in enumerate(V):
        if n not in noms: continue
        a=peau(*V[n],seed=i+1); reset(); f=f'px/v_{n}.png'; im=image('skin_'+n,a); 
        PERSOS[n]={'skin':''}; reset2=None
        im.name='skin_'+n
        portraits.scene_un(n,f'portraits/joueur-{n}.png')
if __name__=='__main__': os.makedirs('px',exist_ok=True); rendre_villageois(sys.argv[1:] or list(V))

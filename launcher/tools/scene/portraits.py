import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__))); from monde import *
def un(r,f,n=20): reset(); scene_un(r,f,n)
def scene_un(r,f,n=20):
    perso(r,(0,0,0),0,{'bd':(-14,0,0),'bg':(-6,0,0)}); s=bpy.context.scene; ciel((.35,.42,.6),(.25,.22,.25),.75)
    k=lampe((-2.2,3.2,2.9),190,(1,.80,.58),.5); lampe((2.6,1.6,1.4),45,(.55,.68,1),.6); lampe((0,-2.4,2.8),120,(.7,.8,1),.3)
    camera((-1.15,4.6,1.62),(0,0,1.09),68,(0,.0)); rendre(f,320,420,n,True,expo=.15)
if __name__=='__main__':
    os.makedirs('portraits',exist_ok=True); R=sys.argv[1:] or list(PERSOS)
    for r in R: un(r,f'portraits/{r}.png')

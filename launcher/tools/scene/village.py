import sys; sys.path.insert(0,__import__('os').path.dirname(__import__('os').path.abspath(__file__))); import monde; from monde import *
def village(vitres=2.2,fen=.75):
    monde.VITRE=vitres; w=Monde(); r=random.Random(4)
    for x in range(-34,34):
        for y in range(-12,60): w.set(x,y,-1,'pave' if (abs(x+9)<4 or -6>y or (y<9 and x>-16)) else 'herbe')
    # la grande façade claire, derrière le groupe : elle reçoit les ombres
    maison(w,3,7,24,8,7,'x','tuile',fen=fen,seed=3)
    for X in range(4,26):
        for z in range(1,6):
            if w.b.get((X,7,z)) in ('vitre','vitren','poutreh','poutre') and z<6 : w.set(X,7,z,'crepi')
    for X in (6,17): w.set(X,7,4,'vitre'); w.set(X+1,7,4,'vitre')
    # la rue qui s'éloigne
    maison(w,-23,6,9,9,6,'y','ardoise',fen=fen,seed=5); maison(w,-22,18,8,8,5,'y','tuile',fen=fen,seed=6); maison(w,-1,21,9,8,5,'y','ardoise',fen=fen,seed=7)
    maison(w,-23,30,9,8,6,'x','tuile',fen=fen,seed=8); maison(w,6,20,9,9,8,'y','tuile',fen=fen,seed=9); maison(w,-1,31,8,8,6,'y','tuile',fen=fen,seed=10)
    # le beffroi au bout
    w.boite(-12,42,0,-6,48,17,'pierre')
    for (X,Y) in ((-12,42),(-6,42)): w.boite(X,Y,0,X,Y,17,'poutre')
    for z in (6,17): w.boite(-12,42,z,-6,42,z,'poutreh')
    for i in range(9): e=i*.5-.5; 
    k=0; e=-.7
    while e<3.6: w.pave(-12+e,42+e,18+k,-5-e,49-e,19+k,'ardoise'); e+=.42; k+=.8
    w.quad('cadran',([(-11.2,41.9,9.8),(-5.8,41.9,9.8),(-5.8,41.9,15.2),(-11.2,41.9,15.2)],[(0,0),(1,0),(1,1),(0,1)]))
    arbre(w,-15,14,5,1); arbre(w,1,17,6,2); arbre(w,-26,3,6,3); arbre(w,-14,34,6,5)
    # la place : tonneaux, foin, bancs
    w.boite(-15,5,0,-14,5,0,'foin'); w.set(-15,5,1,'foin'); w.boite(18,5,0,18,5,1,'foin'); w.set(17,5,0,'foin')
    return w

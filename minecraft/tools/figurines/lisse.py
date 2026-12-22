"""Sculpture lisse : champ de distance fin, maillage, puis texture où tout est cuit (couleurs, reliefs, ombres)."""
import os, sys, json, time
import numpy as np
from scipy import ndimage as nd
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from sculpture import fbm, bruit, rotation as _rotation

def rotation(t):
    """Angles d'Euler, ou matrice dont les colonnes sont les axes de l'objet."""
    t = np.asarray(t, float); return t if t.ndim == 2 else _rotation(t)

class Lisse:
    def __init__(s, pas=0.15, demi=12.5, haut=33.0):
        s.pas = pas; s.o = np.array([-demi, -0.6, -demi]); s.n = np.ceil(np.array([2*demi, haut+0.6, 2*demi])/pas).astype(int)
        s.d = np.full(s.n, 9.0, np.float32); s.m = np.zeros(s.n, np.uint8); s.noms = {}
    def id(s, m): return s.noms.setdefault(m, len(s.noms)+1)
    def zone(s, lo, hi):
        a = np.clip(np.floor((np.array(lo)-s.o)/s.pas).astype(int), 0, s.n-1); b = np.clip(np.ceil((np.array(hi)-s.o)/s.pas).astype(int)+1, 1, s.n)
        sl = tuple(slice(i, j) for i, j in zip(a, b))
        g = np.meshgrid(*[(np.arange(i, j)*s.pas+o).astype(np.float32) for i, j, o in zip(a, b, s.o)], indexing='ij')
        return sl, np.stack(g, -1)
    def pose(s, lo, hi, f, mat, k=0.0, creux=False):
        M = max(k, 0.3)+0.9; sl, p = s.zone(np.array(lo)-M, np.array(hi)+M)
        if 0 in p.shape: return
        e = f(p).astype(np.float32); d = s.d[sl]
        if np.isnan(e).any(): raise ValueError(f'forme invalide ({mat})')
        if creux:
            s.m[sl] = np.where((e < 0.18) & (d < 0.3), s.id(mat), s.m[sl]) if mat else s.m[sl]
            h = np.maximum(k-np.abs(d+e), 0)/k if k else 0
            s.d[sl] = np.maximum(d, -e) + (h*h*k/4 if k else 0)
            return
        s.m[sl] = np.where(e < d, s.id(mat), s.m[sl])
        h = np.maximum(k-np.abs(d-e), 0)/k if k else 0
        s.d[sl] = np.minimum(d, e) - (h*h*k/4 if k else 0)
    # formes
    def ell(s, c, r, mat, k=0.0, creux=False, tour=(0,0,0)):
        c, r = np.array(c, float), np.array(r, float); R = rotation(tour); m = r.max() if np.any(tour) else r
        def f(p):
            q = ((p-c)@R)/r; a = np.linalg.norm(q, axis=-1); return a*(a-1)/np.maximum(np.linalg.norm(q/r, axis=-1), 1e-6)
        s.pose(c-m, c+m, f, mat, k, creux)
    def box(s, c, r, mat, rond=0.1, tour=(0,0,0), k=0.0, creux=False, bruite=0.0):
        c, r = np.array(c, float), np.array(r, float); m = np.linalg.norm(r); R = rotation(tour)
        def f(p):
            q = np.abs((p-c)@R)-(r-rond); return np.linalg.norm(np.maximum(q, 0), axis=-1)+np.minimum(q.max(-1), 0)-rond+(bruite*(fbm(p*0.9, 3)-0.5) if bruite else 0)
        s.pose(c-m, c+m, f, mat, k, creux)
    def tube(s, pts, ray, mat, k=0.0, n=0, anneaux=None, plat=None):
        """Courbe lissée (Catmull-Rom) de rayon variable ; anneaux : (nombre, relief)."""
        P = np.array(pts, float); r = np.broadcast_to(np.array(ray, float), (len(P),))
        if len(P) > 2:
            from scipy.interpolate import CubicSpline, PchipInterpolator
            t = np.r_[0, np.cumsum(np.linalg.norm(np.diff(P, axis=0), axis=1))]; t /= t[-1]
            u = np.linspace(0, 1, n or 5*(len(P)-1)+1); P, r = CubicSpline(t, P)(u), PchipInterpolator(t, r)(u)
        else: u = np.array([0, 1.])
        R = r.max()
        def f(p):
            best = None; tt = None
            for i in range(len(P)-1):
                a, ab = P[i], P[i+1]-P[i]; h = np.clip(((p-a)@ab)/(ab@ab), 0, 1); e = np.linalg.norm(p-a-h[..., None]*ab, axis=-1)-(r[i]+(r[i+1]-r[i])*h); g = u[i]+(u[i+1]-u[i])*h
                if best is None: best, tt = e, g
                else: tt = np.where(e < best, g, tt); best = np.minimum(best, e)
            return best+anneaux[1]*np.sin(tt*anneaux[0]*2*np.pi) if anneaux else best
        s.pose(P.min(0)-R, P.max(0)+R, f, mat, k)

    # maillage et texture
    def finit(s, triangles, cote, peindre):
        from skimage.measure import marching_cubes
        import pymeshlab, xatlas
        t0 = time.time()
        if not hasattr(s, 'net'):
            lab, nb = nd.label(s.d < 0.02); n = np.bincount(lab.ravel()); n[0] = 0; petits = n*s.pas**3 < .1; petits[0] = False; s.d[petits[lab]] = .5; s.net = True
        if not hasattr(s, 'fin'):           # le modèle allégé repart du modèle de près
            d = nd.gaussian_filter(np.pad(s.d, 1, constant_values=9).clip(-1, 1), 0.55)
            V, F, _, _ = marching_cubes(d, 0, spacing=(s.pas,)*3); s.fin = s.dilate(V+s.o-s.pas).astype(np.float32), F.astype(np.int32)
        V, F = s.fin
        ms = pymeshlab.MeshSet(verbose=False); ms.add_mesh(pymeshlab.Mesh(V, F))
        for cible in [c for c in (8000, 2500) if triangles < c < len(F)]+[triangles]:      # par paliers : d'un seul coup, la figurine s'effondre
            ms.meshing_decimation_quadric_edge_collapse(targetfacenum=cible, qualitythr=.4, preservenormal=True, preservetopology=False, optimalplacement=True, planarquadric=True, planarweight=.002, autoclean=True)
        o = ms.current_mesh(); V, F = o.vertex_matrix().astype(np.float32), o.face_matrix().astype(np.int32)
        s.fin = V, F
        V = s.dilate(V, True)
        a, b, c = V[F].transpose(1, 0, 2); N = np.cross(b-a, c-a); ok = np.linalg.norm(N, axis=1) > 1e-7; F = F[ok]
        # sens des faces : vers l'extérieur
        a, b, c = V[F].transpose(1, 0, 2); N = np.cross(b-a, c-a); G = s.normale((a+b+c)/3)
        if (N*G).sum(1).mean() < 0: F = F[:, ::-1]
        at = xatlas.Atlas(); at.add_mesh(s.dilate(V).astype(np.float32), F.astype(np.uint32)); co = xatlas.ChartOptions(); co.max_iterations = 1
        po = xatlas.PackOptions(); po.resolution = cote; po.padding = 3 if cote > 300 else 2; po.bilinear = True; at.generate(co, po)
        vm, I, UV = at[0]
        P = V[vm]; T = UV*np.array([at.width, at.height])*(cote/max(at.width, at.height)); UV = T/cote
        pos = np.zeros((cote, cote, 3), np.float32); mask = np.zeros((cote, cote), bool)
        for tri in I:
            q = T[tri]; lo = np.maximum(np.floor(q.min(0)-1).astype(int), 0); hi = np.minimum(np.ceil(q.max(0)+1).astype(int), cote)
            x, y = np.meshgrid(np.arange(lo[0], hi[0])+.5, np.arange(lo[1], hi[1])+.5); m = np.array([q[1]-q[0], q[2]-q[0]]).T; det = np.linalg.det(m)
            if abs(det) < 1e-9: continue
            w = np.stack([x-q[0, 0], y-q[0, 1]], -1)@np.linalg.inv(m).T; e = 0.6/np.sqrt(abs(det)); z = (w[..., 0] > -e) & (w[..., 1] > -e) & (w.sum(-1) < 1+e)
            yy, xx = y.astype(int)[z], x.astype(int)[z]; w = w[z].clip(0, 1); pos[yy, xx] = P[tri[0]]+w[:, :1]*(P[tri[1]]-P[tri[0]])+w[:, 1:]*(P[tri[2]]-P[tri[0]]); mask[yy, xx] = True
        col = np.zeros((cote, cote, 3)); col[mask] = peindre(s, s.pose_sur(pos[mask]))
        idx = nd.distance_transform_edt(~mask, return_distances=False, return_indices=True); col = col[tuple(idx)]
        return P, I, UV, (col.clip(0, 1)*255).astype(np.uint8)
    cou = None        # hauteur du cou : au-dessus, le visage reçoit plus de triangles et de texture ; le socle en reçoit moins
    def dilate(s, V, inverse=False):
        y = np.linspace(-2, 36, 400); f = lambda y: 1-.4*np.clip((3.2-y)/.6, 0, 1)+(.65*np.clip((y-s.cou)/1.2, 0, 1) if s.cou else 0)
        Y = np.r_[0, np.cumsum((f(y[1:])+f(y[:-1]))/2*np.diff(y))]; V = V.astype(np.float64); h = np.interp(V[:, 1], Y, y) if inverse else V[:, 1]; k = f(h)
        return np.stack([V[:, 0]/k, h, V[:, 2]/k] if inverse else [V[:, 0]*k, np.interp(h, y, Y), V[:, 2]*k], -1).astype(np.float32)
    def pose_sur(s, p):
        """Ramène sur la vraie surface les points d'un modèle simplifié, pour y lire la bonne couleur."""
        for _ in range(4): p = p-s.normale(p)*np.clip(s.lit(s.d, p), -.5, .5)[:, None]*.8
        return p
    def lit(s, champ, p, ordre=1):
        return nd.map_coordinates(champ, ((p-s.o)/s.pas).T, order=ordre, mode='nearest')
    def normale(s, p, e=0.16):
        if not hasattr(s, 'dl'): s.dl = nd.gaussian_filter(s.d.clip(-1, 1), 0.7)
        g = np.stack([s.lit(s.dl, p+v)-s.lit(s.dl, p-v) for v in np.eye(3)*e], -1); return g/np.maximum(np.linalg.norm(g, axis=-1, keepdims=True), 1e-6)

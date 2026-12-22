"""Portraits du livre : les photos des statuettes (portraits.js) deviennent des gravures aquarellées.

python3 portraits.py <dossier des photos> : écrit textures/gui/livre/<rôle>.png, 384 x 480, fond transparent.
"""
import os
import sys
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage as nd
def encre(src):
    im=Image.open(src).convert('RGBA'); a=np.asarray(im).astype(np.float32)/255
    al=a[...,3]; rgb=a[...,:3]*al[...,None]
    L=(rgb@np.array([.3,.59,.11],np.float32))
    # aquarelle : couleurs passées, plus claires, tirées vers le papier
    sep=np.array([1.0,.86,.62],np.float32)
    lum=np.clip(L*1.35+.10,0,1)[...,None]
    col=np.clip(rgb*1.3+.05,0,1)
    out=.62*col+.38*lum*sep
    # trait d'encre : contours de la silhouette et des reliefs
    b=nd.gaussian_filter(L,1.6); gm=np.hypot(nd.sobel(b,0),nd.sobel(b,1))
    trait=np.clip((gm-.16)*1.6,0,.62)
    sil=np.hypot(nd.sobel(nd.gaussian_filter(al,1.4),0),nd.sobel(nd.gaussian_filter(al,1.4),1)); trait=np.maximum(trait,np.clip(sil*.55,0,.95))
    # hachures dans l'ombre
    y,x=np.mgrid[0:L.shape[0],0:L.shape[1]]
    h=((x+y)%9<2.2).astype(np.float32); h=nd.gaussian_filter(h,.7)*np.clip((.30-nd.gaussian_filter(L,4))*2.4,0,.5)
    trait=np.maximum(trait,h*(al>.5)); ink=np.array([.17,.09,.06],np.float32)
    out=out*(1-trait[...,None])+ink*trait[...,None]
    A=np.clip(nd.gaussian_filter(al,.8)*.94+np.clip(sil*.4,0,.6),0,1)
    H=A.shape[0]; f=np.clip((H*.985-np.arange(H))/(H*.17),0,1); f=f*f*(3-2*f); A*=f[:,None]
    o=Image.fromarray((np.dstack([out,A]).clip(0,1)*255).astype(np.uint8)).resize((384,480),Image.LANCZOS)
    return o

SORTIE = Path(__file__).resolve().parents[2] / "src/client/resources/assets/valcombe/textures/gui/livre"

if __name__ == "__main__":
    SORTIE.mkdir(parents=True, exist_ok=True)
    for nom in sorted(os.listdir(sys.argv[1])):
        im = encre(os.path.join(sys.argv[1], nom))
        alpha = im.getchannel("A")
        # Moins de couleurs, mais toute la transparence : le fondu du bas reste lisse et le fichier léger.
        rgb = im.convert("RGB").quantize(200, dither=Image.Dither.NONE).convert("RGB")
        rgb.paste((90, 60, 45), mask=alpha.point(lambda v: 255 if v == 0 else 0))
        rgb.putalpha(alpha)
        rgb.save(SORTIE / nom, compress_level=9)

cd "$(dirname "$0")"; export A="$(cd ../../Assets && pwd)"; mkdir -p "$A/portraits"
for n in accueil nuit jour; do f=fin/$n.png; convert $f -sampling-factor 4:4:4 -quality 88 $A/$n.jpg; done
python3 - <<'P'
from PIL import Image; import glob,os
for f in glob.glob('portraits/*.png'):
    Image.open(f).convert('RGBA').quantize(200,method=Image.Quantize.FASTOCTREE,dither=0).save(os.environ['A']+'/portraits/'+os.path.basename(f))
import numpy as np
for f in glob.glob('portraits/joueur-*.png'):
    a=np.array(Image.open(f).convert('RGBA')).astype(float); a[...,:3]*=(.42,.52,.80); Image.fromarray(a.astype('uint8')).quantize(200,method=Image.Quantize.FASTOCTREE,dither=0).save(os.environ['A']+'/portraits/'+os.path.basename(f)[:-4]+'-nuit.png')
# main levée, 16 pixels
R=["......22.22.....",".....2112112.22.",".....211211221 2".replace(' ','1'),".....21121122112",".....21121122112",".22..21121122112","2112.21121122112","2111221111111112",".21112111111111 2".replace(' ',''),"..2111111111112.","...211111111112.","...211111111112.","....2111111112..","....2333333332..","....2343434342..","....2222222222.."]
im=Image.new('RGBA',(16,16)); C={'1':(236,184,142,255),'2':(74,42,34,255),'3':(47,98,181,255),'4':(98,148,226,255)}
for y,l in enumerate(R):
    assert len(l)==16,(y,len(l))
    for x,c in enumerate(l):
        if c in C: im.putpixel((x,y),C[c])
im.save(os.environ['A']+'/portraits/main.png')
P


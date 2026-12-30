"""Arranque Selectron. Un inicio y un ciclo periódico, con reloj común."""
from math import sin, cos, pi, exp, radians
from pathlib import Path
from io import BytesIO
from zipfile import ZipFile, ZIP_STORED
from PIL import Image, ImageDraw, ImageFilter, ImageChops
import sys

base=Path(__file__).resolve().parent
FPS=30
INTRO=60
LOOP=60
TAU=2*pi
# Contorno del monograma JK en coordenadas de jk.png.
JK=[(114,286),(171,285),(171,123),(223,123),(223,183),(273,123),
    (342,123),(280,201),(273,211),(342,336),(281,336),(237,255),
    (223,270),(223,308),(201,336),(114,336)]
def smooth(t):
    t=max(0,min(1,t))
    return t*t*t*(10+t*(-15+6*t))

def draw(frame,width=1280):
    # Las dimensiones de dibujo se expresan a 1080p.
    s=4
    c=300*s
    tile=Image.new('L',(2*c,2*c))
    pen=ImageDraw.Draw(tile)
    def disk(x,y,r,v):
        if r*s<0.6 or v<1:return
        px,py=c+x*s,c+y*s
        pen.ellipse((round(px-r*s),round(py-r*s),round(px+r*s)-1,round(py+r*s)-1),fill=round(v))
    def ring(r,w,v):
        if r*s<0.6 or v<1:return
        a=round(s*(r+w/2))
        pen.ellipse((c-a,c-a,c+a-1,c+a-1),outline=round(v),width=max(1,round(w*s)))
    def stroke(a,r1,r2,w,v):
        if v<1 or w<=0:return
        x,y=cos(a),sin(a)
        pen.line((c+s*r1*x,c+s*r1*y,c+s*r2*x,c+s*r2*y),round(v),width=max(1,round(s*w)))
        for r in (r1,r2):disk(r*x,r*y,w/2,v)
    t=frame/FPS
    phase=TAU*((frame-INTRO)%LOOP)/LOOP
    reveal=smooth((t-.22)/.9)
    wave=smooth((t-.85)/.75)
    breathe=(1-cos(phase))*.5*wave
    if t<1.05:
        dot=1-smooth((t-.33)/.39)
        disk(0,0,8+9*smooth(t/.38),255*dot)
        k=smooth((t-.25)/.8)
        ring(9+202*k,2+2*(1-k),185*sin(pi*k))
    if reveal>0:
        size=.855*reveal*(1+.041*breathe+.075*exp(-((t-1.02)/.16)**2))
        turn=radians(-195*(1-smooth((t-.22)/.99))+4.5*exp(-((t-1.12)/.135)**2))
        co,si=cos(turn)*size*s,sin(turn)*size*s
        pts=[(c+(x-228)*co-(y-229.5)*si,c+(x-228)*si+(y-229.5)*co) for x,y in JK]
        pen.polygon(pts,fill=round(255*smooth((t-.32)/.32)))
    # El barrido viaja de forma periódica. El extremo no duplica el primer cuadro.
    grow=smooth((t-.46)/.65)
    if grow>0:
        outer=184+2*breathe
        ring(outer,1.8,125*grow)
        for i in range(72):
            a=TAU*i/72-pi/2
            k=smooth((t-.46-.34*i/72)/.35)
            glow=(.5+.5*cos(a+pi/2-phase))**9
            tail=(.5+.5*cos(a+pi/2-phase+.58))**4
            intensity=round(k*(76+67*tail+112*glow))
            stroke(a,170-k*(10+10*glow+3*tail),170,3.5,intensity)
        disk(outer*sin(phase),-outer*cos(phase),4.3*grow,255*grow)
    if .84<t<1.65:
        k=(t-.84)/.81
        for i in range(24):
            a=TAU*i/24+.1
            r=182+(1-(1-k)**3)*(44+(i*7)%39)
            stroke(a,r,r+17*sin(pi*k),2.6,220*sin(pi*k)**2)
    # Halo monocromático local, sin aclarar el fondo de pantalla.
    side=round(300*width/1920)*2
    tile=tile.resize((side,side),Image.Resampling.LANCZOS)
    halo=tile.filter(ImageFilter.GaussianBlur(8*width/1920)).point(lambda x:x*.19)
    tile=ImageChops.add(tile,halo)
    out=Image.new('RGB',(width,width*9//16))
    out.paste(tile,((out.width-side)//2,(out.height-side)//2))
    return out

def jpg(im):
    buf=BytesIO()
    im.save(buf,'JPEG',quality=94,progressive=False)
    return buf.getvalue()

if __name__=='__main__':
    (base/'logo.jpg').write_bytes(jpg(draw(0,3840)))
    preview=[]
    with ZipFile(base/'bootanimation.zip','w',ZIP_STORED) as z:
        z.writestr('desc.txt',f'1920 1080 {FPS}\nc 1 0 part0\np 0 0 part1\n')
        for part,n,start in [('part0',INTRO,0),('part1',LOOP,INTRO)]:
            z.writestr(part+'/',b'')
            for i in range(n):
                im=draw(start+i)
                z.writestr(f'{part}/{i:03d}.jpg',jpg(im))
                preview.append(im.resize((768,432),Image.Resampling.LANCZOS))
    assert not ImageChops.difference(draw(INTRO),draw(INTRO+LOOP)).getbbox()
    if len(sys.argv)>1:
        frames=preview+preview[INTRO:]*2
        frames[0].save(sys.argv[1],save_all=True,append_images=frames[1:],duration=[30,30,40]*(len(frames)//3),optimize=False)

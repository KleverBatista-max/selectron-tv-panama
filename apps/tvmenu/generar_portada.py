"""Icono cuadrado y portada del acceso «Menú TV» (mismo estilo que ps5/generar_portada.py)."""
import importlib.util, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

aqui = Path(__file__).resolve().parent
espec = importlib.util.spec_from_file_location("hdmi", aqui.parent / "ps5" / "base_portada.py")
base = importlib.util.module_from_spec(espec); espec.loader.exec_module(base)
OUT = aqui / "res" / "drawable-nodpi"
FONT = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"
S, WHITE, MINT = base.SCALE, base.WHITE, base.MINT

def televisor(draw, x, y, k):
    def p(path): return [(round((x + a * k) * S), round((y + b * k) * S)) for a, b in path]
    marco = [(6, 2), (74, 2), (78, 6), (78, 36), (74, 40), (6, 40), (2, 36), (2, 6)]
    draw.polygon(p(marco), fill=(16, 27, 48))
    draw.line(p(marco + marco[:1]), fill=MINT, width=round(3.3 * k * S), joint="curve")
    # tres rayas = menu
    for i, (yy, largo) in enumerate(((13, 38), (21, 38), (29, 38))):
        draw.line(p([(21, yy), (21 + largo, yy)]), fill=WHITE, width=round(2.6 * k * S))
    draw.line(p([(33, 46), (47, 46)]), fill=(97, 128, 161), width=round(2.2 * k * S))  # pie

def texto(draw, cx, y, size):
    f = ImageFont.truetype(FONT, size * S)
    a, b = "Menú ", "TV"
    izq = cx * S - draw.textlength(a + b, font=f) / 2
    draw.text((izq, y * S), a, font=f, fill=WHITE, anchor="lt")
    draw.text((izq + draw.textlength(a, font=f), y * S), b, font=f, fill=MINT, anchor="lt")

OUT.mkdir(parents=True, exist_ok=True)
t = base.background(144, 144, base.LAUNCHER_GRAY, (28, 44, 70)); d = ImageDraw.Draw(t)
televisor(d, 27, 20, 1.125); texto(d, 72, 86, 28); base.OUT = OUT; base.save(t, "icono_menu.png", 144, 144)
b = base.background(320, 180, (16, 24, 43), (27, 51, 89)); d = ImageDraw.Draw(b)
televisor(d, 30, 58, 1.5); texto(d, 222, 73, 34); base.save(b, "portada_menu.png", 320, 180)

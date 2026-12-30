"""Icono y portada del control de volumen del Fire (mismo estilo que HDMI 3 y Menú TV)."""
import importlib.util
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
aqui = Path(__file__).resolve().parent
e = importlib.util.spec_from_file_location("hdmi", aqui.parent / "ps5" / "generar_portada.py")
base = importlib.util.module_from_spec(e); e.loader.exec_module(base)
OUT = aqui / "res" / "drawable-nodpi"; OUT.mkdir(parents=True, exist_ok=True); base.OUT = OUT
FONT = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"
S, WHITE, MINT = base.SCALE, base.WHITE, base.MINT

def bocina(d, x, y, k):
    def p(pts): return [(round((x + a * k) * S), round((y + b * k) * S)) for a, b in pts]
    cuerpo = [(2, 14), (16, 14), (34, 2), (34, 38), (16, 26), (2, 26)]
    d.polygon(p(cuerpo), fill=(16, 27, 48))
    d.line(p(cuerpo + cuerpo[:1]), fill=MINT, width=round(3.3 * k * S), joint="curve")
    for r, c in ((8, MINT), (15, WHITE)):  # ondas
        box = [(x + (38 - r * 0.2) * k) * S, (y + (20 - r) * k) * S, (x + (38 + r * 1.1) * k) * S, (y + (20 + r) * k) * S]
        d.arc(box, -50, 50, fill=c, width=round(2.8 * k * S))

def texto(d, cx, y, size):
    f = ImageFont.truetype(FONT, size * S); t = "Volumen"
    d.text((cx * S - d.textlength(t, font=f) / 2, y * S), t, font=f, fill=WHITE, anchor="lt")

t = base.background(144, 144, base.LAUNCHER_GRAY, (28, 44, 70)); d = ImageDraw.Draw(t)
bocina(d, 32, 22, 1.2); texto(d, 72, 86, 28); base.save(t, "icono_volumen.png", 144, 144)
b = base.background(320, 180, (16, 24, 43), (27, 51, 89)); d = ImageDraw.Draw(b)
bocina(d, 28, 60, 1.6); texto(d, 222, 73, 34); base.save(b, "portada_volumen.png", 320, 180)

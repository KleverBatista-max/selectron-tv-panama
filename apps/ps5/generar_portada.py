"""Ícono y portada de la app «Entradas» (21 dic 2026): MISMO formato que «Menú TV» (marco, tamaños y posiciones de tvmenu/generar_portada.py);
dentro, el símbolo universal de entrada (flecha entrando) en vez de las tres rayas."""
import importlib.util
from pathlib import Path
from PIL import ImageDraw, ImageFont
aqui = Path(__file__).resolve().parent
espec = importlib.util.spec_from_file_location("menu_base", aqui / "base_portada.py")
base = importlib.util.module_from_spec(espec); espec.loader.exec_module(base)
OUT = aqui / "res" / "drawable-nodpi"
FONT = "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf"
S, WHITE, MINT = base.SCALE, base.WHITE, base.MINT

def televisor(draw, x, y, k):
    def p(path): return [(round((x + a * k) * S), round((y + b * k) * S)) for a, b in path]
    marco = [(6, 2), (74, 2), (78, 6), (78, 36), (74, 40), (6, 40), (2, 36), (2, 6)]
    draw.polygon(p(marco), fill=(16, 27, 48))
    draw.line(p(marco + marco[:1]), fill=MINT, width=round(3.3 * k * S), joint="curve")
    # flecha que entra = entrada / fuente
    draw.line(p([(19, 21), (48, 21)]), fill=WHITE, width=round(2.6 * k * S))
    draw.polygon(p([(47, 13.5), (60, 21), (47, 28.5)]), fill=WHITE)
    draw.line(p([(33, 46), (47, 46)]), fill=(97, 128, 161), width=round(2.2 * k * S))  # pie

def texto(draw, cx, y, size):
    f = ImageFont.truetype(FONT, size * S)
    t = "Entradas"
    izq = cx * S - draw.textlength(t, font=f) / 2
    draw.text((izq, y * S), t, font=f, fill=WHITE, anchor="lt")

OUT.mkdir(parents=True, exist_ok=True); base.OUT = OUT
t = base.background(144, 144, base.LAUNCHER_GRAY, (28, 44, 70)); d = ImageDraw.Draw(t)
televisor(d, 27, 20, 1.125); texto(d, 72, 86, 28); base.save(t, "icono_entradas_tv.png", 144, 144)
b = base.background(320, 180, (16, 24, 43), (27, 51, 89)); d = ImageDraw.Draw(b)
televisor(d, 30, 58, 1.5); texto(d, 222, 73, 34); base.save(b, "portada_entradas_tv.png", 320, 180)

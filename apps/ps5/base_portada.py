"""Genera el icono cuadrado y la portada panorámica de la app «Entradas» (antes HDMI 3)."""

from math import cos, pi
from pathlib import Path
import sys

from PIL import Image, ImageDraw, ImageFont


OUT = Path(__file__).resolve().parent / "res" / "drawable-nodpi"
FONT = (sys.argv[1] if len(sys.argv) > 1
        else "/System/Library/Fonts/Supplemental/Arial Bold.ttf")
SCALE = 2
WHITE = (249, 252, 255)
MINT = (158, 255, 230)
LAUNCHER_GRAY = (90, 90, 90)


def background(width, height, edge, center):
    canvas = Image.new("RGB", (width * SCALE, height * SCALE))
    pixels = []
    x_weights = [sinusoidal(x / (canvas.width - 1)) for x in range(canvas.width)]
    for row in range(canvas.height):
        y_weight = sinusoidal(row / (canvas.height - 1))
        for x_weight in x_weights:
            weight = x_weight * (0.48 + 0.52 * y_weight)
            pixels.append(tuple(round(a + (b - a) * weight) for a, b in zip(edge, center)))
    canvas.putdata(pixels)
    return canvas


def sinusoidal(t):
    return (1 - cos(2 * pi * t)) / 2


def hdmi_port(draw, x, y, scale):
    def points(path):
        return [(round((x + px * scale) * SCALE), round((y + py * scale) * SCALE))
                for px, py in path]

    outline = [(8, 2), (72, 2), (78, 8), (78, 23), (69, 33), (11, 33), (2, 23), (2, 8)]
    draw.polygon(points(outline), fill=(16, 27, 48))
    draw.line(points(outline + outline[:1]), fill=MINT, width=round(3.3 * scale * SCALE), joint="curve")
    draw.line(points([(19, 15), (61, 15)]), fill=(97, 128, 161), width=round(1.6 * scale * SCALE))
    for offset in (20, 28, 36, 44, 52, 60):
        draw.line(points([(offset, 17), (offset, 23)]), fill=WHITE, width=round(1.4 * scale * SCALE))


def caption(draw, center_x, y, size):
    # 21 dic 2026: la app abre la lista de entradas del TV (antes «HDMI 3» directo).
    font = ImageFont.truetype(FONT, size * SCALE)
    word = "Entradas"
    left = center_x * SCALE - draw.textlength(word, font=font) / 2
    draw.text((left, y * SCALE), word, font=font, fill=WHITE, anchor="lt")


def save(canvas, name, width, height):
    canvas.resize((width, height), Image.Resampling.LANCZOS).save(OUT / name, optimize=True)


def main():
    OUT.mkdir(parents=True, exist_ok=True)

    # Fire OS reserva un cuadrado dentro de las tarjetas de apps locales.
    # Iguala el color de los lados que añade el lanzador para evitar un recuadro visible.
    tile = background(144, 144, LAUNCHER_GRAY, (28, 44, 70))
    draw = ImageDraw.Draw(tile)
    hdmi_port(draw, 27, 25, 1.125)
    caption(draw, 72, 86, 23)
    save(tile, "icono_hdmi.png", 144, 144)

    banner = background(320, 180, (16, 24, 43), (27, 51, 89))
    draw = ImageDraw.Draw(banner)
    hdmi_port(draw, 35, 64, 1.5)
    caption(draw, 238, 77, 27)
    save(banner, "portada.png", 320, 180)


if __name__ == "__main__":
    main()

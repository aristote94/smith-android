#!/usr/bin/env python3
"""Génère la texture d'écume de l'accueil : bruit déformé, aucune image source.

Sortie : app/src/main/res/drawable-nodpi/texture_foam.webp (blanc, l'alpha porte le dessin).
Outil ponctuel, hors CI. Dépendances : numpy, Pillow.
"""
from pathlib import Path

import numpy as np
from PIL import Image

W, H = 900, 2000
OUT = Path(__file__).resolve().parent.parent / "app/src/main/res/drawable-nodpi/texture_foam.webp"
rng = np.random.default_rng(1977)


def noise(scale: float, power: float = 1.9) -> np.ndarray:
    """Bruit fractal lisse ; `scale` est la taille des plus grands motifs, en pixels."""
    fy, fx = np.fft.fftfreq(H)[:, None], np.fft.rfftfreq(W)[None, :]
    freq = np.hypot(fy, fx)
    spectrum = np.fft.rfft2(rng.standard_normal((H, W))) / (freq + 1 / scale) ** power
    field = np.fft.irfft2(spectrum, s=(H, W))
    return (field - field.mean()) / field.std()


def warp(field: np.ndarray, dx: np.ndarray, dy: np.ndarray) -> np.ndarray:
    y, x = np.mgrid[0:H, 0:W]
    return field[(y + dy).astype(int) % H, (x + dx).astype(int) % W]


def ridges(field: np.ndarray, width: np.ndarray) -> np.ndarray:
    """Filaments : lumière là où le bruit change de signe."""
    return np.exp(-((field / width) ** 2))


y, x = np.mgrid[0:H, 0:W]
v = y / H
shore = 0.66 - 0.20 * v - 0.05 * np.sin(v * 5.2) + 0.045 * noise(420, 2.5) + 0.010 * noise(70, 2.6)
depth = x / W - shore  # > 0 : dans l'écume

dx, dy = 42 * noise(170, 2.6), 42 * noise(170, 2.6)
inside = np.clip(depth / 0.5, 0, 1)
width = 0.17 * (1 - 0.5 * inside)
foam = 0.95 * ridges(warp(noise(105, 3.3), dx, dy), width)
foam += 0.65 * ridges(warp(noise(48, 3.3), dx, dy), width * 0.9)
foam += 0.40 * ridges(warp(noise(24, 3.2), dx, dy), width * 0.8)
patches = 1 / (1 + np.exp(-2.4 * (noise(300, 2.8) + 0.25)))
foam *= 0.30 + 0.70 * patches
foam += 0.95 * np.exp(-((depth - 0.012) / 0.012) ** 2) * (0.55 + 0.45 * np.clip(noise(90, 2.6), -1, 1))
foam *= 1 / (1 + np.exp(-depth / 0.004))  # bord net côté texte
foam *= 1 - 0.45 * inside
grain = 0.88 + 0.12 * np.clip(rng.standard_normal((H, W)), -1, 1)

alpha = (np.clip(foam * grain, 0, 1) ** 1.15 * 235).astype(np.uint8)
image = Image.new("RGBA", (W, H), (255, 255, 255, 0))
image.putalpha(Image.fromarray(alpha))
OUT.parent.mkdir(parents=True, exist_ok=True)
image.save(OUT, quality=60, alpha_quality=60, method=6)
print(f"{OUT.name} : {OUT.stat().st_size // 1024} Ko")

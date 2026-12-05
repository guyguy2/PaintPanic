#!/usr/bin/env python3
"""
Post-process Paint Panic backdrops and #FF00FF chroma-keyed sprites:
- Backdrops -> 1024x576 RGB PNGs (0.72x brightness attenuation + vignette)
- Sprites -> corner-seeded 4-neighbor BFS alpha-cut, enclosed interior magenta cutout pass,
  2px magenta edge despill, tight-crop + aspect-preserving LANCZOS resize to target height
- Contact sheet -> dark checkerboard (#1C1412 / #2C201C) QA sheet in scratch dir.
"""

from __future__ import annotations

import argparse
import glob
import math
import os
import re
from collections import deque
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

DEFAULT_ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/77a5c22c-9c73-46c1-ac2b-675532840d9c"
REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sprites")

BACKDROPS = [
    "bg_street_morning",
    "bg_street_afternoon",
    "bg_street_sunset",
    "bg_street_midnight",
    "bg_street_autumn",
    "bg_street_storm",
]

# Target heights in px (2x virtual world height for crisp 1080p rendering, aspect preserved)
SPRITES = {
    # Pip the Painter (8)
    "pip_idle": 112,
    "pip_walk_1": 112,
    "pip_walk_2": 112,
    "pip_climb_1": 112,
    "pip_climb_2": 112,
    "pip_jump": 112,
    "pip_paint": 112,
    "pip_stun": 112,
    # Enemies (10)
    "zippy_pint_1": 76,
    "zippy_pint_2": 76,
    "snatch_bucket_1": 88,
    "snatch_bucket_2": 88,
    "betsy_walk_1": 96,
    "betsy_walk_2": 96,
    "betsy_pacified": 96,
    "bucket_boss_1": 112,
    "bucket_boss_2": 112,
    "bucket_boss_trapped": 112,
    # Props & Pickups (9)
    "prop_paint_mixer_idle": 120,
    "prop_paint_mixer_spin_1": 120,
    "prop_paint_mixer_spin_2": 120,
    "pickup_paint_roller": 68,
    "pickup_peppermint_cane": 72,
    "prop_paint_vat": 88,
    "hazard_steam_pipe_idle": 76,
    "hazard_steam_pipe_hiss": 76,
    "prop_elevator_cab": 128,
    # Architecture, Decals & FX (11)
    "tile_ladder_seg": 80,
    "prop_window_frame": 88,
    "prop_door_frame": 104,
    "decal_handprint_1": 56,
    "decal_handprint_2": 56,
    "fx_paint_splash_1": 52,
    "fx_paint_splash_2": 52,
    "fx_steam_puff": 64,
    "fx_sparkle_star": 48,
    "hud_brush_icon": 56,
    "hud_roller_badge": 56,
}


def find_latest(art_dir: str, name: str) -> str:
    pat = re.compile(rf"^{re.escape(name)}_\d+\.jpg$")
    matches = sorted(
        p for p in glob.glob(os.path.join(art_dir, f"{name}_*.jpg"))
        if pat.match(os.path.basename(p))
    )
    if matches:
        return matches[-1]
    exact = os.path.join(art_dir, f"{name}.jpg")
    if os.path.isfile(exact):
        return exact
    raise FileNotFoundError(f"Missing generated image for {name} in {art_dir}")


def process_backdrop(art_dir: str, name: str) -> Image.Image:
    img = Image.open(find_latest(art_dir, name)).convert("RGB")
    img = img.resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.72)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.30 * (nx * nx * 0.55 + ny * ny * 0.45), 0.55, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    print(f"  {name}: {out.width}x{out.height}, RGB backdrop")
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(art_dir: str, name: str, target_h: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(art_dir, name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q: deque[tuple[int, int]] = deque()

    # 1. Seed perimeter pixels and run 4-neighbor BFS flood-fill
    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    # 2. Interior pure-magenta pass for enclosed cutouts (ladder rungs, elevator bars, mixer frame)
    r_ch = arr[:, :, 0].astype(np.int16)
    g_ch = arr[:, :, 1].astype(np.int16)
    b_ch = arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 175) & (b_ch > 175) & (g_ch < min_rb * 0.58) & (np.abs(r_ch - b_ch) < 85)

    for _ in range(2):
        nbr_bg = (
            np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
            | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
        )
        bg_mask |= nbr_bg & (r_ch > 160) & (b_ch > 160) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)

    arr[bg_mask, 3] = 0

    # 3. 2-pixel edge despill to remove pink JPEG anti-aliasing halos
    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated | np.roll(dilated, -1, axis=0) | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1) | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 26 and b > g + 26:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    # 4. Tight-crop with 2px pad and resize to target height
    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    if out.height > 0:
        nw = max(1, int(round(out.width * (target_h / float(out.height)))))
        out = out.resize((nw, target_h), Image.Resampling.LANCZOS)

    os.makedirs(OUT_DIR, exist_ok=True)
    out.save(os.path.join(OUT_DIR, f"{name}.png"), optimize=True)
    print(f"  {name}: {out.width}x{out.height}, RGBA sprite")
    return out


def build_contact_sheet(
    backdrops: list[tuple[str, Image.Image]],
    sprites: list[tuple[str, Image.Image]],
    contact_path: str,
) -> None:
    cols = 6
    cell_w = 180
    cell_h = 156
    bg_rows = 1
    sp_rows = (len(sprites) + cols - 1) // cols
    sheet_w = cols * cell_w
    sheet_h = (bg_rows + sp_rows) * cell_h

    sheet = Image.new("RGBA", (sheet_w, sheet_h), (28, 20, 18, 255))
    draw = ImageDraw.Draw(sheet)

    # Dark checkerboard across sprite rows
    tile = 16
    for y in range(bg_rows * cell_h, sheet_h, tile):
        for x in range(0, sheet_w, tile):
            c = (28, 20, 18, 255) if ((x // tile + y // tile) % 2 == 0) else (44, 32, 28, 255)
            draw.rectangle([x, y, x + tile - 1, y + tile - 1], fill=c)

    # Backdrops row
    for idx, (name, img) in enumerate(backdrops):
        cx = idx * cell_w
        thumb = img.resize((cell_w - 12, 95), Image.Resampling.LANCZOS).convert("RGBA")
        sheet.paste(thumb, (cx + 6, 12))
        draw.text((cx + 8, 118), name[:22], fill=(248, 250, 252, 255))

    # Sprites grid
    for idx, (name, img) in enumerate(sprites):
        r = bg_rows + idx // cols
        c = idx % cols
        cx = c * cell_w
        cy = r * cell_h
        max_dim = 108
        scale = min(max_dim / max(1, img.width), max_dim / max(1, img.height))
        dw = max(1, int(round(img.width * scale)))
        dh = max(1, int(round(img.height * scale)))
        resized = img.resize((dw, dh), Image.Resampling.LANCZOS)
        px = cx + (cell_w - dw) // 2
        py = cy + 12 + (max_dim - dh) // 2
        sheet.alpha_composite(resized, (px, py))
        draw.rectangle([cx, cy, cx + cell_w - 1, cy + cell_h - 1], outline=(56, 44, 40, 255))
        draw.text((cx + 6, cy + cell_h - 22), f"{name[:22]} ({img.width}x{img.height})", fill=(248, 250, 252, 255))

    os.makedirs(os.path.dirname(contact_path), exist_ok=True)
    sheet.convert("RGB").save(contact_path, optimize=True)
    print(f"Saved contact sheet: {contact_path} ({sheet_w}x{sheet_h})")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--art-dir", default=DEFAULT_ART_DIR)
    parser.add_argument(
        "--contact-out",
        default=os.path.join(DEFAULT_ART_DIR, "scratch", "sprite_contact_sheet.png"),
    )
    args = parser.parse_args()

    print("Processing backdrops...")
    bgs = [(n, process_backdrop(args.art_dir, n)) for n in BACKDROPS]

    print("Processing sprites...")
    sps = [(n, process_sprite(args.art_dir, n, th)) for n, th in SPRITES.items()]

    build_contact_sheet(bgs, sps, args.contact_out)


if __name__ == "__main__":
    main()

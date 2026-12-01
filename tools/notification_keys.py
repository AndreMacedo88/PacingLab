"""Draws the light and shade of the keys in the question notifications as nine-patch alpha masks.

A notification is drawn by the system from RemoteViews, which cannot blur, so the soft shadows of the app's keys
(core/designsystem's Depth) are drawn here once and stretched by the shade. Each mask is white with an alpha
channel; the drawables tint it with a colour of the system's palette, so the light follows the wallpaper's colours
as the app's follows its own palette. One mask per part and corner radius:

- shadow_dark: the key's shadow below and to the right;
- shadow_light: its light side above and to the left;
- rim: the thin edge of light along the key's top and left;
- inner: the shadow falling inside a key that is held down.

Every mask leaves INSET dp around the key's face, which the layer-list drawables leave too, so that the face (a
plain shape in the system's colour) lands exactly on it. Output: app/src/main/res/drawable-<density> for every
density, so that no phone scales a mask.

Run: python3 tools/notification_keys.py (needs Pillow, e.g. in a throwaway venv).
"""

import os

from PIL import Image, ImageChops, ImageDraw, ImageFilter

DENSITIES = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}  # px per dp; the owner's phone is xxhdpi
SS = 4  # supersampling for smooth edges
INSET = 4  # dp of room around the face for the shadows, on every side
RADII = {"": 12, "_dense": 10}  # dp: the app's keys; rows of ten, narrower, take a smaller corner
SIGMA = 1.3  # dp: how soft the shadows are, small enough to fade out within INSET
DARK = (0.9, 1.2)  # dp: offset of the shadow, light from the top left
LIGHT = (-0.9, -0.9)
INNER = (1.0, 1.2)
RIM = 1.0  # dp: thickness of the rim of light

RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
PX = 3  # px per dp of the density being drawn, set by main()


def face(size, radius, shift=(0.0, 0.0)):
    """The key's face as a mask at supersampled size, moved by shift dp."""
    scale = PX * SS
    mask = Image.new("L", (size, size), 0)
    left = INSET * scale + shift[0] * scale
    top = INSET * scale + shift[1] * scale
    right = size - INSET * scale - 1 + shift[0] * scale
    bottom = size - INSET * scale - 1 + shift[1] * scale
    ImageDraw.Draw(mask).rounded_rectangle((left, top, right, bottom), radius=radius * scale, fill=255)
    return mask


def blur(mask, sigma):
    return mask.filter(ImageFilter.GaussianBlur(sigma * PX * SS))


def masks(radius):
    # Square: 2 x (inset + radius) dp plus one stretchable pixel, at the final scale.
    side = round(2 * (INSET + radius) * PX) + 1
    size = side * SS
    plain = face(size, radius)
    shadow_dark = blur(face(size, radius, DARK), SIGMA)
    shadow_light = blur(face(size, radius, LIGHT), SIGMA)
    # The parts of the face that the face moved down and right does not cover: its top and left edge.
    rim = ImageChops.subtract(plain, face(size, radius, (RIM, RIM)))
    rim = blur(rim, 0.15)
    rim = ImageChops.multiply(rim, plain)
    # Inside the face, what a face moved down and right, blurred, leaves uncovered.
    inner = ImageChops.multiply(plain, ImageChops.invert(blur(face(size, radius, INNER), SIGMA)))
    small = {}
    for name, mask in (("shadow_dark", shadow_dark), ("shadow_light", shadow_light), ("rim", rim), ("inner", inner)):
        small[name] = mask.resize((side, side), Image.LANCZOS)
    return side, small


def nine_patch(alpha, side):
    """White with the mask as alpha, framed by the nine-patch markers: stretch at the middle pixel of each axis,
    content over the whole width and height (no padding, so the text keeps the view's own)."""
    out = Image.new("RGBA", (side + 2, side + 2), (0, 0, 0, 0))
    white = Image.new("RGBA", (side, side), (255, 255, 255, 0))
    white.putalpha(alpha)
    out.paste(white, (1, 1))
    black = (0, 0, 0, 255)
    middle = 1 + side // 2
    out.putpixel((middle, 0), black)
    out.putpixel((0, middle), black)
    for i in range(1, side + 1):
        out.putpixel((i, side + 1), black)
        out.putpixel((side + 1, i), black)
    return out


def main():
    global PX
    for density, px in DENSITIES.items():
        PX = px
        out = os.path.join(RES, f"drawable-{density}")
        os.makedirs(out, exist_ok=True)
        for suffix, radius in RADII.items():
            side, parts = masks(radius)
            for name, alpha in parts.items():
                path = os.path.join(out, f"question_key_{name}{suffix}.9.png")
                nine_patch(alpha, side).save(path, optimize=True)
                print(path)


if __name__ == "__main__":
    main()

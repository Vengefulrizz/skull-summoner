"""Turns render.py's picture into the app icons. Usage: python3 pack.py FRAMES_DIR REPO_DIR"""
import os, sys
from PIL import Image

src, repo = sys.argv[1:3]
front = Image.open(os.path.join(src, "f_0_15.png")).convert("RGBA")
front = front.crop(front.getbbox())


def fit(im, canvas, height):
    im = im.resize((round(im.width * height / im.height), height), Image.LANCZOS)
    c = Image.new("RGBA", (canvas, canvas))
    c.alpha_composite(im, ((canvas - im.width) // 2, (canvas - height) // 2))
    return c


fit(front, 432, 250).save(os.path.join(repo, "res/drawable/ic_fg.png"))

# Status bar icon: white where the bone is lit, clear in the hollows.
small = fit(front, 96, 90)
note = Image.new("RGBA", small.size)
for y in range(96):
    for x in range(96):
        r, g, b, a = small.getpixel((x, y))
        ember = r > 150 and g < 90 and b < 60
        lit = 0 if ember else max(0, min(1, (r - 30) / 35))
        note.putpixel((x, y), (255, 255, 255, round(a * lit)))
note.save(os.path.join(repo, "res/drawable/ic_note.png"))

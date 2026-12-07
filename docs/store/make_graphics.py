from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent
ROOT = OUT.parents[1]
MASTERS = ROOT / "design/branding/masters"
FONT = ROOT / "shared/src/commonMain/composeResources/font/quicksand.ttf"
INK = "#39264e"


def font(size, weight):
    face = ImageFont.truetype(FONT, size)
    face.set_variation_by_axes([weight])
    return face


def gradient(size, start, end):
    result = Image.new("RGB", size)
    draw = ImageDraw.Draw(result)
    width, height = size
    for x in range(width):
        fraction = x / (width - 1)
        color = tuple(round(a + (b - a) * fraction) for a, b in zip(start, end))
        draw.line((x, 0, x, height), fill=color)
    return result


def place_pet(canvas, name, center, side):
    with Image.open(MASTERS / f"{name}.png") as original:
        pet = original.convert("RGBA")
    pet = pet.crop(pet.getbbox())
    pet.thumbnail((side, side), Image.Resampling.LANCZOS)
    x, y = center
    canvas.paste(pet, (x - pet.width // 2, y - pet.height // 2), pet)


icon = gradient((512, 512), (206, 186, 245), (144, 112, 206)).convert("RGBA")
place_pet(icon, "cat_normal", (256, 258), 356)
icon.save(OUT / "play_icon_512.png", optimize=True)

graphic = gradient((1024, 500), (255, 247, 233), (231, 216, 251))
draw = ImageDraw.Draw(graphic)
draw.ellipse((559, 63, 934, 438), fill="#efe4fa")
draw.ellipse((616, 121, 884, 389), fill="#f8f0ff")
place_pet(graphic, "rabbit", (825, 212), 193)
place_pet(graphic, "puppy", (675, 292), 225)
draw.text((77, 144), "PawQuest", font=font(87, 700), fill=INK, anchor="lt")
draw.text((83, 254), "Cùng thú cưng xây dựng\nthói quen mỗi ngày", font=font(34, 600),
          fill=INK, spacing=13, anchor="la")
graphic.save(OUT / "play_feature_graphic_1024x500.png", optimize=True)

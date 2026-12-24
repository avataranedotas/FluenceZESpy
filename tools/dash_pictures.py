"""Changes the power scale of the dashboard pictures of Fluence ZE Spy for the Kangoo: linear up to 60 kW, with a
light orange background from 44 kW.

Usage: python tools/dash_pictures.py [font file]

Needs Pillow. Only the right half between the outer ring and the moon is drawn again, so it can be run repeatedly.
The scale has to match Page2.gaugePosition().
"""
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFont

FOLDER = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'res', 'drawable')
CENTRE_X, CENTRE_Y = 305, 302
INNER, OUTER = 175, 285         #radius of the area with the scale
CLEAN = math.radians(9)         #here is no text, between "kW" and "10", counted from the top
FULL_SCALE = 60                 #kW
HIGH_POWER = 44                 #kW, from here the background is orange
ORANGE = (255, 128, 0)
ZOOM = 4


def point(radius, angle):
    return CENTRE_X + radius * math.sin(angle), CENTRE_Y - radius * math.cos(angle)


def draw(name, colour, tint, font_file):
    path = os.path.join(FOLDER, name + '.png')
    picture = Image.open(path).convert('RGBA')
    source = picture.copy()
    background = Image.new('RGBA', picture.size, ORANGE + (0,))
    start = math.radians(HIGH_POWER / FULL_SCALE * 89.5)
    for y in range(CENTRE_Y - OUTER, 300):
        for x in range(CENTRE_X, CENTRE_X + OUTER):
            radius = math.hypot(x - CENTRE_X, y - CENTRE_Y)
            #the line of 5 kW is above "kW"
            first = math.radians(5.5) if radius > 240 else CLEAN
            if INNER <= radius <= OUTER and math.atan2(x - CENTRE_X, CENTRE_Y - y) > first:
                clean_x, clean_y = point(radius, CLEAN)
                picture.putpixel((x, y), source.getpixel((round(clean_x), round(clean_y))))
                #the edge is smooth over one pixel
                cover = (math.atan2(x - CENTRE_X, CENTRE_Y - y) - start) * radius + 0.5
                background.putpixel((x, y), ORANGE + (round(255 * tint * min(1.0, max(0.0, cover))),))
    #below the gloss of the picture
    picture = Image.alpha_composite(background, picture)

    scale = Image.new('RGBA', (picture.width * ZOOM, picture.height * ZOOM), colour + (0,))
    pen = ImageDraw.Draw(scale)
    font = ImageFont.truetype(font_file, 28 * ZOOM)
    for power in range(5, FULL_SCALE + 1, 5):
        #the last one would be hidden by the frame
        angle = math.radians(min(power / FULL_SCALE * 89.5, 88.6))
        ends = [tuple(ZOOM * c for c in point(radius, angle)) for radius in (246, 258)]
        pen.line(ends, fill=colour + (255,), width=6 * ZOOM)
        if power % 10 == 0:
            #so that the text of the last one ends above the frame
            x, y = point(220, min(angle, math.radians(86)))
            pen.text((x * ZOOM, y * ZOOM), str(power), fill=colour + (255,), font=font, anchor='mm')
    picture.alpha_composite(scale.resize(picture.size, Image.LANCZOS))
    picture.save(path, optimize=True)


font_name = sys.argv[1] if len(sys.argv) > 1 else 'DejaVuSans.ttf'
for picture_name in ('dash', 'dash_mi'):
    draw(picture_name, (0, 0, 0), 0.18, font_name)
for picture_name in ('dash_noite', 'dash_noite_mi'):
    draw(picture_name, (255, 255, 255), 0.32, font_name)

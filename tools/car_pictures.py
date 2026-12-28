"""Draws the pictures of the car and of its battery and writes them as Android vector drawables.

Usage: python tools/car_pictures.py [folder for SVG previews]

The outlines are own drawings. Each class has its own coordinates, which to_picture() scales. Those of the
Maxi are mirrored: a side view with the front on the right, about 1160 units long.
"""
import math
import os
import sys

WIDTH, HEIGHT = 520, 260

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'res', 'drawable')

VALUES = os.path.join(OUT, '..', 'values')

#The user selects these colours in the settings, see CarPicture.java. The names are attributes of a theme.
BODY, BODY_TOP, BODY_UPPER, BODY_LOWER, BODY_EDGE, BODY_LIGHT, BODY_DARK, SEAM = PAINT = [
    '?attr/' + name for name in ('carBody', 'carBodyTop', 'carBodyUpper', 'carBodyLower', 'carBodyEdge',
                                 'carBodyLight', 'carBodyDark', 'carSeam')]
REAR_WINDOW, OUTLINE = '?attr/carRearWindow', '?attr/carOutline'

BODY_COLOURS = [
    ('White', '#EDF0F1'), ('Silver', '#C3C9CC'), ('Grey', '#8B9499'), ('Graphite', '#50585D'),
    ('Black', '#25292C'), ('Beige', '#D3C5A5'), ('Brown', '#6E4F3A'), ('Yellow', '#F0C419'),
    ('Orange', '#E57A22'), ('Red', '#C62F2B'), ('Burgundy', '#7B2234'), ('Light blue', '#7FB2DD'),
    ('Blue', '#3E76B4'), ('Navy', '#223C6B'), ('Light green', '#86B84C'), ('Dark green', '#2C6647')]
TINTS = ['#%02X%02X%02X' % tuple(round(a + (b - a) * i / 7) for a, b in ((245, 18), (248, 23), (249, 26)))
         for i in range(8)]
NIGHT_OUTLINE = '#B8C4CA'

#front and front side windows
CLEAR = (0, '#FFFFFF'), (0.5, '#FAFCFD'), (1, '#E4EBEE')
REFLECTION = '#9DB2BC', 0.22

#the icon of the app does not change with the settings
ICON_PAINT = dict(zip(PAINT + [OUTLINE], (
    '#F4F6F7', '#FFFFFF', '#FFFFFF', '#DCE1E3', '#B9C2C6', '#FFFFFF', '#8D989D', '#59646A', '#00000000')))
BLACK, GLASS = '#25292C', '#1C2328'
ORANGE, CABLE = '#F08A1C', '#3FA9D6'


#the tones of the body for one colour, in the order of PAINT
def tones(colour):
    rgb = [int(colour[i:i + 2], 16) for i in (1, 3, 5)]
    luminance = (0.3 * rgb[0] + 0.59 * rgb[1] + 0.11 * rgb[2]) / 255
    light, dark = min(1, 0.35 + 1.6 * luminance), 1 - 0.62 * luminance

    def mix(target, part):
        return '#%02X%02X%02X' % tuple(round(v + (target - v) * part) for v in rgb)

    seam = mix(255, 0.28) if luminance < 0.25 else mix(0, 0.72 * dark + 0.1)
    return [colour, mix(255, 0.62 * light), mix(255, 0.26 * light), mix(0, 0.25 * dark), mix(0, 0.5 * dark),
            mix(255, 0.6 * light), mix(0, 0.62 * dark), seam]


class Picture:

    width, height = WIDTH, HEIGHT
    scale = 0.3716

    def __init__(self):
        self.items = []

    def to_picture(self, x, y):
        return (1450 - x) * self.scale + 12, (y - 158) * self.scale + 36

    #A smooth curve through the points. A point with a third element is a corner.
    def curve(self, points, closed=True):
        p = [self.to_picture(q[0], q[1]) for q in points]
        corner = [len(q) > 2 for q in points]
        n = len(p)

        def tangent(i):
            if corner[i] or (not closed and i in (0, n - 1)):
                return 0.0, 0.0
            a, b = p[(i - 1) % n], p[(i + 1) % n]
            length = math.hypot(b[0] - a[0], b[1] - a[1]) or 1.0
            return (b[0] - a[0]) / length, (b[1] - a[1]) / length

        d = 'M%.1f,%.1f' % p[0]
        for i in range(n if closed else n - 1):
            j = (i + 1) % n
            third = math.hypot(p[j][0] - p[i][0], p[j][1] - p[i][1]) / 3
            a, b = tangent(i), tangent(j)
            d += 'C%.1f,%.1f %.1f,%.1f %.1f,%.1f' % (
                p[i][0] + a[0] * third, p[i][1] + a[1] * third,
                p[j][0] - b[0] * third, p[j][1] - b[1] * third, p[j][0], p[j][1])
        return d + ('Z' if closed else '')

    def add(self, d, fill=None, alpha=1.0, stroke=None, width=0.0, gradient=None):
        self.items.append(dict(d=d, fill=fill, alpha=alpha, stroke=stroke, width=width, gradient=gradient))

    def shape(self, points, fill, alpha=1.0, **more):
        self.add(self.curve(points), fill, alpha, **more)

    def line(self, points, color, width, alpha=1.0):
        self.add(self.curve(points, False), None, alpha, color, width)

    def polygon(self, points, fill, alpha=1.0):
        self.shape([(x, y, 1) for x, y in points], fill, alpha)

    def ellipse(self, x, y, rx, ry, fill, alpha=1.0, **more):
        cx, cy = self.to_picture(x, y)
        rx, ry = rx * self.scale, ry * self.scale
        self.add('M%.1f,%.1fa%.1f,%.1f 0 1,0 %.1f,0a%.1f,%.1f 0 1,0 %.1f,0Z'
                 % (cx - rx, cy, rx, ry, 2 * rx, rx, ry, -2 * rx), fill, alpha, **more)

    #from top to bottom, y in the units of the car
    def vertical(self, y0, y1, *stops):
        return [self.to_picture(0, y0)[1], self.to_picture(0, y1)[1], stops]

    #replaces the attributes of the theme by colours
    def painted(self, colours):
        def paint(value):
            return colours.get(value, value)

        for item in self.items:
            item['fill'], item['stroke'] = paint(item['fill']), paint(item['stroke'])
            if item['gradient']:
                y0, y1, stops = item['gradient']
                item['gradient'] = [y0, y1, [(offset, paint(colour)) for offset, colour in stops]]
        return self

    def svg(self, background):
        out = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %d %d">' % (self.width, self.height),
               '<rect width="100%%" height="100%%" fill="%s"/>' % background]
        for i, item in enumerate(self.items):
            fill = item['fill'] or 'none'
            if item['gradient']:
                y0, y1, stops = item['gradient']
                out.append('<linearGradient id="g%s%d" gradientUnits="userSpaceOnUse" x1="0" x2="0" y1="%.1f" y2="%.1f">%s'
                           '</linearGradient>' % (id(self), i, y0, y1, ''.join(
                               '<stop offset="%s" stop-color="%s"/>' % s for s in stops)))
                fill = 'url(#g%s%d)' % (id(self), i)
            stroke = ' stroke="%s" stroke-width="%s" stroke-linecap="round" stroke-linejoin="round"' % (
                item['stroke'], item['width']) if item['stroke'] else ''
            out.append('<path d="%s" fill="%s" opacity="%s"%s/>' % (item['d'], fill, item['alpha'], stroke))
        return '\n'.join(out + ['</svg>'])

    def vector_drawable(self):
        out = ['<?xml version="1.0" encoding="utf-8"?>',
               '<!-- Generated by tools/car_pictures.py, do not edit. -->',
               '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
               '    xmlns:aapt="http://schemas.android.com/aapt"',
               '    android:width="%ddp"\n    android:height="%ddp"' % (self.width, self.height),
               '    android:viewportWidth="%d"\n    android:viewportHeight="%d">' % (self.width, self.height)]
        for item in self.items:
            out.append('    <path android:pathData="%s"' % item['d'])
            end = ' />'
            if item['gradient']:
                y0, y1, stops = item['gradient']
                end = ('>\n        <aapt:attr name="android:fillColor">\n            <gradient android:type="linear"'
                       ' android:startX="0" android:endX="0" android:startY="%.1f" android:endY="%.1f">\n%s'
                       '            </gradient>\n        </aapt:attr>\n    </path>'
                       % (y0, y1, ''.join('                <item android:offset="%s" android:color="%s" />\n'
                                          % s for s in stops)))
            if item['fill']:
                if not item['gradient']:
                    out.append('        android:fillColor="%s"' % item['fill'])
                out.append('        android:fillAlpha="%s"' % item['alpha'])
            if item['stroke']:
                out.append('        android:strokeColor="%s" android:strokeWidth="%s" android:strokeAlpha="%s"'
                           % (item['stroke'], item['width'], item['alpha']))
                out.append('        android:strokeLineCap="round" android:strokeLineJoin="round"')
            out[-1] += end
        return '\n'.join(out + ['</vector>', ''])


def wheel(p, x, y, rx, ry, rim_x, rim_y, rim_rx, rim_ry):
    p.ellipse(x, y, rx, ry, '#1B1D1F')
    p.ellipse(rim_x, rim_y, rim_rx * 1.13, rim_ry * 1.13, '#303437')
    p.ellipse(rim_x, rim_y, rim_rx, rim_ry, '#8F969B')

    def at(angle, radius):
        a = math.radians(angle)
        return rim_x + math.cos(a) * radius * rim_rx, rim_y + math.sin(a) * radius * rim_ry

    for k in range(6):
        a = 30 + 60 * k
        p.polygon([at(a - 28, 0.2), at(a - 17, 0.94), at(a, 0.97), at(a + 17, 0.94), at(a + 28, 0.2)], '#DDE1E4')
        hole = at(a + 30, 0.66)
        p.ellipse(hole[0], hole[1], rim_rx * 0.16, rim_ry * 0.16, '#34393D')
    p.ellipse(rim_x, rim_y, rim_rx * 0.27, rim_ry * 0.27, '#B4BABE', stroke='#6D7479', width=0.6)


#motor, battery and the high voltage cables. The flap for charging is at the front.
def high_voltage(p, alpha):
    motor = [(1215, 432), (1240, 420), (1310, 426), (1322, 445), (1318, 500), (1296, 520), (1228, 512), (1212, 490)]
    p.shape(motor, '#C9D3DA', alpha * 0.8, stroke='#46545C', width=0.8)
    p.line([(1222, 452), (1316, 458)], '#46545C', 0.8, alpha)
    p.ellipse(1262, 487, 20, 20, '#8FA0AA', alpha, stroke='#46545C', width=0.8)
    p.polygon([(640, 512), (900, 542), (900, 592), (640, 560)], '#55636B', alpha * 0.85)
    p.polygon([(640, 512), (660, 499), (915, 528), (900, 542)], '#8595A0', alpha * 0.9)
    for x in (692, 744, 796, 848):
        y = 512 + (x - 640) * 0.1154
        p.line([(x, y), (x, y + 49)], '#A9B7C0', 0.7, alpha)
    p.line([(1404, 452), (1375, 440), (1345, 446), (1318, 446)], ORANGE, 1.8, alpha)
    p.line([(1216, 480), (1170, 470), (1110, 500), (1050, 560), (980, 572), (900, 566)], ORANGE, 1.8, alpha)


def maxi():
    p = Picture()
    p.shape([(310, 600), (420, 585), (800, 610), (1250, 660), (1440, 664), (1452, 690), (1330, 728), (1180, 738),
             (900, 690), (600, 640), (400, 632)], '#000000', 0.28)

    #roof rails
    p.polygon([(360, 187), (395, 172), (404, 172), (398, 183)], BLACK)
    p.polygon([(566, 167), (581, 167), (577, 183), (554, 183)], BLACK)
    p.shape([(718, 167, 1), (745, 170), (782, 184, 1), (735, 184, 1)], BLACK)
    p.line([(400, 176), (560, 169), (640, 167), (722, 168)], '#C8CDD0', 2.0)

    p.line([(1010, 216), (970, 145)], BLACK, 0.9)
    p.polygon([(1003, 220), (1007, 208), (1012, 208), (1018, 221)], BLACK)

    #body
    roof = [(322, 196), (345, 188), (400, 182), (520, 179), (640, 178)]
    front = [(780, 181), (880, 190), (960, 206), (1015, 220), (1040, 228), (1090, 262), (1150, 308), (1200, 352),
             (1245, 360), (1300, 373), (1338, 387), (1366, 406), (1392, 419), (1412, 455), (1426, 492), (1441, 508),
             (1446, 545), (1441, 590), (1437, 625), (1429, 652), (1410, 665), (1380, 668), (1307, 667, 1),
             (1055, 640, 1), (990, 631), (740, 588)]
    rear = [(600, 567), (480, 556, 1), (338, 530, 1), (312, 515), (301, 490), (298, 440),
            (297, 400), (294, 360), (297, 320), (303, 275), (312, 230)]
    p.shape(roof + front + rear, None, stroke=OUTLINE, width=3.4)
    p.shape(roof + front + rear, BODY, gradient=p.vertical(
        178, 665, (0, BODY_TOP), (0.12, BODY_UPPER), (0.5, BODY), (0.8, BODY_LOWER), (1, BODY_DARK)),
        stroke=SEAM, width=0.7)

    #light on the shoulders above the wheels
    p.shape([(332, 408), (370, 390), (430, 388), (500, 400), (555, 428), (545, 445), (480, 436), (440, 428),
             (380, 415), (340, 425)], '#FFFFFF', 0.16)
    p.shape([(1062, 500), (1090, 465), (1140, 443), (1190, 437), (1250, 450), (1300, 485), (1320, 520),
             (1290, 515), (1240, 495), (1180, 484), (1120, 495), (1085, 520)], '#FFFFFF', 0.2)
    p.shape([(1196, 386, 1), (1228, 362, 1), (1300, 375), (1345, 394), (1386, 420, 1), (1374, 432, 1), (1330, 414),
             (1260, 398)], '#FFFFFF', 0.4)

    #wheels
    p.shape([(326, 495), (328, 470), (342, 450), (365, 442), (385, 444), (410, 456), (430, 470), (448, 484),
             (462, 510), (474, 535), (480, 556, 1), (400, 575, 1), (338, 530, 1)], '#101214')
    p.shape([(1053, 640, 1), (1058, 590), (1080, 550), (1110, 525), (1145, 512), (1180, 508), (1220, 514),
             (1260, 535), (1290, 565), (1304, 600), (1308, 667, 1), (1180, 690, 1)], '#101214')
    p.line([(326, 495), (328, 470), (342, 450), (365, 442), (385, 444), (410, 456), (430, 470), (448, 484)],
           BODY_LIGHT, 0.8, 0.7)
    p.line([(1054, 628), (1060, 585), (1080, 550), (1110, 525), (1145, 512), (1180, 508), (1220, 514), (1260, 535),
            (1290, 565), (1305, 600), (1308, 650)], BODY_LIGHT, 0.9, 0.7)
    wheel(p, 408, 540, 72, 73, 395, 544, 41, 49)
    wheel(p, 1179, 632, 104, 95, 1175, 639, 69, 63)

    #rear lights and trim
    p.shape([(322, 194, 1), (331, 191, 1), (318, 228), (308, 275, 1), (301, 275, 1), (310, 230)], BLACK)
    p.shape([(301, 276, 1), (309, 276, 1), (304, 312), (301, 362, 1), (294, 362, 1), (295, 320)], '#C4322F')
    p.polygon([(294, 363), (301, 363), (303, 427), (295, 427)], BLACK)
    p.line([(302, 430), (318, 446), (340, 458)], SEAM, 0.6)
    p.shape([(449, 483, 1), (500, 493), (525, 508), (540, 528), (548, 545), (540, 549), (480, 541, 1), (470, 525)],
            BLACK)

    for x, y in ((-3, 3), (3, 0)):
        p.line([(553 + x, 250 + y), (546 + x, 300 + y), (544 + x, 345 + y), (560 + x, 368 + y),
                (620 + x, 376 + y), (690 + x, 381 + y)], BODY_LIGHT, 1.6, 0.5)
    quarter = [(355, 223), (420, 221), (480, 221), (512, 226), (523, 245), (518, 275), (510, 320), (503, 342),
               (485, 352), (440, 350), (370, 343), (345, 338), (333, 320), (333, 295), (340, 255), (345, 232)]
    sliding = [(575, 223), (640, 221), (700, 223), (718, 235), (720, 260), (716, 310), (710, 350), (700, 372),
               (680, 375), (620, 369), (565, 362), (550, 350), (547, 320), (551, 280), (560, 240)]
    for window in (quarter, sliding):
        p.shape(window, REAR_WINDOW, stroke=BLACK, width=0.8)
    p.polygon([(352, 228), (410, 226), (385, 338), (340, 331)], '#FFFFFF', 0.1)
    p.polygon([(585, 228), (650, 226), (625, 364), (560, 356)], '#FFFFFF', 0.1)
    #rail and outline of the sliding door
    p.shape([(368, 350), (388, 351, 1), (517, 364, 1), (517, 379, 1), (385, 371, 1), (368, 369), (364, 360)],
            BLACK)
    p.line([(741, 198, 1), (580, 194), (553, 200), (540, 215), (530, 250), (520, 300), (517, 350), (518, 383),
            (526, 430), (538, 475), (553, 515), (566, 543), (578, 554), (600, 558), (743, 575)], SEAM, 0.8)
    p.ellipse(690, 424, 16, 14, BODY_DARK, 0.6)
    p.line([(667, 420), (690, 422), (715, 427)], BLACK, 3.0)
    strip = [(567, 473, 1), (660, 483), (734, 491, 1), (734, 510, 1), (640, 498), (580, 489), (572, 482)]

    #front door
    p.shape([(760, 260), (766, 236), (790, 227), (830, 231), (870, 238), (910, 251), (950, 272), (985, 298),
             (1012, 324), (1030, 350), (1039, 378), (1030, 402), (1010, 404), (900, 394), (785, 385), (767, 370),
             (761, 320)], BLACK)
    p.shape([(771, 262), (776, 239), (792, 233), (830, 238), (870, 245), (905, 256), (945, 278), (978, 304),
             (1003, 332), (1012, 352, 1), (1012, 395, 1), (900, 386), (788, 377), (774, 364), (770, 315)], GLASS,
            gradient=p.vertical(233, 395, *CLEAR))
    p.polygon([(885, 250), (925, 266), (895, 385), (850, 381)], *REFLECTION)
    p.line([(747, 198), (738, 260), (733, 350), (734, 450), (738, 520), (743, 575)], SEAM, 0.9)
    p.line([(748, 198, 1), (830, 202), (900, 218), (950, 238), (1000, 272), (1035, 315), (1052, 360), (1055, 410),
            (1050, 470), (1042, 530), (1030, 580), (1018, 605), (1005, 611), (985, 610), (743, 575)], SEAM, 0.8)
    p.ellipse(778, 431, 16, 14, BODY_DARK, 0.6)
    p.line([(750, 427), (778, 429), (802, 434)], BLACK, 3.0)
    p.shape(strip, BLACK)
    p.shape([(735, 490, 1), (870, 503), (1010, 523, 1), (1003, 540), (993, 542), (860, 527), (736, 509, 1)], BLACK)

    #mirror
    p.shape([(985, 366, 1), (1028, 364, 1), (1041, 366), (1038, 390), (1025, 406), (1009, 404), (1006, 384)], BLACK)
    p.shape([(968, 350), (974, 332), (988, 323), (1005, 321), (1020, 330), (1026, 350), (1028, 366, 1),
             (985, 370, 1), (971, 364)], BODY_UPPER, stroke=SEAM, width=0.6)

    #windscreen
    p.shape([(963, 224, 1), (1015, 221), (1040, 228), (1090, 262), (1150, 308), (1200, 352, 1), (1180, 366),
             (1132, 373, 1), (1110, 358), (1085, 335), (1040, 285), (1000, 248)], '#B9CDD3',
            gradient=p.vertical(221, 373, *CLEAR), stroke=SEAM, width=0.7)
    p.shape([(1130, 373, 1), (1180, 356), (1225, 362), (1229, 371), (1204, 384), (1178, 387), (1145, 380)], BLACK)

    #front
    p.line([(1052, 352), (1092, 350)], SEAM, 0.6)
    p.line([(1196, 387), (1260, 399), (1322, 415)], SEAM, 0.6)
    p.line([(1275, 550), (1303, 546), (1335, 522), (1368, 493)], SEAM, 0.7)
    p.polygon([(1070, 413), (1091, 425), (1072, 436)], '#E8E6E0')
    p.shape([(1318, 418), (1335, 415), (1365, 432), (1390, 465), (1405, 490), (1414, 502, 1), (1398, 504),
             (1372, 496), (1345, 475), (1325, 445)], '#E6EEF1', stroke='#52646C', width=0.8)
    p.shape([(1350, 440), (1372, 452), (1388, 478), (1384, 490), (1362, 478), (1350, 458)], '#A9BCC5',
            stroke='#7A8D96', width=0.6)
    p.shape([(1390, 421, 1), (1411, 455), (1424, 492, 1), (1412, 492), (1398, 462), (1386, 436)], BODY_DARK, 0.55)
    p.shape([(1380, 541, 1), (1420, 539), (1441, 520, 1), (1448, 545), (1444, 575), (1428, 578), (1405, 570),
             (1390, 556)], BLACK)
    p.ellipse(1426, 621, 8, 20, '#CFDDE1', stroke='#52646C', width=0.6)

    high_voltage(p, 0.8)
    return p


#The short van, seen from the front left. The coordinates are 818 units wide.
class Van(Picture):

    scale = 0.73

    def to_picture(self, x, y):
        return (x - 172) * self.scale + 12, (y - 60) * self.scale + 4


def van_high_voltage(p, alpha):
    p.shape([(244, 243), (275, 242), (305, 246), (311, 262), (302, 278), (250, 276), (241, 258)], '#C9D3DA',
            alpha * 0.8, stroke='#46545C', width=0.8)
    p.line([(246, 253), (306, 256)], '#46545C', 0.8, alpha)
    p.ellipse(278, 267, 11, 11, '#8FA0AA', alpha, stroke='#46545C', width=0.8)
    p.polygon([(530, 292), (664, 257), (664, 286), (530, 324)], '#55636B', alpha * 0.85)
    p.polygon([(530, 292), (512, 281), (640, 247), (664, 257)], '#8595A0', alpha * 0.9)
    for x in (557, 584, 611, 638):
        y = 292 - (x - 530) * 0.2612
        p.line([(x, y), (x, y + 31.5)], '#A9B7C0', 0.7, alpha)
    p.line([(197, 256), (212, 264), (228, 261), (242, 259)], ORANGE, 1.8, alpha)
    p.line([(311, 262), (345, 290), (395, 292), (430, 278), (468, 260), (505, 276), (530, 304)], ORANGE, 1.8, alpha)


def transporter(icon=False):
    if icon:
        side = (0, '#5D7480'), (0.45, '#34444D'), (1, GLASS)
        front = (0, '#6F8B95'), (0.5, '#465862'), (1, '#2A353B')
        side_reflection, front_reflection = ('#FFFFFF', 0.12), ('#FFFFFF', 0.35)
    else:
        side = front = CLEAR
        side_reflection = front_reflection = REFLECTION
    p = Van()
    p.shape([(182, 352), (300, 372), (420, 395), (490, 402), (600, 356), (715, 334), (742, 318), (700, 300),
             (500, 330), (300, 350)], '#000000', 0.28)

    p.line([(432, 94), (447, 61)], BLACK, 0.9)

    #body
    body = [(272, 191), (300, 160), (330, 128), (352, 108), (375, 97), (400, 88), (440, 80), (500, 73), (560, 72),
             (620, 74), (670, 78), (708, 84, 1), (718, 105), (727, 140), (732, 190), (733, 240), (729, 262),
             (722, 282, 1), (700, 290, 1), (668, 298, 1), (498, 350, 1), (450, 330, 1), (408, 374, 1), (398, 377),
             (380, 379), (350, 380), (310, 377), (260, 368), (210, 357), (186, 349), (177, 340), (174, 318),
             (172, 296), (174, 276), (182, 262), (188, 248), (192, 226), (203, 213), (220, 205), (245, 198)]
    p.shape(body, None, stroke=OUTLINE, width=3.4)
    p.shape(body, BODY, gradient=p.vertical(73, 380, (0, BODY_UPPER), (0.5, BODY), (0.8, BODY_LOWER), (1, BODY_EDGE)),
            stroke=SEAM, width=0.7)

    #the side is darker than the front, the hood is lighter
    p.shape([(519, 111, 1), (560, 92), (596, 88), (708, 84, 1), (718, 105), (727, 140), (732, 190), (733, 240),
             (722, 282, 1), (668, 298, 1), (498, 350, 1), (505, 325), (501, 300), (490, 280), (472, 273), (452, 280),
             (425, 300, 1), (404, 262), (420, 225), (470, 200), (486, 184), (505, 140)], BODY_DARK, 0.2)
    p.shape([(272, 193, 1), (245, 199), (220, 206), (205, 214), (197, 226, 1), (240, 232), (300, 238), (350, 239, 1),
             (385, 225), (430, 210), (464, 202, 1), (432, 208), (370, 204)], '#FFFFFF', 0.33)
    p.shape([(420, 294), (440, 270), (470, 260), (495, 268), (508, 290), (507, 300, 1), (490, 279), (472, 272),
             (452, 279), (434, 297)], '#FFFFFF', 0.2)
    p.shape([(676, 262), (686, 240), (702, 224), (718, 222), (728, 235), (727, 246, 1), (712, 229), (697, 235),
             (684, 249)], '#FFFFFF', 0.2)

    #wheels
    p.shape([(668, 298, 1), (676, 268), (685, 248), (698, 234), (712, 229), (722, 236), (727, 252), (724, 282, 1),
             (700, 320, 1), (680, 318)], '#101214')
    p.ellipse(691, 290, 26, 41, '#141617')
    p.shape([(408, 374, 1), (412, 350), (422, 320), (435, 297), (452, 280), (472, 273), (490, 280), (501, 300),
             (505, 325), (498, 350, 1), (470, 370, 1)], '#101214')
    p.ellipse(441, 348, 34, 54, '#141617')
    wheel(p, 701, 288, 23, 43, 704, 285, 14.5, 30)
    wheel(p, 459, 346, 33, 56, 463, 344, 25, 40)

    #rear
    p.line([(708, 84), (718, 105), (727, 140), (732, 190), (733, 240)], BLACK, 1.3)
    p.line([(728, 146), (731, 170), (733, 200)], '#C4322F', 1.8)

    #closed side with a pressed field
    p.shape([(614, 106), (640, 101), (680, 101), (701, 105), (713, 122), (720, 148), (722, 164), (712, 173),
             (680, 182), (640, 190), (628, 187), (622, 160), (616, 128)], '#FFFFFF', 0.15, stroke=BODY_LIGHT, width=1.0)
    p.line([(616, 104), (640, 99), (682, 99), (703, 104), (715, 121), (722, 150)], SEAM, 0.6, 0.6)
    p.shape([(704, 191), (713, 189), (716, 207), (706, 210)], '#FFFFFF', 0.12, stroke=SEAM, width=0.4)

    #door
    p.shape([(511, 200), (512, 170), (516, 150), (530, 130), (550, 115), (575, 107), (590, 108), (597, 125),
             (603, 160), (606, 184), (600, 195), (560, 203), (518, 212)], BLACK)
    p.shape([(516, 200), (516, 170), (521, 152), (533, 134), (552, 119), (576, 111), (588, 112), (593, 128),
             (599, 160), (601, 188, 1), (560, 198), (517, 207, 1)], GLASS,
            gradient=p.vertical(111, 207, *side))
    p.polygon([(566, 115), (583, 111), (590, 190), (572, 195)], *side_reflection)
    p.line([(595, 88, 1), (560, 94), (535, 108), (515, 132), (507, 165), (506, 190), (508, 230), (512, 280),
            (515, 325), (517, 334, 1), (560, 325), (612, 309)], SEAM, 0.8)
    p.line([(595, 88), (610, 120), (618, 165), (621, 210), (620, 260), (612, 309)], SEAM, 0.8)
    p.ellipse(606, 221, 6, 7, BODY_DARK, 0.6)
    p.line([(599, 224), (616, 220)], BLACK, 2.4)
    p.polygon([(525, 281), (600, 262), (673, 243), (669, 252), (600, 272), (530, 292)], BLACK)
    p.polygon([(496, 224), (503, 217), (505, 231)], '#E8E6E0')

    #mirror
    p.polygon([(512, 194), (530, 193), (542, 199), (515, 207)], BLACK)
    p.shape([(522, 182), (525, 169), (540, 163), (559, 163), (564, 175), (563, 190), (555, 197), (540, 199),
             (528, 196)], BODY, stroke=SEAM, width=0.6)

    #windscreen
    p.shape([(272, 191, 1), (300, 160), (330, 128), (355, 107), (400, 103), (450, 102), (500, 106), (519, 110, 1),
             (505, 140), (490, 170), (480, 190), (465, 201), (432, 207), (370, 203), (310, 199), (273, 197, 1)], BLACK)
    p.shape([(287, 187, 1), (306, 162), (334, 133), (360, 111), (410, 107), (460, 106), (510, 112, 1), (497, 140),
             (482, 170), (470, 190), (430, 199), (370, 197), (320, 193)], GLASS,
            gradient=p.vertical(106, 199, *front))
    p.polygon([(316, 188), (326, 156), (352, 130), (385, 114), (413, 114), (401, 180), (370, 183), (345, 190)],
              *front_reflection)
    p.line([(285, 185), (305, 189), (327, 198)], BLACK, 1.3)
    p.line([(330, 195), (365, 193), (400, 200)], BLACK, 1.3)
    p.polygon([(426, 99), (432, 91), (436, 95), (430, 99)], BLACK)

    #front
    p.line([(218, 227), (240, 232), (265, 236), (310, 238), (350, 239)], SEAM, 0.6)
    p.line([(200, 267), (220, 274), (245, 281), (290, 282), (320, 282)], SEAM, 1.0)
    p.line([(388, 271), (405, 288), (420, 299), (432, 301)], SEAM, 0.7)
    p.shape([(197, 226), (212, 224), (226, 236), (227, 250), (216, 258), (204, 256), (196, 243)], '#FFFFFF', 0.12,
            stroke=SEAM, width=0.6)
    p.shape([(319, 286, 1), (325, 270), (340, 250), (360, 234), (385, 226), (398, 228), (406, 240), (402, 258),
             (390, 270), (370, 278), (345, 282)], '#E6EEF1', stroke='#52646C', width=0.9)
    p.shape([(350, 258), (361, 241), (377, 235), (387, 244), (380, 261), (362, 268)], '#A9BCC5', stroke='#7A8D96',
            width=0.6)
    p.ellipse(336, 272, 6, 7, '#A9BCC5', stroke='#7A8D96', width=0.5)
    p.shape([(191, 246, 1), (193, 228), (202, 215), (206, 217), (198, 230), (194, 250, 1)], '#E6EEF1',
            stroke='#52646C', width=0.5)
    p.shape([(175, 275, 1), (205, 288), (250, 296), (310, 300), (350, 301), (382, 298, 1), (378, 310), (365, 322),
             (340, 327), (300, 326), (250, 318), (205, 311), (178, 302), (172, 292)], '#33393D')
    p.shape([(190, 285, 1), (230, 293), (305, 301, 1), (300, 310), (250, 306), (194, 296)], '#15181A')
    p.shape([(185, 313, 1), (240, 325), (310, 333, 1), (315, 338), (310, 350), (300, 362), (260, 360), (220, 352),
             (199, 342), (190, 328)], '#15181A')
    for x in range(207, 300, 18):
        y = 313 + (x - 185) * 0.16
        p.line([(x, y + 6), (x + 6, min(y + 38, 360))], BODY, 0.9)
    p.line([(190, 325), (250, 337), (312, 345)], BODY_LIGHT, 1.4)
    p.line([(196, 338), (250, 349), (306, 356)], BODY_LIGHT, 1.4)
    p.polygon([(208, 302), (273, 312), (273, 331), (208, 321)], '#F2F4F5')
    p.ellipse(343, 350, 12, 13, '#FFFFFF', 0.2)
    p.ellipse(344, 350, 7, 9, '#CFDDE1', stroke='#52646C', width=0.6)
    p.ellipse(179, 319, 2.5, 8, '#CFDDE1', stroke='#52646C', width=0.4)

    van_high_voltage(p, 0.8)
    return p


#the charging station and the cable to the front, in the coordinates of the picture
def station(p):
    def rectangle(x0, y0, x1, y1, fill):
        p.add('M%d,%dL%d,%dL%d,%dL%d,%dZ' % (x0, y0, x1, y0, x1, y1, x0, y1), fill)

    p.add('M474,150Q474,142 482,142L506,142Q513,142 513,150L513,254L474,254Z', '#DDE3E6',
          stroke='#8A969C', width=0.8)
    p.add('M505,142.4Q513,142 513,150L513,254L505,254Z', '#B4BEC3')
    rectangle(480, 150, 500, 162, '#33424A')
    rectangle(472, 172, 480, 184, '#4CAF50')
    p.add('M474,178C452,182 462,236 440,250C420,257 300,256 200,256C120,256 40,258 20,250C2,242 4,190 10,166'
          'C13,154 18,148 27,146', None, 1.0, CABLE, 2.4)


#drawn over the car while it is charging
def maxi_charging():
    p = Picture()
    high_voltage(p, 1.0)
    station(p)
    p.ellipse(1408, 454, 13, 15, '#2C5F77', stroke=CABLE, width=1.0)
    return p


def transporter_charging():
    p = Van()
    van_high_voltage(p, 1.0)
    #the open flap
    p.shape([(195, 226), (208, 220), (224, 230), (229, 245), (218, 258), (204, 257), (195, 243)], BODY,
            stroke=SEAM, width=0.8)
    station(p)
    p.ellipse(193, 255, 7, 8, '#2C5F77', stroke=CABLE, width=1.0)
    return p


#The battery seen from above. The coordinates are 838 units wide.
class Battery(Picture):

    width, height = 180, 160
    scale = 0.272

    def to_picture(self, x, y):
        return (x - 405) * self.scale + 90, (y - 340) * self.scale + 79

    #the pressed diamonds of the cover, as lines in two directions within the outline
    def diamonds(self, outline, light, dark):
        for (dx, dy), (sx, sy) in (((4, 34), (15, 5.3)), ((59, -11), (15, 5.3))):
            d = ''
            for k in range(-60, 80):
                x, y = 388 + 2 * k * sx, 98 + 2 * k * sy
                cuts = []
                for (ax, ay), (bx, by) in zip(outline, outline[1:] + outline[:1]):
                    side_a = (ax - x) * dy - (ay - y) * dx
                    side_b = (bx - x) * dy - (by - y) * dx
                    if (side_a > 0) != (side_b > 0):
                        t = side_a / (side_a - side_b)
                        cuts.append((ax + (bx - ax) * t, ay + (by - ay) * t))
                cuts.sort()
                for start, end in zip(cuts[::2], cuts[1::2]):
                    d += 'M%.1f,%.1fL%.1f,%.1f' % (self.to_picture(*start) + self.to_picture(*end))
            self.add(d, None, 0.9, dark, 0.9)
            self.add(d, None, 0.8, light, 0.35)


def battery():
    p = Battery()
    edge = '#2F373C'

    #brackets at the rear
    p.polygon([(503, 136), (525, 127), (572, 142), (580, 158), (560, 164)], '#7D878D')
    p.polygon([(553, 152), (562, 120), (571, 152)], '#5A646A')
    p.polygon([(685, 204), (706, 193), (721, 200), (720, 240), (700, 232)], '#7D878D')

    #tray
    p.shape([(724, 262, 1), (722, 320, 1), (590, 430, 1), (440, 545, 1), (425, 561), (405, 564), (352, 547, 1),
             (270, 583, 1), (200, 561, 1), (190, 530, 1), (140, 511, 1), (128, 463, 1), (100, 455, 1), (87, 390, 1),
             (400, 480, 1)], '#4A545A', stroke=edge, width=0.8)
    for k in range(9):
        x, y = 700 - 30 * k, 285 + 24 * k
        p.line([(x, y), (x, y + 40)], edge, 1.6, 0.8)
    p.polygon([(87, 392), (125, 406), (270, 470), (428, 500), (426, 512), (120, 470), (100, 455)], '#3A4348')

    #cover: right side, left side, top
    p.polygon([(712, 213), (724, 262), (428, 499), (412, 452)], '#6C767C')
    p.shape([(88, 340, 1), (87, 392, 1), (125, 406, 1), (150, 440, 1), (250, 466, 1), (322, 492, 1), (428, 499, 1),
             (412, 452, 1), (322, 424, 1), (255, 414, 1), (218, 384, 1), (165, 380, 1), (158, 350, 1)], '#525C62')
    top = [(388, 98), (430, 108, 1), (700, 204), (713, 214), (420, 449), (400, 451), (322, 424, 1), (315, 448, 1),
           (255, 414, 1), (218, 384, 1), (160, 382, 1), (150, 356, 1), (92, 342), (92, 334)]
    p.shape(top, '#98A3A9', stroke=edge, width=0.7)

    #smooth parts and the lowered field
    p.shape([(664, 232), (700, 220), (712, 216), (570, 326), (554, 306, 1)], '#B3BDC2')
    p.polygon([(375, 268), (420, 270), (566, 324), (526, 352), (388, 304)], '#869197')
    p.polygon([(526, 352), (415, 448), (385, 443), (490, 350)], '#B3BDC2')
    p.polygon([(262, 223), (376, 267), (362, 272), (220, 384), (160, 380), (150, 354), (140, 326)], '#87929A')
    p.polygon([(262, 223), (268, 238), (160, 338), (140, 326)], '#566067')
    p.polygon([(140, 326), (160, 338), (215, 352), (170, 382), (150, 356)], '#566067')

    p.diamonds([(388, 110), (425, 114), (650, 204), (552, 304), (420, 262), (378, 262), (262, 215), (140, 318),
                (112, 338), (100, 334)], '#D5DCE0', '#6F7B82')
    p.diamonds([(270, 240), (352, 270), (222, 376), (172, 340)], '#C6CED3', '#66727A')
    p.diamonds([(392, 310), (486, 340), (384, 440), (324, 420), (266, 412)], '#D5DCE0', '#6F7B82')

    #ridge
    p.polygon([(360, 270), (386, 300), (256, 415), (220, 384)], '#E3E8EA')
    p.diamonds([(359, 278), (378, 300), (256, 407), (230, 384)], '#FFFFFF', '#A5B0B6')
    p.polygon([(220, 384), (256, 415), (252, 466), (214, 452)], '#444D52')

    #flange with screws, valve, front deck with ribs
    p.line([(724, 262), (428, 499), (392, 503)], '#C3CCD1', 1.1)
    for k in range(8):
        p.ellipse(700 - 36 * k, 283 + 28.7 * k, 6.5, 5.5, '#DDE3E6', stroke=edge, width=0.3)
    p.ellipse(672, 214, 16, 10, '#7D878D', stroke=edge, width=0.5)
    p.ellipse(672, 213, 9, 5.5, '#D5DCE0', stroke=edge, width=0.4)
    p.polygon([(122, 440), (180, 440), (270, 472), (392, 503), (328, 550), (118, 470)], '#7D878D')
    for k in range(6):
        p.line([(168 + 27 * k, 446 + 9 * k), (140 + 27 * k, 470 + 9 * k)], '#C3CCD1', 0.9)
    p.polygon([(158, 480), (165, 455), (175, 482)], edge)
    for x, y in ((158, 419), (290, 468)):
        p.ellipse(x, y, 14, 15, '#8D989E', stroke=edge, width=0.5)
        p.ellipse(x - 2, y + 1, 7, 9, '#E3E8EA')
    return p


def write(name, lines):
    with open(name, 'w', encoding='utf-8', newline='\n') as file:
        file.write('\n'.join(lines + ['']))


#the attributes, a style for each choice, and the lists for the palettes
def colour_values():
    def attribute(name):
        return name[len('?attr/'):]

    def style(name, colours):
        return ['    <style name="%s">' % name] + [
            '        <item name="%s">%s</item>' % (attribute(key), colour) for key, colour in colours] + ['    </style>']

    def array(kind, name, items):
        return ['    <%s name="%s">' % (kind, name)] + ['        <item>%s</item>' % item for item in items] + [
            '    </%s>' % kind]

    out = ['<?xml version="1.0" encoding="utf-8"?>', '<!-- Generated by tools/car_pictures.py, do not edit. -->',
           '<resources>']
    out += ['    <attr name="%s" format="color" />' % attribute(name) for name in PAINT + [REAR_WINDOW, OUTLINE]]
    for i, (_, colour) in enumerate(BODY_COLOURS):
        out += style('CarBody%d' % i, zip(PAINT, tones(colour)))
    for i, colour in enumerate(TINTS):
        out += style('CarTint%d' % i, [(REAR_WINDOW, colour)])
    out += style('CarDay', [(OUTLINE, '#00000000')]) + style('CarNight', [(OUTLINE, NIGHT_OUTLINE)])
    out += array('string-array', 'car_body_names', [name for name, _ in BODY_COLOURS])
    out += array('array', 'car_body_colours', [colour for _, colour in BODY_COLOURS])
    out += array('array', 'car_tint_colours', TINTS)
    out += array('array', 'car_body_styles', ['@style/CarBody%d' % i for i in range(len(BODY_COLOURS))])
    out += array('array', 'car_tint_styles', ['@style/CarTint%d' % i for i in range(len(TINTS))])
    return out + ['</resources>']


pictures = {'battery': battery(), 'car_transporter': transporter(), 'car_maxi': maxi(),
            'car_transporter_charging': transporter_charging(), 'car_maxi_charging': maxi_charging(),
            'launcher_car': transporter(icon=True).painted(ICON_PAINT)}
write(os.path.join(VALUES, 'car_colours.xml'), colour_values())
for name, picture in pictures.items():
    write(os.path.join(OUT, name + '.xml'), picture.vector_drawable().rstrip('\n').split('\n'))
    if len(sys.argv) > 1:
        colours = dict(zip(PAINT, tones(dict(BODY_COLOURS)['Light blue' if 'maxi' in name else 'White'])))
        colours.update({REAR_WINDOW: TINTS[6], OUTLINE: 'none'})
        write(os.path.join(sys.argv[1], name + '.svg'),
              [picture.painted(colours).svg('#fafafa' if 'charging' not in name else 'none')])

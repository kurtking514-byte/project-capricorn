"""
Builds Capri's side-lying frames (lie_side*, and pose 2 lie_knee*) from her standing frames, for the open type box (step 10.8).

Her body (everything from the neck down) is laid flat on its side, head end on the right, resting on the
ground line (93 % of the frame). Her head + hair stay upright, lifted at the right end, propped on her
hand: a thin black upper arm to the elbow on the ground, then her own forearm + claw hand (green stripe
and all) cut from the standing frame and turned so the hand is at her chin. Blink / mouth frames come out of the same cuts, so they
line up exactly with lie_side.

    python tools/make_lie_side.py            (writes into app/src/main/assets/skin/)
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

SKIN = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "assets" / "skin"
OUT = {
    "neutral": "lie_side",
    "idle_blink_closed": "lie_side_blink",
    "idle_mouth_wide": "lie_side_mouth_wide",
    "idle_mouth_small": "lie_side_mouth_small",
}
SIZE = 627
NECK = (305, 245)            # neck point in the standing frame
CUT_Y = 245                  # above = head + hair, below = body
HAIR_SIDES = (250, 400)      # hair that hangs past the shoulders (x outside this) stays with the head
HAIR_LOW = 330
BODY_AT = (372, 523)         # where her neck lands when lying (her lowest edge then sits on the ground line)
HEAD_AT = (384, 486)         # where her head's neck point goes: just above her shoulders, propped on the hand (a short neck)
HEAD_TILT = 6                # degrees, head leans a little toward her hand
SHOULDER = (356, 560)        # her lower shoulder once she lies down
ELBOW = (432, 576)           # elbow on the ground, in front of her
CHIN = (398, 470)            # her forearm points from the elbow to here: the claw hand at her chin
FORE = [(348, 316), (370, 312), (380, 340), (410, 380), (410, 430), (352, 430), (350, 372)]   # her right forearm + claw hand (standing frame)
FORE_ELBOW, FORE_HAND = (360, 322), (386, 404)
LEG_HIP = (335, 405)         # her right leg (viewer's right) swings in to lie on the other one
LEG_SWING = -22
ARM_OUT = [(346, 258), (362, 258), (408, 380), (408, 428), (356, 428), (352, 372), (338, 300)]   # her lower arm, replaced by the prop arm
BLACK = (8, 6, 12, 255)
VIOLET = (126, 44, 196, 255)


def split(src: Image.Image):
    """Head layer (head + hair) and body layer (neck down), both full-size."""
    w, h = src.size
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    d.rectangle([0, 0, w, CUT_Y], fill=255)
    d.rectangle([0, CUT_Y, HAIR_SIDES[0], HAIR_LOW], fill=255)
    d.rectangle([HAIR_SIDES[1], CUT_Y, w, HAIR_LOW], fill=255)
    head = Image.new("RGBA", (w, h))
    head.paste(src, (0, 0), mask)
    d.polygon(ARM_OUT, fill=255)                      # (cut away: the prop arm is drawn instead)
    d.rectangle([362, 255, 382, 296], fill=255)      # crimson shoulder shard: would poke under her when lying
    body = Image.new("RGBA", (w, h))
    body.paste(src, (0, 0), Image.eval(mask, lambda v: 255 - v))
    # legs together: the right leg swings in around its hip
    leg_mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(leg_mask).polygon([(318, 400), (w, 400), (w, h), (322, h)], fill=255)
    leg = Image.new("RGBA", (w, h))
    leg.paste(body, (0, 0), leg_mask)
    rest = Image.new("RGBA", (w, h))
    rest.paste(body, (0, 0), Image.eval(leg_mask, lambda v: 255 - v))
    rest.alpha_composite(place(leg, LEG_SWING, LEG_HIP, LEG_HIP))
    return head, rest



def place(layer: Image.Image, angle: float, pivot, at):
    """Rotate [layer] by [angle] (degrees, counter-clockwise) around [pivot] and move the pivot to [at]."""
    big = Image.new("RGBA", (SIZE * 3, SIZE * 3))
    big.paste(layer, (SIZE + at[0] - pivot[0], SIZE + at[1] - pivot[1]))
    big = big.rotate(angle, resample=Image.BICUBIC, center=(SIZE + at[0], SIZE + at[1]))
    return big.crop((SIZE, SIZE, SIZE * 2, SIZE * 2))


def real_arm(canvas: Image.Image, src: Image.Image, poly, elbow_src, hand_src, shoulder, elbow, chin, width=9):
    """Her prop arm: a thin black upper arm from the shoulder to the elbow on the ground, then her OWN forearm +
    claw hand (with its green stripe) cut from the standing frame and turned to point from the elbow up to her chin."""
    import math
    d = ImageDraw.Draw(canvas)
    d.line([shoulder, elbow], fill=BLACK, width=width)
    r = width // 2
    d.ellipse([elbow[0] - r, elbow[1] - r, elbow[0] + r, elbow[1] + r], fill=BLACK)
    m = Image.new("L", src.size, 0)
    ImageDraw.Draw(m).polygon(poly, fill=255)
    piece = Image.new("RGBA", src.size)
    piece.paste(src, (0, 0), m)
    ang = lambda v: math.degrees(math.atan2(-v[1], v[0]))      # screen angle, counter-clockwise
    turn_by = ang((chin[0] - elbow[0], chin[1] - elbow[1])) - ang((hand_src[0] - elbow_src[0], hand_src[1] - elbow_src[1]))
    canvas.alpha_composite(place(piece, turn_by, elbow_src, elbow))


def build(src: Image.Image) -> Image.Image:
    head, body = split(src)
    out = Image.new("RGBA", (SIZE, SIZE))
    out.alpha_composite(place(head, HEAD_TILT, NECK, HEAD_AT))          # hair falls behind her body
    out.alpha_composite(place(body, -90, NECK, BODY_AT))                # laid on her side, feet to the left
    d = ImageDraw.Draw(out)                                             # neck bending up to the lifted head
    d.polygon([(BODY_AT[0] - 12, BODY_AT[1] - 14), (BODY_AT[0] + 10, BODY_AT[1] + 4),
               (HEAD_AT[0] + 6, HEAD_AT[1] - 2), (HEAD_AT[0] - 8, HEAD_AT[1] - 6)], fill=BLACK)
    real_arm(out, src, FORE, FORE_ELBOW, FORE_HAND, SHOULDER, ELBOW, CHIN)
    return out


# ---- pose 2 (lie_knee*): head on the LEFT propped on her hand, body to the right, top leg bent, knee up ----
OUT_B = {
    "neutral": "lie_knee",
    "idle_blink_closed": "lie_knee_blink",
    "idle_mouth_wide": "lie_knee_mouth_wide",
    "idle_mouth_small": "lie_knee_mouth_small",
}
B_BODY_X = 262               # her neck's x once lying (feet end up near the right edge)
B_HEAD_AT = (256, 488)       # head's neck point: just above her shoulders, propped on the hand (a short neck)
B_HEAD_TILT = 8              # head leans back toward her hand
B_ARM_OUT = [(256, 318), (274, 316), (278, 372), (276, 424), (236, 424), (236, 372), (252, 348)]   # her lower arm (viewer's left)
B_FORE = [(256, 318), (274, 316), (278, 372), (282, 426), (234, 426), (236, 372), (252, 348)]   # her left forearm + claw hand
B_FORE_ELBOW, B_FORE_HAND = (266, 320), (256, 404)
B_SHOULDER, B_ELBOW, B_CHIN = (279, 562), (212, 576), (244, 470)
B_HIP = (345, 405)           # top leg (viewer's right): thigh swings up, shin folds back down
B_KNEE = (365, 480)
B_THIGH = 25
B_SHIN = -55
GROUND = 583


def turn(p, angle, pivot):
    """Where point [p] goes when rotated [angle] degrees counter-clockwise (on screen) around [pivot]."""
    import math
    a = math.radians(angle)
    dx, dy = p[0] - pivot[0], p[1] - pivot[1]
    return (pivot[0] + math.cos(a) * dx + math.sin(a) * dy, pivot[1] - math.sin(a) * dx + math.cos(a) * dy)


def split_b(src: Image.Image):
    w, h = src.size
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    d.rectangle([0, 0, w, CUT_Y], fill=255)
    d.rectangle([0, CUT_Y, HAIR_SIDES[0], HAIR_LOW], fill=255)
    d.rectangle([HAIR_SIDES[1], CUT_Y, w, HAIR_LOW], fill=255)
    head = Image.new("RGBA", (w, h))
    head.paste(src, (0, 0), mask)
    d.polygon(B_ARM_OUT, fill=255)                    # (cut away: the prop arm is drawn instead)
    d.rectangle([196, 296, 242, 352], fill=255)      # jacket flap tip: would prop her up off the ground
    body = Image.new("RGBA", (w, h))
    body.paste(src, (0, 0), Image.eval(mask, lambda v: 255 - v))
    # bend the top leg: thigh up around the hip, shin folded back around the knee
    def part(poly):
        m = Image.new("L", (w, h), 0)
        ImageDraw.Draw(m).polygon(poly, fill=255)
        out = Image.new("RGBA", (w, h))
        out.paste(body, (0, 0), m)
        return out, m
    thigh, tm = part([(318, 400), (w, 400), (w, B_KNEE[1]), (320, B_KNEE[1])])
    shin, sm = part([(320, B_KNEE[1]), (w, B_KNEE[1]), (w, h), (322, h)])
    both = Image.eval(Image.composite(tm, sm, tm), lambda v: 255 - v)
    rest = Image.new("RGBA", (w, h))
    rest.paste(body, (0, 0), both)
    knee = turn(B_KNEE, B_THIGH, B_HIP)
    knee = (round(knee[0]), round(knee[1]))
    rest.alpha_composite(place(shin, B_SHIN, B_KNEE, knee))
    rest.alpha_composite(place(thigh, B_THIGH, B_HIP, B_HIP))
    d2 = ImageDraw.Draw(rest)                         # a black knee joint so the fold looks solid
    d2.ellipse([knee[0] - 7, knee[1] - 7, knee[0] + 7, knee[1] + 7], fill=BLACK)
    return head, rest


def build_b(src: Image.Image) -> Image.Image:
    head, body = split_b(src)
    lying = place(body, 90, NECK, (B_BODY_X, 400))                     # on her side, feet to the right
    solid = lying.getchannel("A").point(lambda v: 255 if v > 60 else 0)
    drop = GROUND - solid.getbbox()[3]                                  # rest her lowest edge on the ground line
    body_at = (B_BODY_X, 400 + drop)
    lying = place(body, 90, NECK, body_at)
    out = Image.new("RGBA", (SIZE, SIZE))
    out.alpha_composite(place(head, B_HEAD_TILT, NECK, B_HEAD_AT))      # hair falls behind her body
    out.alpha_composite(lying)
    d = ImageDraw.Draw(out)                                             # neck bending up to the lifted head
    d.polygon([(body_at[0] - 10, body_at[1] + 4), (body_at[0] + 12, body_at[1] - 14),
               (B_HEAD_AT[0] + 8, B_HEAD_AT[1] - 6), (B_HEAD_AT[0] - 6, B_HEAD_AT[1] - 2)], fill=BLACK)
    real_arm(out, src, B_FORE, B_FORE_ELBOW, B_FORE_HAND, B_SHOULDER, B_ELBOW, B_CHIN)   # prop arm: her own forearm
    return out


def main(dest: Path):
    for name, out in OUT.items():
        src = Image.open(SKIN / f"{name}.png").convert("RGBA")
        build(src).save(dest / f"{out}.png", optimize=True)
        print("wrote", dest / f"{out}.png")
    for name, out in OUT_B.items():
        src = Image.open(SKIN / f"{name}.png").convert("RGBA")
        build_b(src).save(dest / f"{out}.png", optimize=True)
        print("wrote", dest / f"{out}.png")


if __name__ == "__main__":
    main(Path(sys.argv[1]) if len(sys.argv) > 1 else SKIN)

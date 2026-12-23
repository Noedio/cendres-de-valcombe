"""Les objets tenus en main, posés au sol ou portés par les morts, en cubes : grimoire, bâton, plume, outils de l'Atelier, lutrin,
crânes et chapeaux.

    python3 -B mains.py [objet…]        (quelques secondes ; numpy et pillow)

Écrit dans le mod items/<nom>.json, models/item/<nom>.json et la texture, un pixel par cube. Les objets longs sont dessinés en
diagonale, comme les outils du jeu : à plat dans l'inventaire, ils ont une vraie épaisseur dans la main.
"""
import json
import sys

import numpy as np
from PIL import Image

import cubes as cu
import objets as ob
import pixels as px
from objets import Objet

EN_MAIN = {'parent': 'minecraft:item/handheld'}
# Vu de trois quarts dans l'inventaire, comme un bloc
EN_BLOC = {'parent': 'minecraft:block/block', 'display': {
    'gui': {'rotation': [25, 215, 0], 'scale': [.78, .78, .78]}, 'ground': {'translation': [0, 3, 0], 'scale': [.4, .4, .4]},
    'fixed': {'scale': [.9, .9, .9]}, 'thirdperson_righthand': {'rotation': [60, 45, 0], 'translation': [0, 2.5, 0], 'scale': [.4, .4, .4]},
    'firstperson_righthand': {'rotation': [0, 215, 0], 'translation': [0, 1.5, 0], 'scale': [.42, .42, .42]},
    'firstperson_lefthand': {'rotation': [0, 145, 0], 'translation': [0, 1.5, 0], 'scale': [.42, .42, .42]}}}


def en_plan(P): return np.stack([P[..., 0], P[..., 1], P[..., 2] + 7.5], -1)          # le dessin va de (0, 0) à (16, 16)
def en_volume(taille=1., bas=0.): return lambda P: np.stack([P[..., 0] * taille + 8, P[..., 1] * taille + bas, P[..., 2] * taille + 8], -1)


def hampe(o, n, c, clair=.6):
    """Une hampe en diagonale, de deux cubes de large, éclairée d'en haut à gauche."""
    for t in range(n):
        o[t, t, 0] = (c, clair if t % 4 else 0); o[t + 1, t, 0] = (c, -1.2)


# ---------------------------------------------------------------------------
# En main
# ---------------------------------------------------------------------------
def baton(o):
    """Bâton du Conteur : une pierre d'âme serrée dans une griffe d'or."""
    hampe(o, 9, 'bois')
    for t in (2, 6):
        for q in ((t, t), (t + 1, t), (t, t + 1), (t + 1, t + 1)): o.b(q[0], q[0] + 1, q[1], q[1] + 1, -1, 2, 'or_', .6 if q[1] > t else -.6)
    o[0, 0, 0] = o[1, 0, 0] = ('or_', -.8)
    for x in range(8, 16):
        for y in range(8, 16):
            for z in range(-2, 3):
                d = abs(x - 12) + abs(y - 12) + abs(z)
                if d <= 3: o[x, y, z] = ('blanc', 1) if (x, y) == (11, 13) else ('verre', 0) if x - y < -1 or (x, y) == (11, 12) else ('turquoise', -1 if x - y > 1 else .8)
    for x, y, n in ((8, 13, .8), (8, 12, .6), (9, 11, .4), (9, 10, 0), (10, 10, .2), (10, 9, -.2), (11, 9, -.4), (12, 8, -.8), (13, 8, -1)): o.b(x, x + 1, y, y + 1, -1, 2, 'or_', n)
    return en_plan, EN_MAIN


def plume(o):
    """Plume d'accusation, le bec trempé d'encre rouge."""
    for x in range(16):
        for y in range(16):
            u, v = (x + y) / 2, (x - y) / 2
            large = 2.6 * np.sin(np.pi * np.clip((u - 3.6) / 12.2, 0, 1) ** .8)
            if u > 4 and abs(v) < large and (x, y) not in ((5, 10), (6, 10), (11, 6), (12, 7)):
                bord = abs(v) > large - .75
                o[x, y, 0] = ('gris', -.6) if v > 0 and bord else ('gris', .6) if (x + 2 * y) % 5 == 0 else ('blanc', .3 if v < 0 else -.7)
    for t in range(1, 15): o.b(t, t + 1, t, t + 1, 0, 1, 'creme_f', .4 if t > 4 else 0)
    o[2, 1, 0] = ('creme_f', -1.4); o[3, 2, 0] = ('creme_f', -1.4); o[0, 0, 0] = o[1, 0, 0] = ('rouge', 0); o[1, 1, 0] = ('rouge', 1)
    return en_plan, EN_MAIN


def equerre(o):
    """Équerre du bâtisseur : lame de laiton graduée, talon de bois."""
    for y in range(1, 15):
        for x in range(1, 15):
            bord = x < 4 or y < 4 or 13 <= x + y < 16
            if x + y < 16 and bord: o[x, y, 0] = ('or_', .8 if x == 1 or x + y == 15 else -.9 if (x == 3 and y > 4) or (y == 3 and x > 4) else 0)
    for k in range(5, 14, 2): o[1, k, 0] = ('cuir_f', 0)
    for k in range(5, 12, 4): o[2, k, 0] = ('cuir_f', 0)
    o.b(1, 16, 0, 3, -1, 2, 'bois')
    for x in range(1, 16):
        for z in range(-1, 2): o[x, 0, z] = ('bois', -1.3); o[x, 2, z] = ('bois', .9)
    for x in (3, 8, 13): o.b(x, x + 1, 1, 2, -1, 2, 'or_', .5)
    return en_plan, EN_MAIN


def outil_baguette(o):
    """Baguette de sélection : au bout, le cadre d'une zone et son étincelle."""
    hampe(o, 10, 'prune', .8)
    for t in (1, 4, 7): o.b(t, t + 1, t, t + 1, -1, 2, 'or_', .6); o.b(t + 1, t + 2, t, t + 1, -1, 2, 'or_', -.6)
    a, b = 9, 15
    for x in range(a, b):
        for y in range(a, b):
            for z in range(-3, 3):
                if (x in (a, b - 1)) + (y in (a, b - 1)) + (z in (-3, 2)) >= 2: o[x, y, z] = ('or_', .8 if y == b - 1 or x == a else -.5)
    o.b(11, 13, 11, 13, -1, 1, 'etoile')
    for x, y in ((a, b - 1), (b - 1, a)):
        for z in (-3, 2): o[x, y, z] = ('azur', .8)
    for z in (-3, 2): o[a, a, z] = ('rouge', .8)
    return en_plan, EN_MAIN


def outil_main(o):
    """Gant de cuir, pour déplacer."""
    L = ["......ss........", "...ss.ss.ss.....", "...lm.lm.lm.ss..", "...lm.lm.lm.lm..", "...lm.lm.lm.lm..", "...lm.lm.lm.lm..", "...lmmlmmlmmmd..", "ss.lmmmmmmmmmd..",
         "lm.lmmmmmmmmmd..", "lmmlmddddddmmd..", ".lmmmmmmmmmmmd..", "..lmmmmmmmmmd...", "...rrrrrrrrrr...", "...oooooooooo...", "...RRRRRRRRRR...", "...RRRRRRRRRR..."]
    P = {'s': ('creme_f', 1.2), 'l': ('creme_f', .5), 'm': ('creme_f', -.4), 'd': ('creme_f', -1.8), 'r': ('rouge_f', .8), 'o': ('or_', 0), 'R': ('rouge_f', -.4)}
    for i, l in enumerate(L):
        for j, c in enumerate(l):
            if c in P: o.b(j, j + 1, 15 - i, 16 - i, *((-2, 3) if i >= 12 else (-1, 2)), *P[c])
    return en_plan, EN_MAIN


def outil_centre(o):
    """Rose des vents : le centre de la place."""
    for x in range(16):
        for y in range(16):
            u, v = x - 7.5, y - 7.5; r = np.hypot(u, v)
            if r < 8: o[x, y, 0] = ('nuit', -.8 if r > 5 else 0)
            if 6.4 <= r < 8: o.b(x, x + 1, y, y + 1, -1, 2, 'or_', .8 if v - u > 3 else -1 if v - u < -3 else 0)
            if r < 6.4 and (abs(u) < 1 or abs(v) < 1) and r > 5: o[x, y, 0] = ('or_', 0)
            a, b = (u + v) / 1.414, (v - u) / 1.414
            if r < 6 and abs(b) < 1.7 - .27 * abs(a): o.b(x, x + 1, y, y + 1, -1, 2, 'rouge' if a > 0 else 'blanc', .7 if b > 0 else -.5)
    o.b(7, 9, 7, 9, -2, 3, 'or_', .6)
    return en_plan, EN_MAIN


def outil_gomme(o):
    """Gomme : le bout blanc est usé."""
    o.b(-8, 8, 0, 7, -4, 4, 'rose_v', .6); o.b(-8, 3, 0, 7, -4, 4, 'blanc')
    for x, c in ((-3, 'azur_f'), (-2, 'azur_f'), (-1, 'blanc'), (0, 'blanc'), (1, 'azur_f'), (2, 'azur_f'), (3, 'azur_f')): o.b(x, x + 1, 0, 8, -5, 5, c); o.b(x, x + 1, 1, 7, -4, 4, c)
    for y in range(7):
        for z in (-4, 3): o.pop((-8, y, z), None); o.pop((7, y, z), None)
    o.b(-8, -6, 6, 7, -4, 4, None); o.b(-8, -7, 5, 6, -4, 4, None); o.b(7, 8, 6, 7, -4, 4, None)
    for x, z in ((-7, -6), (-5, -7), (-8, 5)): o[x, 0, z] = ('gris', 0)
    return en_volume(1, 4), EN_BLOC


def outil_maison(o):
    """Une chaumière à colombages, la fenêtre allumée."""
    o.b(-7, 7, 0, 1, -6, 6, 'gris', -1.4); o.b(-6, 6, 1, 8, -5, 5, 'creme')
    for x in (-6, -1, 5):
        for z in (-5, 4): o.b(x, x + 1, 1, 8, z, z + 1, 'cuir_f', .6)
    for z in (-5, 4): o.b(-6, 6, 7, 8, z, z + 1, 'cuir_f', .9); o.b(-6, 6, 4, 5, z, z + 1, 'cuir_f', .4)
    for x in (-6, 5): o.b(x, x + 1, 7, 8, -5, 5, 'cuir_f', .9); o.b(x, x + 1, 1, 8, -1, 1, 'cuir_f', .4); o.b(x, x + 1, 1, 8, -5, -4, 'cuir_f', .6); o.b(x, x + 1, 1, 8, 4, 5, 'cuir_f', .6)
    o.b(0, 5, 1, 7, -5, -4, 'creme'); o.b(1, 4, 1, 6, -6, -5, 'bois', .4); o.b(2, 3, 1, 6, -6, -5, 'bois', -.6); o[1, 3, -7] = ('or_', 0)
    o.b(-5, -1, 3, 7, -6, -5, 'cuir_f', .6); o.b(-4, -2, 4, 6, -6, -5, 'braise_c')
    for x in (-7, 6): o.b(x, x + 1, 3, 6, -3, 0, 'cuir_f', .6); o.b(x, x + 1, 4, 5, -2, -1, 'braise_c')
    for k in range(7):
        for x in range(-8, 8):
            for z in range(-7 + k, 7 - k): o[x, 8 + k, z] = ('rouge', (-1 if (x + 2 * (k % 2)) % 4 == 0 else .5) - .2 * (k % 2))
    for x in (-7, 6):
        for k in range(6): o.b(x, x + 1, 8 + k, 9 + k, -5 + k, 5 - k, 'creme', -.4)
    o.b(3, 6, 10, 17, 1, 4, 'gris', -1); o.b(3, 6, 16, 17, 1, 4, 'gris', .2); o[4, 16, 2] = ('noir', 0)
    return en_volume(.94), EN_BLOC


def outil_salle(o):
    """Une porte de chêne sous une arche de pierre."""
    for x in range(-8, 8):
        for y in range(16):
            r = np.hypot(x + .5, y - 7.5) if y > 7 else abs(x + .5)
            if r < 8:
                if r >= 5: o.b(x, x + 1, y, y + 1, -3, 3, 'gris', -1.7 if (int(np.degrees(np.arctan2(y - 7.5, x + .5))) // 5 % 5 == 0 if y > 7 else y % 4 == 0) else (-.2, -.7)[(x + y) % 3 == 0])
                else: o.b(x, x + 1, y, y + 1, -1, 2, 'bois', -1.4 if x % 3 == 2 else .4)
    o.b(-1, 1, 13, 16, -4, 4, 'gris', .8); o.b(-8, 8, 0, 1, -5, 5, 'gris', -.9); o.b(-5, 5, 1, 2, -4, 4, 'gris', -.4)
    for y in (4, 9): o.b(-5, 3, y, y + 1, -2, 3, 'acier_f', -1); o.b(-4, 2, y, y + 1, -1, 2, 'bois')
    o.b(3, 4, 6, 8, -2, 3, 'or_')
    for x in (-7, 6): o.b(x, x + 1, 9, 11, -5, -3, 'braise_c'); o.b(x, x + 1, 7, 9, -4, -3, 'cuir_f')
    return en_volume(1), EN_BLOC


def outil_structure(o):
    """Trois blocs empilés : planches, briques de pierre et herbe."""
    h = np.random.default_rng(7)
    def bloc(x0, y0, z0, f):
        for x in range(8):
            for y in range(8):
                for z in range(8): o[x0 + x, y0 + y, z0 + z] = f(x, y, z)
    brique = lambda x, y, z: ('gris', -2.2 if y % 4 == 3 or ((x + z if x in (0, 7) else x + 0) + (y // 4) * 4) % 8 == 3 else -1 + .5 * h.integers(0, 2))
    planche = lambda x, y, z: ('osier', -1.5 if y % 4 == 3 or (y // 4 and x in (2,)) or (not y // 4 and z == 5) else .3 * h.integers(-1, 2))
    herbe = lambda x, y, z: ('vert_b', h.choice((-.4, .4, 1))) if y == 7 or (y == 6 and h.random() < .6) else ('cuir', h.choice((-.6, 0, .7)))
    bloc(-8, 0, -8, brique); bloc(0, 0, -8, planche); bloc(-8, 0, 0, planche); bloc(-8, 8, -4, herbe)
    return en_volume(1), EN_BLOC


def outil_trone(o):
    ob.trone(o)
    return en_volume(.5), EN_BLOC


def grimoire(o):
    """Livre de cuir, coins et fermoir d'or, la tour de Valcombe sur les plats, un signet rouge."""
    o.b(-5, 4, 1, 14, -2, 2, 'creme', .2)
    for y in range(1, 14, 2): o.b(-5, 4, y, y + 1, -2, 2, 'creme_f', .3)
    for x in range(-5, 4, 2): o[x, 13, 0] = o[x, 13, -1] = ('creme_f', .3)
    for z in (-3, 2):
        o.b(-6, 5, 0, 15, z, z + 1, 'rouge_f', .5)
        for x in range(-6, 5):
            for y in range(15):
                bx, by = min(x + 6, 4 - x), min(y, 14 - y)
                if bx + by < 3: o[x, y, z] = ('or_', .3 if y > 7 else -.5)
                elif bx == 0 or by == 0: o[x, y, z] = ('rouge_f', -.8)
        for i, l in enumerate(["g.g.g", "ggggg", ".ggg.", ".gkg.", ".ggg.", ".gkg.", "ggggg"]):
            for j, c in enumerate(l):
                if c != '.': o[j - 3, 10 - i, z + (-1 if z < 0 else 1)] = ('or_', .5 - .15 * i) if c == 'g' else ('noir', 0)
    o.b(4, 6, 0, 15, -3, 3, 'rouge_f', -.2)
    for y in (3, 7, 11): o.b(6, 7, y, y + 1, -2, 2, 'or_', -.2)
    o.b(-7, -6, 6, 9, -3, 3, 'or_'); o.b(-8, -7, 7, 8, -1, 1, 'or_', .8); o.b(-6, -5, 6, 9, -3, 3, 'or_')
    o.b(0, 1, -1, 1, 0, 1, 'rouge', .8); o.b(0, 1, 0, 1, 0, 1, 'rouge', .8)
    return en_volume(.95, 1), {'display': {
        'gui': {'rotation': [15, 205, 0], 'scale': [1.02, 1.02, 1.02]}, 'ground': {'translation': [0, 2, 0], 'scale': [.5, .5, .5]}, 'fixed': {'scale': [.9, .9, .9]},
        'thirdperson_righthand': {'rotation': [0, -90, 20], 'translation': [0, 1, -1], 'scale': [.5, .5, .5]},
        'firstperson_righthand': {'rotation': [0, -110, 15], 'translation': [2, 2, 0], 'scale': [.55, .55, .55]},
        'firstperson_lefthand': {'rotation': [0, 70, -15], 'translation': [2, 2, 0], 'scale': [.55, .55, .55]}}}


# ---------------------------------------------------------------------------
# Jetons des sièges : le métal du bord dit l'état du joueur de loin, le motif est en relief sur les deux faces
# ---------------------------------------------------------------------------
def piece(o, bord, champ, lignes, P, n=0, saillie=()):
    """Une pièce de 22 cubes : bord épais éclairé d'en haut à gauche, fond en creux, motif posé dessus (lettres de saillie : un cube de plus)."""
    for x in range(-11, 11):
        for y in range(22):
            u, v = x + .5, y - 10.5; r = np.hypot(u, v)
            if r >= 11: continue
            if r >= 8.8:
                for z in range(-2, 2): o[x, y, z] = (bord, n + (-1.6 if r < 9.6 else 0) + (.8 if v > 3 else -1 if v < -5 else 0))
            else: o.b(x, x + 1, y, y + 1, -1, 1, champ, -.8 if v > 6 or r > 8 else 0)
    h, l = len(lignes), max(map(len, lignes))
    for i, L in enumerate(lignes):
        for j, c in enumerate(L):
            if c in P:
                y = 10 + (h + 1) // 2 - i; a = 3 if c in saillie else 2
                for q in range(2, a + 1): o[l // 2 - 1 - j, y, -q] = o[j - l // 2, y, q - 1] = P[c]
    return (lambda T: np.stack([T[..., 0] * 8 / 11 + 8, T[..., 1] * 8 / 11, T[..., 2] * 8 / 11 + 8], -1)), EN_MAIN


def jeton_vivant(o):
    """Vivant : la tour de Valcombe, en or sur émail rouge."""
    r = piece(o, 'or_', 'rouge_f', ["lg..gg..gd", "lg..gg..gd", "lggggggggd", "lggggggggd", ".ssssssss.", "..lgkkgd..", "..lgyygd..", "..lgyygd..", "..lggggd..", "..lggggd..", "..lgkkgd..", ".llkookgd.", ".lgkookgd.", "llgkookggd"],
              {'l': ('or_', 1.3), 'g': ('or_', .3), 'd': ('or_', -1.4), 's': ('or_', -2.4), 'k': ('cuir_f', -1), 'y': ('braise', 0), 'o': ('noir', 0)}, saillie='lgd')
    for x, y in ((-1, 21), (0, 21), (-1, 20), (0, 20), (-1, 0), (0, 0), (-1, 1), (0, 1), (-11, 10), (-11, 11), (-10, 10), (-10, 11), (10, 10), (10, 11), (9, 10), (9, 11)):
        for z in (-3, 2): o[x, y, z] = ('rouge', 1 if y % 2 else -.4)
    return r


def jeton_mort(o):
    """Mort, dernier vote dépensé : un crâne sur du fer ébréché."""
    r = piece(o, 'acier_f', 'suie', ["...hhhhhh...", ".hhhbbbbbbs.", "hhbbbbbbbbbs", "hbbbbbbbbbbs", "hbkkkbbkkkbs", "hbkkkbbkkkbs", "hbkkkbbkkkbs", "hbbbbkkbbbbs", ".sbbbkkbbbs.", "..sbbbbbbs..", "..stkttkts..", "...tkttkt...", "...ssssss..."],
              {'h': ('os', 1), 'b': ('os', 0), 's': ('os_f', -.6), 't': ('blanc', .6), 'k': ('noir', 0)}, n=-.4, saillie='hbst')
    for x, y in ((-8, 18), (-7, 18), (-7, 19), (-8, 17), (-9, 17), (-6, 19), (9, 4), (8, 4), (9, 5)):               # éclats du bord
        for z in range(-3, 3): o.pop((x, y, z), None)
    for x, y in ((-6, 18), (-7, 17), (-6, 17), (-7, 16), (7, 4), (6, 4), (6, 3), (5, 3)):
        for z in (-1, 0):
            if (x, y, z) in o: o[x, y, z] = ('noir', 0)
    for x, y in ((-10, 7), (-9, 7), (-9, 6), (4, 20), (4, 19), (10, 12), (9, 13)):
        for z in (-2, 1): o[x, y, z] = ('rouille', -.6)
    return r


def jeton_fantome(o):
    """Mort qui garde son dernier vote : la bougie brûle encore, dans un cercle couleur d'âme."""
    r = piece(o, 'turquoise', 'nuit', [".....o......", ".....oo.....", "....oyyo....", "....oywo....", "....oywo....", ".....oo.....", ".....kk.....", "...hwwwws...", "...hwhwws...", "...hwhwws...", "...hwwwws...", "...hwwwws...", "lgghwwwwsggd", ".gggggggggd.", "..dddddddd.."],
              {'o': ('braise', 0), 'y': ('braise_c', 0), 'w': ('blanc', .2), 'h': ('blanc', 1.2), 's': ('creme_f', -.3), 'k': ('noir', 0), 'l': ('or_', 1), 'g': ('or_', .2), 'd': ('or_', -1.4)}, saillie='oywhslg')
    for x in range(-9, 9):                                                                                          # lueur de la flamme sur le fond
        for y in range(8, 21):
            d = np.hypot(x + .5, y - 14.5)
            if np.hypot(x + .5, y - 10.5) < 8.8 and d < 5.4:
                for z in (-1, 0): o[x, y, z] = ('orange', -2.5) if d < 3.7 else ('prune', -.6)
    return r


# ---------------------------------------------------------------------------
# Sur la place
# ---------------------------------------------------------------------------
def lutrin(o):
    """Le lutrin du Conteur et son grand livre ouvert ; le lecteur se tient côté +z."""
    o.planches(-6, 6, 0, 1, -6, 6, 'cuir_f', 'x', 4, .8); o.b(-4, 4, 1, 2, -4, 4, 'cuir_f', 1.4)
    o.poutre(-2, 2, 2, 12, -2, 2, 'y', 'cuir_f', .8)
    for y in (3, 10): o.b(-3, 3, y, y + 1, -3, 3, 'or_', -.5)
    for z in range(-6, 6):                                                  # le pupitre descend vers le lecteur
        y = 15 - (z + 6) // 3
        o.b(-8, 8, y - 2, y, z, z + 1, 'bois', -.9 if z % 4 == 0 else .2)
        if -5 <= z < 5:
            o.b(-7, 7, y, y + 1, z, z + 1, 'rouge_f'); o.b(-6, 6, y + 1, y + 2, z, z + 1, 'papier', .5)
            for x in (-1, 0): o[x, y + 1, z] = ('papier', -1.6)
            if -4 <= z < 4 and z % 2 == 0:
                for x in (*range(-5, -2), *range(2, 5)): o[x, y + 1, z] = ('sable', -1.5)
    o.b(-8, 8, 12, 13, 5, 6, 'cuir_f', 1)
    o.b(2, 4, 16, 17, -5, -4, 'rouge')
    for z in range(3, 7): o[0, 13 if z < 5 else 12, z] = ('rouge', .4)
    return en_volume(1), {}


# ---------------------------------------------------------------------------
# Portés par les morts : mêmes pixels que les coiffes des personnages
# ---------------------------------------------------------------------------
def bougie(o, y, x=-1, z=-1, h=4, meche=1):
    o.b(x, x + 2, y, y + h, z, z + 2, 'blanc', .3); o[x, y + h - 1, z] = ('creme', 0); o[x - 1, y, z] = o[x - 1, y + 1, z] = o[x + 1, y, z - 1] = ('blanc', -.6)
    o[x + 1, y + h, z + 1] = ('noir', 0); h += meche
    o[x + 1, y + h, z + 1] = ('braise', 0); o[x + 1, y + h + 1, z + 1] = ('braise_c', 0)


def crane_mort(o, vote=False):
    """Un crâne à pommettes et mâchoire, une lueur d'âme au fond des orbites."""
    o.b(-5, 5, 0, 9, -5, 5, 'os')
    for y in range(0, 9):
        for x in (-5, 4):
            for z in (-5, 4):
                if y > 6 or z > 0: o.pop((x, y, z), None)
    for x in range(-5, 5):
        for z in range(-5, 5):
            if (x in (-5, 4)) + (z in (-5, 4)): o.pop((x, 8, z), None)
    o.b(-5, 5, 0, 2, 1, 5, 'os', -1)
    L = ["..bbbbbb..", ".bbbbbbbb.", "BBBBbbBBBB", "b...bb...b", "b...bb...b", "bb.bbbb.bb", ".bbb..bbb.", ".sbb..bbs.", ".ktktktkt.", ".ktktktkt.", ".ssssssss."]
    P = {'b': ('os', 0), 'B': ('os', .9), 's': ('os', -1.2), 't': ('blanc', .4), 'k': ('noir', 0)}
    for i, l in enumerate(L):
        for j, c in enumerate(l):
            if c in P: o[4 - j, 8 - i, -6] = P[c]
    for x in range(-4, 4): o[x, 5, -5] = o[x, 4, -5] = o[x, 3, -5] = ('noir', 0); o[x, -1, -5] = o[x, -2, -5] = ('os', -1)
    for x in (-3, 2): o[x, 5, -5] = ('verre', 0); o[x, 4, -5] = ('turquoise', .6)
    o[-4, 3, -5] = ('os', -1); o[3, 3, -5] = ('os', -1)
    for x in (-1, 0): o[x, 1, -5] = o[x, 2, -5] = ('noir', 0)
    for x in (-5, 4): o.b(x, x + 1, 3, 5, -1, 1, 'os_f', -1.4)                # tempes creuses
    for q in ((2, 8, -4), (2, 8, -3), (3, 8, -2), (2, 8, -1), (1, 8, 0)): o[q] = ('os_f', -2)
    for q in ((2, 7, -6), (3, 6, -6)): o[q] = ('os_f', -1.8)
    if vote: bougie(o, 9)
    return px.POSES['tete'], {}


def crane_mort_vote(o): return crane_mort(o, True)


def chapeau_mort(o, vote=False):
    """Haut-de-forme de deuil, cabossé, au ruban couleur d'âme."""
    for x in range(-7, 7):
        for z in range(-7, 7):
            r = np.hypot(x + .5, z + .5)
            if r < 7.4: o[x, 8, z] = ('suie', .8 if r > 6.2 else 0)
    for x in (-7, 6):
        for z in range(-3, 3): o[x, 9, z] = ('suie', .8); o.pop((x, 8, z), None) if abs(z + .5) < 2 else None
    for y in range(9, 15):
        d = 1 if y > 12 else 0
        for x in range(-4, 4):
            for z in range(-4, 4):
                if not (x in (-4, 3) and z in (-4, 3)): o[x + d, y, z] = ('suie', (.9 if (x + z) % 4 == 0 else .2) + (.5 if y == 14 else 0))
    if not vote: o.b(-1, 3, 14, 15, -2, 2, None)
    for x in range(-5, 5):
        for z in range(-5, 5):
            if max(abs(x + .5), abs(z + .5)) > 4 and not (x in (-5, 4) and z in (-5, 4)):
                for y in (9, 10): o[x, y, z] = ('turquoise', .6 if y == 10 else -.6)
    for q, c in (((-1, 9), 'or_'), ((-1, 10), 'or_'), ((-1, 11), 'or_'), ((0, 9), 'or_'), ((0, 11), 'or_'), ((1, 9), 'or_'), ((1, 10), 'or_'), ((1, 11), 'or_'), ((0, 10), 'noir')): o[q[0], q[1], -6] = (c, .3)
    for x, y in ((-3, 12), (-3, 13), (-2, 12), (-2, 13)): o[x, y, -4] = ('nuit', 1.4)
    if vote: bougie(o, 15, 0, h=2, meche=0)
    return px.POSES['tete'], {}


def chapeau_mort_vote(o): return chapeau_mort(o, True)


def de_face(nom):
    """L'objet vu de face, un pixel par cube et sans grain : le dos des jetons de rôle reprend ainsi la tour du jeton de siège."""
    o = Objet(); OBJETS[nom](o); K = np.array(list(o)); (x0, y0, _), (x1, y1, _) = K.min(0), K.max(0)
    im = np.zeros((y1 - y0 + 1, x1 - x0 + 1, 4), np.uint8)
    for x, y, z in sorted(o, key=lambda q: -q[2]): im[y1 - y, x1 - x] = (*np.round(px.ton(*o[x, y, z])).astype(int), 255)
    return im


OBJETS = {f.__name__: f for f in (baton, plume, equerre, outil_baguette, outil_main, outil_centre, outil_gomme, outil_maison, outil_salle, outil_structure, outil_trone,
                                  grimoire, jeton_vivant, jeton_mort, jeton_fantome, lutrin, crane_mort, crane_mort_vote, chapeau_mort, chapeau_mort_vote)}


def fait(nom):
    o = Objet(); pose, plus = OBJETS[nom](o)
    modele, im = px.modele(None, nom, '', o, pose=pose, plus=plus)
    coins = np.array([e[k] for e in modele['elements'] for k in ('from', 'to')])
    if coins.min() < -16 or coins.max() > 32: raise ValueError(f'{nom} sort des limites du jeu (-16 à 32)')
    texture = 'item/outils/' + nom.removeprefix('outil_') if nom.startswith('outil_') else 'item/objets/' + nom
    modele['textures'] = {'t': 'valcombe:' + texture, 'particle': 'valcombe:' + texture}
    Image.fromarray(im).convert('RGBA').save(cu.MOD / f'textures/{texture}.png', optimize=True)
    (cu.MOD / f'models/item/{nom}.json').write_text(json.dumps(modele, separators=(',', ':')))
    (cu.MOD / f'items/{nom}.json').write_text(json.dumps({'model': {'type': 'minecraft:model', 'model': f'valcombe:item/{nom}'}}, indent=1))
    print(nom, len(modele['elements']), 'faces', im.shape[0], 'px')
    return modele, im


if __name__ == '__main__':
    for n in sys.argv[1:] or OBJETS: fait(n)

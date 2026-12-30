"""Geometria cúbica. As rotações de animações e bones são independentes."""
import math

from tamanho import check_faces


def vector(values):
    if len(values) != 3 or not all(type(n) in (float, int) and math.isfinite(n) for n in values):
        raise ValueError("esperado vetor com três valores finitos")
    return values


def check_cube(cube, *, workshop):
    if workshop:
        if cube.get("type") != "cube":
            raise ValueError("esperado cubo")
        size = [hi - lo for lo, hi in zip(vector(cube["from"]), vector(cube["to"]))]
        if min(size) < 0.5 - 1e-9:
            raise ValueError("espessura inferior a meio voxel")
        faces = cube["faces"]
    else:
        vector(cube["origin"])
        size = vector(cube["size"])
        if min(size) <= 0:
            raise ValueError("cubo sem volume")
        faces = cube["uv"]
    angles = vector(cube.get("rotation", (0, 0, 0)))
    if any(angles):
        pivot = vector(cube["origin" if workshop else "pivot"])
        if workshop and not all(0 <= n <= 16 for n in pivot):
            raise ValueError("pivô Java fora do intervalo de 0 a 16")
        if workshop and (sum(n != 0 for n in angles) != 1 or max(map(abs, angles)) > 45):
            raise ValueError("rotação Java exige um eixo entre -45° e +45°")
    if not workshop and isinstance(faces, list):
        u, v = faces
        x, y, z = size
        if not (0 <= u <= 128 - 2 * (x + z) and 0 <= v <= 128 - y - z):
            raise ValueError("UV de caixa fora do atlas")
    else:
        check_faces(faces, size, workshop=workshop)

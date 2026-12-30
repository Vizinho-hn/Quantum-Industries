"""Escala dos pilotos da oficina e dos modelos GeckoLib autorais."""
import math

FACE_AXES = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1),
             "up": (0, 2), "down": (0, 2)}


def check_atlas(width, height, expected):
    if (width, height) != (expected, expected):
        raise ValueError(f"atlas {width}×{height}, esperado {expected}×{expected}")


def check_faces(faces, size, *, workshop):
    side = 64 if workshop else 128
    if workshop and set(faces) != set(FACE_AXES):
        raise ValueError("o cubo da oficina precisa de seis faces")
    if not faces or not set(faces).issubset(FACE_AXES):
        raise ValueError("faces UV ausentes ou desconhecidas")
    for name, face in faces.items():
        if workshop:
            u, v, end_u, end_v = face["uv"]
            x, y = FACE_AXES[name]
            if (face["texture"] != 0 or face.get("rotation", 0)
                    or any(n != int(n) for n in (u, v, end_u, end_v))
                    or not math.isclose(abs(end_u - u), 2 * size[x])
                    or not math.isclose(abs(end_v - v), 2 * size[y])):
                raise ValueError(f"{name} fora da escala de 2 pixels por unidade")
        else:
            u, v = face["uv"]
            w, h = face["uv_size"]
            end_u, end_v = u + w, v + h
        if u == end_u or v == end_v or not all(0 <= n <= side for n in (u, v, end_u, end_v)):
            raise ValueError(f"UV vazia ou fora do atlas em {name}")

"""Leitura de atlas PNG em memória, sem abrir aplicativo gráfico."""
import base64
import io

from tamanho import check_atlas


def check_png(data, side):
    from PIL import Image

    with Image.open(io.BytesIO(data), formats=["PNG"]) as image:
        check_atlas(image.width, image.height, side)
        image.verify()


def check_sheet(textures):
    texture, = textures
    header, _, payload = texture["source"].partition(",")
    if header != "data:image/png;base64" or texture.get("path") or texture.get("relative_path"):
        raise ValueError("a oficina exige um PNG incorporado")
    for key in ("width", "height", "uv_width", "uv_height"):
        if texture.get(key, 64) != 64:
            raise ValueError(f"dimensão da textura incorreta em {key}")
    check_png(base64.b64decode(payload, validate=True), 64)

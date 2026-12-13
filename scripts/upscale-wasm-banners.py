"""Build the Wasm-only 4K wallpaper set with Pillow (python -m pip install Pillow)."""

from argparse import ArgumentParser
from pathlib import Path

from PIL import Image, ImageFilter, ImageOps


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "assets/banners"
OUTPUT = ROOT / "minkoi-cmp/composeApp/src/wasmJsMain/resources/banners-4k"
LONG_EDGE = 3840
# Local masters confirmed to match the artwork and framing of the numbered crop.
MASTERS = {
    "alya/pc/14.webp": "banner_alya_pc2.jpg",
    "hinako/pc/01.webp": "banner_hinako_pc.jpg",
    "hinako/pc/02.webp": "banner_hinako_pc2.jpg",
    "mahiru/pc/10.webp": "banner_mahiru_pc2.jpg",
    "mahiru/phone/01.webp": "banner_mahiru_phone.jpg",
    "sakuramiku/pc/01.webp": "banner_sakuramiku_pc.jpg",
    "sakuramiku/pc/08.webp": "banner_sakuramiku_pc2.jpg",
    "umi/pc/02.webp": "banner_umi_pc2.jpg",
}


def sharpen_luma(image: Image.Image, radius: float, percent: int, threshold: int) -> Image.Image:
    alpha = image.getchannel("A") if "A" in image.getbands() else None
    luma, cb, cr = image.convert("YCbCr").split()
    luma = luma.filter(ImageFilter.UnsharpMask(radius=radius, percent=percent, threshold=threshold))
    sharpened = Image.merge("YCbCr", (luma, cb, cr)).convert("RGB")
    if alpha is not None:
        sharpened.putalpha(alpha)
    return sharpened


def upscale_banner(source: Path, output: Path, resume: bool) -> None:
    relative = source.relative_to(SOURCE)
    destination = output / relative
    if resume and destination.is_file():
        with Image.open(destination) as existing:
            if max(existing.size) >= LONG_EDGE:
                return
    destination.parent.mkdir(parents=True, exist_ok=True)
    partial = destination.with_suffix(".webp.tmp")
    with Image.open(source) as reference:
        w, h = ImageOps.exif_transpose(reference).size
    scale = max(1, LONG_EDGE / max(w, h))
    size = (round(w * scale), round(h * scale))
    master_name = MASTERS.get(relative.as_posix())
    master = SOURCE.parent / master_name if master_name else source
    with Image.open(master) as original:
        image = ImageOps.exif_transpose(original)
        icc_profile = image.info.get("icc_profile")
        if scale > 1:
            # Enhance existing edges at source scale. A high threshold leaves
            # soft backgrounds and compression noise alone, especially on tiny inputs.
            image = sharpen_luma(image, radius=0.9, percent=62, threshold=6 if scale > 4 else 4)
            image = ImageOps.fit(image, size, method=Image.Resampling.LANCZOS) if master_name else image.resize(
                size, Image.Resampling.LANCZOS
            )
            image = sharpen_luma(image, radius=1.0, percent=30, threshold=4)
        image.save(partial, format="WEBP", quality=97, method=2, icc_profile=icc_profile)
    partial.replace(destination)


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--resume", action="store_true", help="Keep already generated 4K files")
    parser.add_argument("--output", type=Path, default=OUTPUT)
    args = parser.parse_args()
    sources = sorted(SOURCE.rglob("*.webp"))
    if not sources:
        raise SystemExit(f"No banner files in {SOURCE}")
    for index, source in enumerate(sources, start=1):
        upscale_banner(source, args.output, args.resume)
        if index % 10 == 0:
            print(f"{index}/{len(sources)} banners ready", flush=True)
    print(f"All {len(sources)} banners ready in {args.output}")

# language: Python 3.14, file: scripts/upscale-wasm-banners.py, target: MINKOI banners-4k rebuild
"""Rebuild the Wasm-only 4K banner set (long edge 3840) from `assets/banners`.

Every numbered crop is the authoritative framing (BannerBreeze face bounds are authored against
it), so sources are never re-cropped:

  1. Weak numbered crops (long edge < --sr-max-source, default 1400px) run through tiled x4
     super-resolution when --sr-model points at an ONNX model (onnxruntime CPU, fixed 128x128 or
     dynamic input), then LANCZOS to 3840 with a light luma unsharp.
  2. Everything else uses tuned LANCZOS + luma unsharp directly.

The PNG/WebP never change aspect; output paths mirror `assets/banners` under `banners-4k`.
"""

from argparse import ArgumentParser
from pathlib import Path

from PIL import Image, ImageFilter, ImageOps

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "assets/banners"
OUTPUT = ROOT / "minkoi-cmp/composeApp/src/wasmJsMain/resources/banners-4k"
LONG_EDGE = 3840
# Crops below this source long edge go through super-resolution when --sr-model is set.
SR_MAX_SOURCE = 1400


def sharpen_luma(image: Image.Image, radius: float, percent: int, threshold: int) -> Image.Image:
    alpha = image.getchannel("A") if "A" in image.getbands() else None
    luma, cb, cr = image.convert("YCbCr").split()
    luma = luma.filter(ImageFilter.UnsharpMask(radius=radius, percent=percent, threshold=threshold))
    sharpened = Image.merge("YCbCr", (luma, cb, cr)).convert("RGB")
    if alpha is not None:
        sharpened.putalpha(alpha)
    return sharpened


class SuperResolution:
    """Tiled x4 ONNX upscaler. Handles fixed (128x128) and dynamic input models."""

    def __init__(self, model_path: Path, threads: int = 2):
        import numpy as np
        import onnxruntime as ort

        self.np = np
        opts = ort.SessionOptions()
        opts.intra_op_num_threads = threads
        opts.inter_op_num_threads = 1
        opts.graph_optimization_level = ort.GraphOptimizationLevel.ORT_ENABLE_ALL
        self.sess = ort.InferenceSession(str(model_path), sess_options=opts, providers=["CPUExecutionProvider"])
        inp = self.sess.get_inputs()[0]
        self.name = inp.name
        self.fixed = inp.shape[2] if all(isinstance(d, int) for d in inp.shape[2:]) else None
        self.scale = 4

    def upscale(self, image: Image.Image, tile: int = 128, overlap: int = 12) -> Image.Image:
        np = self.np
        arr = np.asarray(image.convert("RGB"), dtype=np.float32) / 255.0
        x = arr.transpose(2, 0, 1)[None]
        _, _, h, w = x.shape
        out = np.zeros((1, 3, h * self.scale, w * self.scale), dtype=np.float32)
        s = self.scale
        if self.fixed:
            step = self.fixed
            for y0 in range(0, h, step):
                for x0 in range(0, w, step):
                    y1, x1 = min(y0 + step, h), min(x0 + step, w)
                    patch = x[:, :, y0:y1, x0:x1]
                    ph, pw = y1 - y0, x1 - x0
                    if ph < step or pw < step:
                        patch = np.pad(patch, ((0, 0), (0, 0), (0, step - ph), (0, step - pw)), mode="edge")
                    yp, = self.sess.run(None, {self.name: np.ascontiguousarray(patch)})
                    out[:, :, y0 * s:y1 * s, x0 * s:x1 * s] = yp[:, :, : ph * s, : pw * s]
        else:
            step = max(tile - overlap, 1)
            for y0 in range(0, max(h - overlap, 1), step):
                for x0 in range(0, max(w - overlap, 1), step):
                    y1, x1 = min(y0 + tile, h), min(x0 + tile, w)
                    patch = np.ascontiguousarray(x[:, :, y0:y1, x0:x1])
                    yp, = self.sess.run(None, {self.name: patch})
                    out[:, :, y0 * s:y1 * s, x0 * s:x1 * s] = yp[:, :, : (y1 - y0) * s, : (x1 - x0) * s]
        rgb = out[0].transpose(1, 2, 0).clip(0.0, 1.0)
        return Image.fromarray((rgb * 255.0).round().astype("uint8"), "RGB")


def build(source: Path, output: Path, sr: SuperResolution | None, sr_max_source: int, quality: int) -> str:
    relative = source.relative_to(SOURCE)
    destination = output / relative
    destination.parent.mkdir(parents=True, exist_ok=True)
    partial = destination.with_suffix(".webp.tmp")

    with Image.open(source) as crop_file:
        crop_image = ImageOps.exif_transpose(crop_file)
        icc = crop_file.info.get("icc_profile")
        crop_w, crop_h = crop_image.size
        crop_image = crop_image.convert("RGB")
    long_edge = max(crop_w, crop_h)

    base, method = crop_image, "lanczos"
    if sr is not None and long_edge < sr_max_source:
        base = sr.upscale(base)
        method = "sr+lanczos"

    target_scale = LONG_EDGE / long_edge
    target = (round(crop_w * target_scale), round(crop_h * target_scale))
    if base.size != target:
        # Gentle pre-sharpen at source scale; AA-friendly sharpening after the resize.
        if not method.startswith("sr"):
            base = sharpen_luma(base, radius=0.8, percent=45, threshold=5)
        base = base.resize(target, Image.Resampling.LANCZOS)
        base = sharpen_luma(base, radius=1.1, percent=52, threshold=3)
    base.save(partial, format="WEBP", quality=quality, method=2, icc_profile=icc)
    partial.replace(destination)
    return f"{relative.as_posix():28s} {long_edge:4d}px -> {target[0]}x{target[1]} {method}"


if __name__ == "__main__":
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--resume", action="store_true", help="Keep already generated 4K files")
    parser.add_argument("--output", type=Path, default=OUTPUT)
    parser.add_argument("--sr-model", type=Path, help="ONNX x4 super-resolution model for weak sources")
    parser.add_argument("--sr-max-source", type=int, default=SR_MAX_SOURCE)
    parser.add_argument("--sr-threads", type=int, default=2)
    parser.add_argument("--quality", type=int, default=94)
    parser.add_argument("--only", help="Comma-separated persona keys, e.g. mahiru,alya")
    parser.add_argument("--files", help="Comma-separated crop paths relative to assets/banners")
    parser.add_argument("--report", type=Path, help="Write one line per processed banner to this file")
    args = parser.parse_args()

    sr = SuperResolution(args.sr_model, args.sr_threads) if args.sr_model else None
    sources = sorted(SOURCE.rglob("*.webp"))
    if args.only:
        keys = {k.strip() for k in args.only.split(",")}
        sources = [s for s in sources if s.relative_to(SOURCE).parts[0] in keys]
    if args.files:
        wanted = {k.strip() for k in args.files.split(",")}
        sources = [s for s in sources if s.relative_to(SOURCE).as_posix() in wanted]
    if not sources:
        raise SystemExit(f"No banner files in {SOURCE}")
    report = []
    for index, source in enumerate(sources, start=1):
        relative = source.relative_to(SOURCE).as_posix()
        destination = args.output / relative
        if args.resume and destination.is_file():
            with Image.open(destination) as existing:
                if max(existing.size) >= LONG_EDGE:
                    continue
        try:
            line = build(source, args.output, sr, args.sr_max_source, args.quality)
        except Exception as exc:  # keep the batch alive and record the failure
            line = f"FAILED {relative}: {exc!r}"
            print(line, flush=True)
        report.append(line)
        print(line, flush=True)
        if args.report:
            args.report.write_text("\n".join(report) + "\n", encoding="utf-8")
        if index % 10 == 0:
            print(f"{index}/{len(sources)} banners ready", flush=True)
    if args.report:
        args.report.write_text("\n".join(report) + "\n", encoding="utf-8")
    print(f"All {len(sources)} banners ready in {args.output}")

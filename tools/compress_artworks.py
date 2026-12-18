#!/usr/bin/env python3
"""Compress selected public-domain artworks from the local Art-Archive for offline quiz use.

Usage:
    python tools/compress_artworks.py \
        --manifest "/path/to/art-archive/manifest/manifest.json" \
        --out app/src/main/assets/artworks \
        --selection tools/artwork_selection.json

The script never modifies source artworks. Output is progressive JPEG, longest edge 1280 px,
quality 80, metadata stripped, with a credits report written to docs/ARTWORK_CREDITS.md.
"""
from __future__ import annotations

import argparse
import io
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--manifest", required=True, help="Path to the Art-Archive manifest.json file")
    parser.add_argument("--archive", default=None, help="Archive root (defaults to manifest/../../../)")
    parser.add_argument("--out", default=str(ROOT / "app/src/main/assets/artworks"))
    parser.add_argument("--selection", default=str(ROOT / "tools/artwork_selection.json"))
    parser.add_argument("--credits", default=str(ROOT / "docs/ARTWORK_CREDITS.md"))
    parser.add_argument("--catalog", default=str(ROOT / "tools/artworks_catalog.json"))
    parser.add_argument("--max-edge", type=int, default=1280)
    parser.add_argument("--quality", type=int, default=80)
    args = parser.parse_args()

    manifest_path = Path(args.manifest)
    archive_root = Path(args.archive) if args.archive else manifest_path.parents[2]
    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)

    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    by_id = {e["entry_id"]: e for e in manifest["entries"]}
    selection = json.loads(Path(args.selection).read_text(encoding="utf-8"))

    credits = [
        "# 示例配图版权与来源",
        "",
        "应用内示例题配图来自本地 `Art-Archive` 美术作品库，均为公有领域 / CC0 / 馆方开放数据。",
        "为适应移动端刷题，仅做等比缩小与有损压缩，未裁切、未去除任何水印或馆藏标识。",
        "",
        "| 应用内文件 | 作者 / 作品 | 馆藏 / 来源 | 原始尺寸 | 压缩后 | 授权 |",
        "| --- | --- | --- | --- | --- | --- |",
    ]
    total_before = 0
    total_after = 0
    catalog = []
    for item in selection:
        entry = by_id.get(item["entry_id"])
        if entry is None:
            print(f"[skip] entry not found: {item['entry_id']}")
            continue
        src = archive_root / entry["target_folder"] / entry["suggested_name"]
        if not src.is_file():
            print(f"[skip] file missing: {src}")
            continue
        before = src.stat().st_size
        with Image.open(src) as im:
            im = im.convert("RGB")
            im.thumbnail((args.max_edge, args.max_edge), Image.Resampling.LANCZOS)
            buf = io.BytesIO()
            im.save(buf, "JPEG", quality=args.quality, optimize=True, progressive=True)
            data = buf.getvalue()
            width, height = im.size
        dest = out_dir / f"{item['slug']}.jpg"
        dest.write_bytes(data)
        after = len(data)
        total_before += before
        total_after += after
        artist = entry["artist_cn"]
        if "《" in item["name"] and "》" in item["name"]:
            title = item["name"].split("《", 1)[1].split("》", 1)[0]
        else:
            title = entry["title_cn"]
        credits.append(
            f"| `{dest.name}` | {artist}《{title}》 | {entry['collection']}；{entry['source_platform']} | "
            f"{entry['width']}×{entry['height']} | {width}×{height}，{after / 1024:.0f} KB | "
            f"{entry['license']}；[来源]({entry['source_url']}) |"
        )
        catalog.append({
            "slug": item["slug"],
            "file": dest.name,
            "entry_id": entry["entry_id"],
            "name": item["name"],
            "artist_cn": entry["artist_cn"],
            "artist_foreign": entry.get("artist_foreign", ""),
            "title_cn": entry["title_cn"],
            "title_foreign": entry.get("title_foreign", ""),
            "era": entry.get("era", ""),
            "date_text": entry.get("date_text", ""),
            "medium": entry.get("medium", ""),
            "collection": entry.get("collection", ""),
            "source_platform": entry.get("source_platform", ""),
            "source_url": entry.get("source_url", ""),
            "rights": entry.get("rights", ""),
            "license": entry.get("license", ""),
            "original_width": entry.get("width", 0),
            "original_height": entry.get("height", 0),
            "width": width,
            "height": height,
            "bytes": after,
        })
        print(f"[ok] {dest.name}: {before / 1024 / 1024:.1f} MB -> {after / 1024:.0f} KB ({width}x{height})")

    credits += [
        "",
        f"共选择 {len(selection)} 项；已输出 {sum(1 for _ in out_dir.glob('*.jpg'))} 张。",
        f"源文件合计 {total_before / 1024 / 1024:.1f} MB，压缩后合计 {total_after / 1024:.0f} KB。",
        "",
        "> 说明：作品本身的著作权状态以原馆藏/来源页面为准；上述授权信息取自 Art-Archive manifest。",
        "",
    ]
    Path(args.credits).parent.mkdir(parents=True, exist_ok=True)
    Path(args.credits).write_text("\n".join(credits), encoding="utf-8")
    Path(args.catalog).write_text(json.dumps(catalog, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"catalog written: {args.catalog} ({len(catalog)} items)")


if __name__ == "__main__":
    main()

from __future__ import annotations

import math
from pathlib import Path

import fitz  # PyMuPDF
from PIL import Image, ImageOps, ImageDraw
import win32com.client


ROOT = Path("E:/Users/86186/Desktop/grauduation_code/triflow-main")
DOCS = [
    ROOT / "output" / "defense-materials" / "沉浸式国风剧本杀平台-演示流程剧本.docx",
    ROOT / "output" / "defense-materials" / "沉浸式国风剧本杀平台-答辩模拟问答.docx",
    ROOT / "output" / "defense-materials" / "沉浸式国风剧本杀平台-功能详细说明文档.docx",
]
OUT = ROOT / "output" / "defense-materials" / "doc-preview"
OUT.mkdir(parents=True, exist_ok=True)


def export_pdf(docx_path: Path, pdf_path: Path) -> None:
    word = win32com.client.DispatchEx("Word.Application")
    word.Visible = False
    word.DisplayAlerts = 0
    doc = word.Documents.Open(str(docx_path), ReadOnly=True)
    try:
        # 17 = wdExportFormatPDF
        doc.ExportAsFixedFormat(str(pdf_path), 17)
    finally:
        doc.Close(False)
        word.Quit()


def render_pdf(pdf_path: Path, out_dir: Path) -> list[Path]:
    pages: list[Path] = []
    doc = fitz.open(str(pdf_path))
    try:
        for i, page in enumerate(doc):
            pix = page.get_pixmap(matrix=fitz.Matrix(2, 2), alpha=False)
            path = out_dir / f"page-{i+1:02d}.png"
            pix.save(str(path))
            pages.append(path)
    finally:
        doc.close()
    return pages


def contact_sheet(image_paths: list[Path], out_path: Path, columns: int = 2, thumb_width: int = 420) -> None:
    if not image_paths:
        return
    thumbs = []
    for path in image_paths:
        img = Image.open(path).convert("RGB")
        ratio = thumb_width / img.width
        size = (thumb_width, max(1, int(img.height * ratio)))
        thumb = ImageOps.contain(img, size)
        thumbs.append((path.name, thumb))

    rows = math.ceil(len(thumbs) / columns)
    pad = 18
    label_h = 28
    col_width = max(t[1].width for t in thumbs) + pad * 2
    row_heights = []
    for row in range(rows):
        cells = thumbs[row * columns : (row + 1) * columns]
        row_heights.append(max((img.height for _, img in cells), default=0) + label_h + pad * 2)
    sheet_w = col_width * columns
    sheet_h = sum(row_heights)
    sheet = Image.new("RGB", (sheet_w, sheet_h), "white")
    draw = ImageDraw.Draw(sheet)

    y = 0
    for row in range(rows):
        row_items = thumbs[row * columns : (row + 1) * columns]
        row_h = row_heights[row]
        for col in range(columns):
            x = col * col_width
            if col >= len(row_items):
                continue
            name, img = row_items[col]
            sheet.paste(img, (x + pad, y + pad))
            draw.rectangle([x + pad, y + pad, x + pad + img.width, y + pad + img.height], outline="#D0C6B6", width=1)
            draw.text((x + pad, y + pad + img.height + 6), name, fill="#444444")
        y += row_h

    sheet.save(out_path)


def main() -> None:
    results = []
    for docx_path in DOCS:
        stem = docx_path.stem
        work_dir = OUT / stem
        work_dir.mkdir(parents=True, exist_ok=True)
        pdf_path = work_dir / f"{stem}.pdf"
        export_pdf(docx_path, pdf_path)
        pages = render_pdf(pdf_path, work_dir)
        sheet = OUT / f"{stem}-contact-sheet.png"
        contact_sheet(pages, sheet, columns=2)
        results.append((docx_path, pdf_path, sheet, len(pages)))
    for item in results:
        print(item[0])
        print("  pdf:", item[1])
        print("  sheet:", item[2])
        print("  pages:", item[3])


if __name__ == "__main__":
    main()

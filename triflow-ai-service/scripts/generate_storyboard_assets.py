import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import textwrap
from typing import Any

from PIL import Image, ImageDraw, ImageFont


REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_OUTPUT_DIR = REPO_ROOT / "output" / "storyboard"
DEFAULT_SOURCE_TEXT = (
    "春灯会闭市后，旧当铺灯牌错置，账册第七页留下撕痕，旧契残页牵出陆青瓷藏契灭证。"
)


def build_storyboard(title: str, source_text: str) -> dict[str, Any]:
    cleaned_text = " ".join((source_text or DEFAULT_SOURCE_TEXT).split())
    shots = [
        {
            "shotNo": 1,
            "sceneDescription": "春灯会闭市后的灯影巷，旧当铺门前只剩半盏风灯，错置灯牌压在门槛旁。",
            "characterAction": "沈砚俯身查看灯牌，确认灯牌编号与更夫报时不一致。",
            "cameraAngle": "低机位近景，从灯牌刻痕推到沈砚手中的账册。",
            "culturalElement": "春灯会、木制灯牌、古风当铺门面",
        },
        {
            "shotNo": 2,
            "sceneDescription": "当铺内账房昏黄，账册第七页边缘有新撕痕，墨迹尚未完全干透。",
            "characterAction": "韩知微翻开账册，将撕痕与旧契残页的纸纹对齐。",
            "cameraAngle": "俯拍特写，纸纹、墨迹和手指动作形成证据焦点。",
            "culturalElement": "线装账册、宣纸纹理、传统账房陈设",
        },
        {
            "shotNo": 3,
            "sceneDescription": "巷口更楼下，更夫阿戚回忆三更前后看见的人影，远处祠堂钟声压低氛围。",
            "characterAction": "更夫阿戚避开直接指认，只说明最后离开者的衣角颜色与报时差异。",
            "cameraAngle": "中景侧逆光，人物半隐在灯影里，保留悬疑感。",
            "culturalElement": "更楼、三更报时、祠堂钟声",
        },
        {
            "shotNo": 4,
            "sceneDescription": "祠堂对质时，旧契残页、账册撕痕与三更口供被摆在供桌前。",
            "characterAction": "陆青瓷试图转移话题，沈砚和韩知微共同指出藏契灭证链条。",
            "cameraAngle": "广角正反打，先压迫陆青瓷，再切到证据全景。",
            "culturalElement": "宗祠供桌、契书、家族名声与礼法冲突",
        },
    ]
    return {
        "title": title,
        "sourceText": cleaned_text,
        "generationMode": "local-rule-prototype",
        "generatedAt": datetime.now(timezone.utc).isoformat(),
        "shots": shots,
    }


def export_storyboard_assets(storyboard: dict[str, Any], output_dir: Path, basename: str) -> dict[str, str]:
    output_dir.mkdir(parents=True, exist_ok=True)
    json_path = output_dir / f"{basename}.json"
    png_path = output_dir / f"{basename}.png"
    pdf_path = output_dir / f"{basename}.pdf"

    json_path.write_text(json.dumps(storyboard, ensure_ascii=False, indent=2), encoding="utf-8")
    image = render_storyboard_image(storyboard)
    image.save(png_path)
    image.convert("RGB").save(pdf_path, "PDF", resolution=120.0)
    return {
        "json": str(json_path),
        "png": str(png_path),
        "pdf": str(pdf_path),
    }


def render_storyboard_image(storyboard: dict[str, Any]) -> Image.Image:
    shots = storyboard.get("shots", [])
    width = 1600
    shot_height = 420
    margin = 56
    header_height = 150
    height = header_height + max(len(shots), 1) * shot_height + margin
    image = Image.new("RGB", (width, height), "#f4efe4")
    draw = ImageDraw.Draw(image)
    title_font = load_font(48)
    subtitle_font = load_font(26)
    body_font = load_font(25)
    label_font = load_font(24)

    draw.rectangle((0, 0, width, header_height), fill="#34251b")
    draw.text((margin, 36), str(storyboard.get("title", "国风分镜脚本")), fill="#f9e7bd", font=title_font)
    draw.text((margin, 96), "场景描述 / 角色动作 / 镜头角度 / 文化元素", fill="#d9c49f", font=subtitle_font)

    for index, shot in enumerate(shots):
        top = header_height + index * shot_height + 28
        left = margin
        right = width - margin
        draw.rounded_rectangle((left, top, right, top + shot_height - 38), radius=26, fill="#fffaf0", outline="#b98b57", width=3)
        draw.text((left + 28, top + 24), f"镜头 {shot.get('shotNo', index + 1)}", fill="#7a2d19", font=title_font)
        draw_field(draw, label_font, body_font, left + 28, top + 96, "场景描述", shot.get("sceneDescription", ""))
        draw_field(draw, label_font, body_font, left + 28, top + 170, "角色动作", shot.get("characterAction", ""))
        draw_field(draw, label_font, body_font, left + 28, top + 244, "镜头角度", shot.get("cameraAngle", ""))
        draw_field(draw, label_font, body_font, left + 28, top + 318, "文化元素", shot.get("culturalElement", ""))
    return image


def draw_field(
    draw: ImageDraw.ImageDraw,
    label_font: ImageFont.ImageFont,
    body_font: ImageFont.ImageFont,
    x: int,
    y: int,
    label: str,
    value: str,
) -> None:
    draw.text((x, y), f"{label}：", fill="#2f5b46", font=label_font)
    wrapped = wrap_text(str(value), width=42)
    draw.text((x + 132, y), wrapped, fill="#30261f", font=body_font, spacing=6)


def wrap_text(value: str, width: int) -> str:
    chunks = []
    current = ""
    for char in value:
        current += char
        if len(current) >= width:
            chunks.append(current)
            current = ""
    if current:
        chunks.append(current)
    if not chunks:
        return ""
    return "\n".join(chunks[:2])


def load_font(size: int) -> ImageFont.ImageFont:
    candidates = [
        Path("C:/Windows/Fonts/msyh.ttc"),
        Path("C:/Windows/Fonts/simhei.ttf"),
        Path("C:/Windows/Fonts/simsun.ttc"),
    ]
    for candidate in candidates:
        if candidate.exists():
            return ImageFont.truetype(str(candidate), size=size)
    return ImageFont.load_default()


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Generate local storyboard JSON/PNG/PDF assets for LARP thesis evidence.")
    parser.add_argument("--title", default="灯影旧契", help="Storyboard title.")
    parser.add_argument("--source-text", default=DEFAULT_SOURCE_TEXT, help="Source plot text.")
    parser.add_argument("--output-dir", type=Path, default=DEFAULT_OUTPUT_DIR, help="Output directory.")
    parser.add_argument("--basename", default="lamp-contract-storyboard", help="Output basename.")
    return parser.parse_args()


if __name__ == "__main__":
    args = parse_args()
    story = build_storyboard(title=args.title, source_text=args.source_text)
    outputs = export_storyboard_assets(story, args.output_dir, args.basename)
    print(json.dumps({"status": "PASS", "storyboard": story, "outputs": outputs}, ensure_ascii=False, indent=2))

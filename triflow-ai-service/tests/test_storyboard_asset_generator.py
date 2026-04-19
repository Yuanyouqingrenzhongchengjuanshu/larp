import json
from pathlib import Path
import tempfile
import unittest

from scripts.generate_storyboard_assets import build_storyboard, export_storyboard_assets


class StoryboardAssetGeneratorTest(unittest.TestCase):

    def test_build_storyboard_should_include_scene_action_camera_and_culture_fields(self) -> None:
        storyboard = build_storyboard(
            title="灯影旧契",
            source_text="春灯会闭市后，旧当铺灯牌错置，账册第七页留下撕痕，旧契残页牵出陆青瓷藏契灭证。",
        )

        self.assertEqual("灯影旧契", storyboard["title"])
        self.assertGreaterEqual(len(storyboard["shots"]), 4)
        first_shot = storyboard["shots"][0]
        for field in ("sceneDescription", "characterAction", "cameraAngle", "culturalElement"):
            self.assertIn(field, first_shot)
            self.assertTrue(first_shot[field])

    def test_export_storyboard_assets_should_write_json_png_and_pdf(self) -> None:
        storyboard = build_storyboard(
            title="灯影旧契",
            source_text="春灯会闭市后，旧当铺灯牌错置，账册第七页留下撕痕，旧契残页牵出陆青瓷藏契灭证。",
        )

        with tempfile.TemporaryDirectory() as temp_dir:
            result = export_storyboard_assets(storyboard, Path(temp_dir), basename="lamp-contract-storyboard")

            json_path = Path(result["json"])
            png_path = Path(result["png"])
            pdf_path = Path(result["pdf"])
            self.assertTrue(json_path.exists())
            self.assertTrue(png_path.exists())
            self.assertTrue(pdf_path.exists())
            self.assertEqual("PNG", png_path.read_bytes()[1:4].decode("ascii"))
            self.assertEqual(b"%PDF", pdf_path.read_bytes()[:4])

            saved = json.loads(json_path.read_text(encoding="utf-8"))
            self.assertEqual("灯影旧契", saved["title"])
            self.assertEqual(len(storyboard["shots"]), len(saved["shots"]))


if __name__ == "__main__":
    unittest.main()

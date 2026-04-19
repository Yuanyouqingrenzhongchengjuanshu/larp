from __future__ import annotations

import json
import sys
from pathlib import Path
from typing import Any

from playwright.sync_api import Page, sync_playwright


if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


BASE_URL = "http://127.0.0.1:7200"
PASSWORD = "root"
PLAYER_SUMMARY = Path("output/browser-lamp-contract-player-actions/player-browser-actions-summary.json")
OUTPUT_DIR = Path("output/browser-lamp-contract-three-scene")


def log(message: str) -> None:
    print(message, flush=True)


def login(page: Page, username: str) -> None:
    page.goto(f"{BASE_URL}/auth/login", wait_until="networkidle")
    page.locator('input[name="username"]').fill(username)
    page.locator('input[name="password"]').fill(PASSWORD)
    page.locator('button[aria-label="login"]').click(force=True)
    page.wait_for_url("**/larp/home", timeout=20000)
    log(f"[{username}] login ok")


def canvas_has_non_empty_pixels(page: Page) -> bool:
    return bool(page.evaluate(
        """
        () => {
          const canvas = document.querySelector('[data-testid="session-immersive-scene-canvas"]');
          if (!canvas) return false;
          const rect = canvas.getBoundingClientRect();
          if (rect.width < 80 || rect.height < 80) return false;
          const gl = canvas.getContext('webgl2') || canvas.getContext('webgl');
          if (!gl) return false;
          const width = gl.drawingBufferWidth;
          const height = gl.drawingBufferHeight;
          if (!width || !height) return false;
          const points = [
            [Math.floor(width * 0.5), Math.floor(height * 0.5)],
            [Math.floor(width * 0.35), Math.floor(height * 0.42)],
            [Math.floor(width * 0.65), Math.floor(height * 0.58)],
          ];
          return points.some(([x, y]) => {
            const pixels = new Uint8Array(4);
            gl.readPixels(x, y, 1, 1, gl.RGBA, gl.UNSIGNED_BYTE, pixels);
            return pixels[0] > 0 || pixels[1] > 0 || pixels[2] > 0 || pixels[3] > 0;
          });
        }
        """,
    ))


def main() -> int:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    player_summary = json.loads(PLAYER_SUMMARY.read_text(encoding="utf-8"))
    session_id = str(player_summary["sessionId"])
    console_errors: list[str] = []

    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(headless=True)
        context = browser.new_context(viewport={"width": 1440, "height": 1000})
        page = context.new_page()
        page.on("pageerror", lambda exc: console_errors.append(str(exc)))
        page.on(
            "console",
            lambda message: console_errors.append(message.text)
            if message.type == "error"
            else None,
        )

        try:
            login(page, "jack")
            page.goto(f"{BASE_URL}/player/sessions/{session_id}", wait_until="networkidle")
            page.wait_for_selector('[data-testid="session-immersive-scene"]', timeout=30000)
            page.wait_for_selector('[data-testid="session-immersive-scene-canvas"]', timeout=30000)
            page.wait_for_function(
                """
                () => {
                  const bodyText = document.body?.innerText || '';
                  return bodyText.includes('Three.js 轻场景')
                    && bodyText.includes('更夫阿戚')
                    && bodyText.includes('小掌柜周循')
                    && bodyText.includes('旧契残页');
                }
                """,
                timeout=30000,
            )
            page.wait_for_timeout(800)
            scene_text = page.locator('[data-testid="session-immersive-scene"]').inner_text(timeout=10000)
            canvas_has_pixels = canvas_has_non_empty_pixels(page)
            screenshot = OUTPUT_DIR / "session-three-scene.png"
            page.locator('[data-testid="session-immersive-scene"]').screenshot(path=str(screenshot))
            summary: dict[str, Any] = {
                "sessionId": session_id,
                "url": page.url,
                "screenshot": str(screenshot),
                "requiredText": ["Three.js 轻场景", "更夫阿戚", "小掌柜周循", "旧契残页"],
                "sceneText": scene_text,
                "canvasHasNonEmptyPixels": canvas_has_pixels,
                "consoleErrors": console_errors,
            }
            (OUTPUT_DIR / "three-scene-browser-verification-summary.json").write_text(
                json.dumps(summary, ensure_ascii=False, indent=2),
                encoding="utf-8",
            )
            log(f"[three-scene] screenshot -> {screenshot}")
            if not canvas_has_pixels:
                raise AssertionError("Three.js canvas did not expose non-empty pixels")
            if console_errors:
                raise AssertionError(f"browser console errors: {console_errors}")
        finally:
            context.close()
            browser.close()

    log("[three-scene] verification ok")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

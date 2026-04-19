from __future__ import annotations

import json
import sys
from pathlib import Path

from playwright.sync_api import Page, sync_playwright


if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


BASE_URL = "http://127.0.0.1:7200"
OUTPUT_DIR = Path("output/browser-lamp-contract")
SMOKE_RESULT = Path("output/lamp-contract-player-smoke-result.json")


def log(message: str) -> None:
    print(message, flush=True)


def assert_contains(page_name: str, body_text: str, expected: list[str]) -> None:
    missing = [item for item in expected if item not in body_text]
    if missing:
        raise AssertionError(f"{page_name} missing text: {', '.join(missing)}")


def login(page: Page) -> None:
    page.goto(f"{BASE_URL}/auth/login", wait_until="networkidle")
    page.locator('input[name="username"]').fill("jack")
    page.locator('input[name="password"]').fill("root")
    page.locator('button[aria-label="login"]').click(force=True)
    page.wait_for_url("**/larp/home", timeout=20000)
    log(f"login ok -> {page.url}")


def capture(page: Page, name: str, url: str, expected_text: list[str]) -> dict[str, object]:
    page.goto(url, wait_until="networkidle")
    page.wait_for_timeout(1000)
    body_text = page.locator("body").inner_text(timeout=10000)
    assert_contains(name, body_text, expected_text)
    screenshot = OUTPUT_DIR / f"{name}.png"
    page.screenshot(path=str(screenshot), full_page=True)
    log(f"{name} ok -> {screenshot}")
    return {
        "name": name,
        "url": page.url,
        "screenshot": str(screenshot),
        "expectedText": expected_text,
    }


def main() -> int:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    result = json.loads(SMOKE_RESULT.read_text(encoding="utf-8"))
    room_id = result["roomId"]
    session_id = result["sessionId"]

    pages = [
        (
            "opening",
            f"{BASE_URL}/player/rooms/{room_id}/opening",
            ["沈砚", "更夫阿戚", "小掌柜周循", "错置灯牌", "账册第七页撕痕"],
        ),
        (
            "session",
            f"{BASE_URL}/player/sessions/{session_id}",
            ["祠堂对质", "更夫阿戚", "小掌柜周循", "旧契残页", "安神散药包", "三更口供"],
        ),
        (
            "settlement",
            f"{BASE_URL}/player/sessions/{session_id}/settlement",
            ["真相成立", "查明真相阵营", "灭证保身阵营", "沈砚", "陆青瓷", "韩知微", "未达成"],
        ),
    ]

    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(headless=True)
        context = browser.new_context(viewport={"width": 1440, "height": 1000})
        page = context.new_page()
        console_errors: list[str] = []
        page.on("pageerror", lambda exc: console_errors.append(str(exc)))
        page.on(
            "console",
            lambda message: console_errors.append(message.text) if message.type == "error" else None,
        )
        try:
            login(page)
            captures = [capture(page, name, url, expected) for name, url, expected in pages]
            summary = {
                "roomId": room_id,
                "sessionId": session_id,
                "captures": captures,
                "consoleErrors": console_errors,
            }
            summary_file = OUTPUT_DIR / "browser-verification-summary.json"
            summary_file.write_text(json.dumps(summary, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            log(f"summary -> {summary_file}")
            if console_errors:
                log("console errors captured:")
                for item in console_errors:
                    log(f"  {item}")
            log("PASS")
            return 0
        except Exception as exc:
            page.screenshot(path=str(OUTPUT_DIR / "error.png"), full_page=True)
            log(f"FAIL: {exc}")
            return 1
        finally:
            context.close()
            browser.close()


if __name__ == "__main__":
    raise SystemExit(main())

from __future__ import annotations

import json
import sys
from pathlib import Path

from playwright.sync_api import Page, TimeoutError, sync_playwright


if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


BASE_URL = "http://127.0.0.1:7200"
OUTPUT_DIR = Path("output/browser-lamp-contract-creator")
SCRIPT_RESULT = Path("output/lamp-contract-script-result.json")


def log(message: str) -> None:
    print(message, flush=True)


def assert_contains(page_name: str, body_text: str, expected: list[str]) -> None:
    missing = [item for item in expected if item not in body_text]
    if missing:
        raise AssertionError(f"{page_name} missing text: {', '.join(missing)}")


def read_field_values(page: Page, selector: str) -> list[str]:
    return page.locator(selector).evaluate_all(
        """elements => elements.map((element) => {
          const value = 'value' in element ? element.value : element.textContent;
          return String(value || '').trim();
        })""",
    )


def assert_field_values(page_name: str, values: list[str], expected: list[str]) -> None:
    missing = [
        item for item in expected
        if not any(item in value for value in values)
    ]
    if missing:
        raise AssertionError(f"{page_name} missing form values: {', '.join(missing)}")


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


def capture_roles(page: Page, version_id: int) -> dict[str, object]:
    url = f"{BASE_URL}/creator/script-versions/{version_id}/roles"
    page.goto(url, wait_until="networkidle")
    page.wait_for_timeout(1000)
    body_text = page.locator("body").inner_text(timeout=10000)
    expected = ["角色设定页", "当前 AI NPC：2 位", "保存角色设定"]
    assert_contains("roles", body_text, expected)

    role_names = read_field_values(page, '[data-testid^="role-name-"]')
    assert_field_values(
        "roles",
        role_names,
        ["沈砚", "陆青瓷", "韩知微", "更夫阿戚", "小掌柜周循"],
    )
    role_types = read_field_values(page, "select")
    if role_types.count("PLAYER") != 3 or role_types.count("AI_NPC") != 2:
        raise AssertionError(f"roles unexpected role type values: {role_types}")

    screenshot = OUTPUT_DIR / "roles.png"
    page.screenshot(path=str(screenshot), full_page=True)
    log(f"roles ok -> {screenshot}")
    return {
        "name": "roles",
        "url": page.url,
        "screenshot": str(screenshot),
        "expectedText": expected,
        "expectedFormValues": role_names,
        "roleTypeValues": role_types,
    }


def capture_plot(page: Page, version_id: int) -> dict[str, object]:
    url = f"{BASE_URL}/creator/script-versions/{version_id}/plot"
    page.goto(url, wait_until="networkidle")
    page.wait_for_timeout(1000)
    body_text = page.locator("body").inner_text(timeout=10000)
    expected = [
        "可视化脚本编辑区",
        "剧情节点画布",
        "node-ending",
        "结局",
        "正确指出陆青瓷藏契",
        "保存剧情草稿",
    ]
    assert_contains("plot", body_text, expected)

    screenshot = OUTPUT_DIR / "plot.png"
    page.screenshot(path=str(screenshot), full_page=True)
    log(f"plot ok -> {screenshot}")
    return {
        "name": "plot",
        "url": page.url,
        "screenshot": str(screenshot),
        "expectedText": expected,
    }


def capture_clues(page: Page, version_id: int) -> dict[str, object]:
    url = f"{BASE_URL}/creator/script-versions/{version_id}/clues"
    page.goto(url, wait_until="networkidle")
    page.wait_for_timeout(1000)
    body_text = page.locator("body").inner_text(timeout=10000)
    expected = ["线索编辑页", "保存线索定义"]
    assert_contains("clues", body_text, expected)

    form_values = read_field_values(page, "input, textarea")
    clue_titles = ["错置灯牌", "账册第七页撕痕", "旧契残页", "安神散药包", "三更口供"]
    assert_field_values("clues", form_values, clue_titles)

    screenshot = OUTPUT_DIR / "clues.png"
    page.screenshot(path=str(screenshot), full_page=True)
    log(f"clues ok -> {screenshot}")
    return {
        "name": "clues",
        "url": page.url,
        "screenshot": str(screenshot),
        "expectedText": expected,
        "expectedFormValues": clue_titles,
    }


def capture_release_with_evaluation(page: Page, version_id: int) -> dict[str, object]:
    url = f"{BASE_URL}/creator/script-versions/{version_id}/release"
    page.goto(url, wait_until="networkidle")
    page.wait_for_timeout(1000)
    initial_text = page.locator("body").inner_text(timeout=10000)
    expected = ["发布页", "AI 可玩性评估", str(version_id), "提交发布申请"]
    assert_contains("release", initial_text, expected)

    page.locator('[data-testid="evaluate-playability"]').click(force=True)
    try:
        page.locator('[data-testid="playability-result"]').wait_for(state="visible", timeout=20000)
    except TimeoutError as exc:
        unavailable_text = page.locator("body").inner_text(timeout=10000)
        if "AI 可玩性评估失败" not in unavailable_text:
            raise AssertionError("release playability result did not render after evaluation click") from exc

        screenshot = OUTPUT_DIR / "release-ai-unavailable.png"
        page.screenshot(path=str(screenshot), full_page=True)
        log(f"release-ai-unavailable captured -> {screenshot}")
        return {
            "name": "release-ai-unavailable",
            "url": page.url,
            "screenshot": str(screenshot),
            "expectedText": expected + ["AI 可玩性评估失败"],
            "playabilityStatus": "AI_UNAVAILABLE",
        }

    evaluated_text = page.locator("body").inner_text(timeout=10000)
    assert_contains("release-evaluation", evaluated_text, ["评分", "等级", "READY", "主档边界", "玩家角色", "AI NPC 职责"])
    screenshot = OUTPUT_DIR / "release-evaluation.png"
    page.screenshot(path=str(screenshot), full_page=True)
    log(f"release-evaluation ok -> {screenshot}")
    return {
        "name": "release-evaluation",
        "url": page.url,
        "screenshot": str(screenshot),
        "expectedText": expected + ["READY", "主档边界", "玩家角色", "AI NPC 职责"],
    }


def main() -> int:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    result = json.loads(SCRIPT_RESULT.read_text(encoding="utf-8"))
    script_id = int(result["scriptId"])
    version_id = int(result["versionId"])

    pages = [
        (
            "scripts",
            f"{BASE_URL}/creator/scripts",
            ["创作台首页", "灯影旧契", "国风悬疑", "架空古风", "进入工作台"],
        ),
        (
            "script-detail",
            f"{BASE_URL}/creator/scripts/{script_id}",
            ["灯影旧契", "版本历史与高级管理", "国风悬疑", "架空古风", str(version_id)],
        ),
        (
            "overview",
            f"{BASE_URL}/creator/script-versions/{version_id}/overview",
            ["版本工作台总览", "灯影旧契", "完成度", "剧情节点", "主干分支", "发布状态"],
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
            captures.append(capture_roles(page, version_id))
            captures.append(capture_plot(page, version_id))
            captures.append(capture_clues(page, version_id))
            captures.append(capture_release_with_evaluation(page, version_id))
            summary = {
                "scriptId": script_id,
                "versionId": version_id,
                "captures": captures,
                "consoleErrors": console_errors,
            }
            summary_file = OUTPUT_DIR / "creator-browser-verification-summary.json"
            summary_file.write_text(json.dumps(summary, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            log(f"summary -> {summary_file}")
            if console_errors:
                log("console errors captured:")
                for item in console_errors:
                    log(f"  {item}")
                raise AssertionError(f"{len(console_errors)} console/page errors captured")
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

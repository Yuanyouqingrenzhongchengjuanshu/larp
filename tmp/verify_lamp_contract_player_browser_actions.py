from __future__ import annotations

import json
import re
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Any

from playwright.sync_api import Page, Response, TimeoutError, sync_playwright


if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


BASE_URL = "http://127.0.0.1:7200"
PASSWORD = "root"
SCRIPT_RESULT = Path("output/lamp-contract-script-result.json")
OUTPUT_DIR = Path("output/browser-lamp-contract-player-actions")


@dataclass(frozen=True)
class PlayerSpec:
    username: str
    action_type_label: str
    content: str


PLAYERS = [
    PlayerSpec(
        username="jack",
        action_type_label="调查",
        content="我查看账册第七页的撕痕，并请小掌柜周循说明旧契原本夹在哪里。",
    ),
    PlayerSpec(
        username="mask",
        action_type_label="说话",
        content="我追问更夫阿戚：三更时谁最后离开旧当铺，灯牌为什么会错置？",
    ),
    PlayerSpec(
        username="chen",
        action_type_label="使用线索",
        content="我把安神散药包与账册撕痕放在一起，说明掌柜死因异常但不能直接定罪。",
    ),
]


def log(message: str) -> None:
    print(message, flush=True)


def assert_contains(page_name: str, body_text: str, expected: list[str]) -> None:
    missing = [item for item in expected if item not in body_text]
    if missing:
        raise AssertionError(f"{page_name} missing text: {', '.join(missing)}")


def response_json(response: Response) -> dict[str, Any]:
    try:
        return response.json()
    except Exception:
        return {"raw": response.text()}


def response_data(response: Response) -> dict[str, Any]:
    payload = response_json(response)
    data = payload.get("data") if isinstance(payload, dict) else None
    return data if isinstance(data, dict) else payload


def first_visible_selector(page: Page, selectors: tuple[str, ...]) -> str | None:
    for selector in selectors:
        locator = page.locator(selector)
        if locator.count() > 0 and locator.first.is_visible():
            return selector
    return None


def click_first_visible(page: Page, selectors: tuple[str, ...], username: str) -> str:
    selector = first_visible_selector(page, selectors)
    if selector is None:
        raise AssertionError(f"[{username}] no visible selector found: {selectors}")
    locator = page.locator(selector).first
    log(f"[{username}] click {selector} -> {locator.inner_text().strip()}")
    locator.click(timeout=8000)
    return selector


def login(page: Page, username: str) -> None:
    page.goto(f"{BASE_URL}/auth/login", wait_until="networkidle")
    page.locator('input[name="username"]').fill(username)
    page.locator('input[name="password"]').fill(PASSWORD)
    page.locator('button[aria-label="login"]').click(force=True)
    page.wait_for_url("**/larp/home", timeout=20000)
    log(f"[{username}] login ok")


def clear_active_session_entry(page: Page, username: str) -> None:
    page.goto(f"{BASE_URL}/player/lobby", wait_until="networkidle")
    page.wait_for_timeout(800)
    clear_button = page.locator('button:has-text("清除入口")')
    if clear_button.count() > 0 and clear_button.first.is_visible():
        clear_button.first.click()
        page.wait_for_timeout(1000)
        log(f"[{username}] cleared active session entry")


def open_script_detail(page: Page, username: str, script_id: int) -> None:
    page.goto(f"{BASE_URL}/player/scripts/{script_id}", wait_until="networkidle")
    page.wait_for_selector('[data-testid="start-match"]', timeout=20000)
    body_text = page.locator("body").inner_text(timeout=10000)
    assert_contains(username, body_text, ["灯影旧契", "开始匹配"])
    log(f"[{username}] script detail ready")


def start_match(page: Page, username: str) -> None:
    page.locator('[data-testid="start-match"]').click()
    page.wait_for_selector('[data-testid="match-player-count"]', timeout=10000)
    log(f"[{username}] match started")


def wait_for_match_ready(page: Page, username: str) -> None:
    page.wait_for_function(
        """
        () => {
          const modal = document.querySelector('[data-testid="match-modal-primary-action"]');
          if (modal && modal.offsetParent !== null) return true;
          const primary = document.querySelector('[data-testid="match-primary-action"]');
          const bodyText = document.body?.innerText || '';
          return !!primary && primary.offsetParent !== null && bodyText.includes('房间号');
        }
        """,
        timeout=45000,
    )
    body_text = page.locator("body").inner_text(timeout=10000)
    assert_contains(username, body_text, ["匹配成功"])
    log(f"[{username}] match ready")


def enter_session(page: Page, username: str) -> str:
    click_first_visible(
        page,
        (
            '[data-testid="match-modal-primary-action"]',
            '[data-testid="match-primary-action"]',
        ),
        username,
    )
    page.wait_for_function(
        """
        () => location.pathname.includes('/player/sessions/')
          || location.pathname.includes('/player/rooms/')
        """,
        timeout=25000,
    )
    if "/player/rooms/" in page.url:
        page.wait_for_selector('text="进入剧情"', timeout=25000)
        click_first_visible(
            page,
            (
                'button:has-text("进入剧情")',
                '[data-testid="opening-primary-action"]',
                '[data-testid="opening-enter-action"]',
            ),
            username,
        )
    page.wait_for_url(re.compile(r".*/player/sessions/[^/?#]+.*"), timeout=25000)
    page.wait_for_selector('[data-testid="session-composer"]', timeout=25000)
    page.wait_for_selector('[data-testid="session-action-content"]', timeout=25000)
    match = re.search(r"/player/sessions/([^/?#]+)", page.url)
    if not match:
        raise AssertionError(f"[{username}] session id not found in url: {page.url}")
    session_id = match.group(1)
    log(f"[{username}] session ready -> {session_id}")
    return session_id


def submit_action(page: Page, player: PlayerSpec, session_id: str) -> dict[str, Any]:
    page.goto(f"{BASE_URL}/player/sessions/{session_id}", wait_until="networkidle")
    page.wait_for_selector('[data-testid="session-composer"]', timeout=25000)
    page.wait_for_selector('[data-testid="session-action-content"]', timeout=25000)
    composer = page.locator('[data-testid="session-composer"]')
    composer.locator(f'button:has-text("{player.action_type_label}")').click()
    page.locator('[data-testid="session-action-content"]').fill(player.content)
    page.locator('[data-testid="submit-session-action"]').click()
    page.wait_for_function(
        """
        (content) => {
          const bodyText = document.body?.innerText || '';
          return bodyText.includes(content);
        }
        """,
        arg=player.content,
        timeout=180000,
    )
    page.wait_for_timeout(2000)
    body_text = page.locator("body").inner_text(timeout=10000)
    stage_match = re.search(r"剧本进行中 · ([^\r\n]+)", body_text)
    result = {
        "accepted": True,
        "observedInTimeline": player.content in body_text,
        "currentStageName": stage_match.group(1).strip() if stage_match else "",
        "settlementButtonVisible": "查看结算页" in body_text,
    }
    log(
        f"[{player.username}] action accepted -> "
        f"stage={result['currentStageName']} "
        f"observedInTimeline={result['observedInTimeline']}"
    )
    return result


def open_settlement(page: Page, session_id: str, username: str) -> dict[str, Any]:
    page.goto(f"{BASE_URL}/player/sessions/{session_id}/settlement", wait_until="networkidle")
    page.wait_for_selector('text="本局结算结果"', timeout=25000)
    body_text = page.locator("body").inner_text(timeout=10000)
    assert_contains(
        "settlement",
        body_text,
        ["真相成立", "查明真相阵营", "灭证保身阵营", "陆青瓷"],
    )
    screenshot = OUTPUT_DIR / f"{username}-settlement.png"
    page.screenshot(path=str(screenshot), full_page=True)
    log(f"[{username}] settlement screenshot -> {screenshot}")
    return {
        "url": page.url,
        "screenshot": str(screenshot),
        "requiredText": ["真相成立", "查明真相阵营", "灭证保身阵营", "陆青瓷"],
    }


def main() -> int:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    script_id = int(json.loads(SCRIPT_RESULT.read_text(encoding="utf-8"))["scriptId"])
    console_errors: dict[str, list[str]] = {player.username: [] for player in PLAYERS}

    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(headless=True)
        contexts = {
            player.username: browser.new_context(viewport={"width": 1440, "height": 1000})
            for player in PLAYERS
        }
        pages = {username: context.new_page() for username, context in contexts.items()}
        for username, page in pages.items():
            page.on("pageerror", lambda exc, user=username: console_errors[user].append(str(exc)))
            page.on(
                "console",
                lambda message, user=username: console_errors[user].append(message.text)
                if message.type == "error"
                else None,
            )

        try:
            for player in PLAYERS:
                page = pages[player.username]
                login(page, player.username)
                clear_active_session_entry(page, player.username)
                open_script_detail(page, player.username, script_id)

            for player in PLAYERS:
                start_match(pages[player.username], player.username)

            for player in PLAYERS:
                wait_for_match_ready(pages[player.username], player.username)

            session_ids = {
                player.username: enter_session(pages[player.username], player.username)
                for player in PLAYERS
            }
            unique_session_ids = sorted(set(session_ids.values()))
            if len(unique_session_ids) != 1:
                raise AssertionError(f"players entered different sessions: {session_ids}")
            session_id = unique_session_ids[0]

            action_results = []
            for player in PLAYERS:
                page = pages[player.username]
                action_results.append({
                    "username": player.username,
                    "actionTypeLabel": player.action_type_label,
                    "result": submit_action(page, player, session_id),
                })
                page.screenshot(
                    path=str(OUTPUT_DIR / f"{player.username}-after-action.png"),
                    full_page=True,
                )

            settlement = open_settlement(pages["jack"], session_id, "jack")
            summary = {
                "scriptId": script_id,
                "sessionId": session_id,
                "players": session_ids,
                "actions": action_results,
                "settlement": settlement,
                "consoleErrors": console_errors,
            }
            summary_file = OUTPUT_DIR / "player-browser-actions-summary.json"
            summary_file.write_text(
                json.dumps(summary, ensure_ascii=False, indent=2) + "\n",
                encoding="utf-8",
            )
            log(f"summary -> {summary_file}")

            non_empty_errors = {
                username: errors
                for username, errors in console_errors.items()
                if errors
            }
            if non_empty_errors:
                raise AssertionError(f"console/page errors captured: {non_empty_errors}")

            log("PASS")
            return 0
        except Exception as exc:
            for username, page in pages.items():
                try:
                    page.screenshot(path=str(OUTPUT_DIR / f"{username}-error.png"), full_page=True)
                except Exception:
                    pass
            log(f"FAIL: {exc}")
            return 1
        finally:
            for context in contexts.values():
                context.close()
            browser.close()


if __name__ == "__main__":
    raise SystemExit(main())

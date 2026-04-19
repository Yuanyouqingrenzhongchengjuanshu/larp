from __future__ import annotations

import os
import re
import sys
from dataclasses import dataclass
from pathlib import Path

from playwright.sync_api import Page, TimeoutError as PlaywrightTimeoutError, sync_playwright


if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


BASE_URL = os.getenv("E2E_BASE_URL", "http://127.0.0.1:7200").rstrip("/")
HEADLESS = os.getenv("E2E_HEADLESS", "1") != "0"
PASSWORD = os.getenv("E2E_PASSWORD", "root")
JACK_USERNAME = os.getenv("E2E_JACK_USERNAME", "jack")
MASK_USERNAME = os.getenv("E2E_MASK_USERNAME", "mask")
SCRIPT_ID_OVERRIDE = os.getenv("E2E_SCRIPT_ID")
MATCH_READY_TIMEOUT_MS = int(os.getenv("E2E_MATCH_TIMEOUT_MS", "30000"))
ROUTE_TRANSITION_TIMEOUT_MS = int(os.getenv("E2E_ROUTE_TIMEOUT_MS", "20000"))
OUTPUT_DIR = Path(os.getenv("E2E_OUTPUT_DIR", "output"))


@dataclass(frozen=True)
class ScriptOption:
    script_id: int
    title: str
    min_players: int
    max_players: int


def log(message: str) -> None:
    print(message, flush=True)


def login_to_lobby(page: Page, username: str) -> None:
    log(f"[{username}] login -> /auth/login")
    page.goto(f"{BASE_URL}/auth/login", wait_until="networkidle")
    page.locator('input[name="username"]').fill(username)
    page.locator('input[name="password"]').fill(PASSWORD)
    page.locator('button[aria-label="login"]').click(force=True)
    page.wait_for_url("**/larp/home", timeout=20000)
    page.goto(f"{BASE_URL}/player/lobby", wait_until="networkidle")
    page.wait_for_selector('[data-testid^="start-match-"]', timeout=20000)
    log(f"[{username}] lobby ready -> {page.url}")


def parse_script_card(card_text: str, script_id: int, title: str) -> ScriptOption:
    player_range = re.search(r"适合\s*(\d+)-(\d+)\s*人体验", card_text)
    if not player_range:
        raise RuntimeError(f"Unable to parse player range for script #{script_id}: {title}")
    return ScriptOption(
        script_id=script_id,
        title=title.strip(),
        min_players=int(player_range.group(1)),
        max_players=int(player_range.group(2)),
    )


def discover_matchable_script(page: Page) -> ScriptOption:
    cards = page.locator('article:has(button[data-testid^="start-match-"])')
    count = cards.count()
    if count == 0:
        raise RuntimeError("No matchable script cards were rendered in the lobby")

    options: list[ScriptOption] = []
    for index in range(count):
        card = cards.nth(index)
        button = card.locator('button[data-testid^="start-match-"]').first
        if button.is_disabled():
            continue
        test_id = button.get_attribute("data-testid") or ""
        match = re.search(r"start-match-(\d+)", test_id)
        if not match:
            continue
        title = card.locator("h2").first.inner_text().strip()
        option = parse_script_card(card.inner_text(), int(match.group(1)), title)
        options.append(option)
        log(
            f"[lobby] candidate script_id={option.script_id} "
            f"title={option.title} players={option.min_players}-{option.max_players}"
        )

    if not options:
        raise RuntimeError("Found lobby cards, but none of them were currently matchable")

    if SCRIPT_ID_OVERRIDE:
        override_id = int(SCRIPT_ID_OVERRIDE)
        for option in options:
            if option.script_id == override_id:
                log(f"[lobby] using override script_id={option.script_id}")
                return option
        raise RuntimeError(f"E2E_SCRIPT_ID={override_id} was not found in the current lobby")

    chosen = sorted(options, key=lambda option: (option.min_players, option.max_players, option.script_id))[0]
    log(
        f"[lobby] selected script_id={chosen.script_id} "
        f"title={chosen.title} players={chosen.min_players}-{chosen.max_players}"
    )
    return chosen


def open_script_detail(page: Page, username: str, option: ScriptOption) -> None:
    page.locator(f'[data-testid="start-match-{option.script_id}"]').click()
    page.wait_for_url(f"**/player/scripts/{option.script_id}", timeout=20000)
    page.wait_for_selector('[data-testid="start-match"]', timeout=20000)
    log(f"[{username}] detail ready -> {page.url}")


def start_match(page: Page, username: str) -> None:
    page.locator('[data-testid="start-match"]').click()
    page.wait_for_timeout(500)
    log(f"[{username}] clicked [data-testid=\"start-match\"]")


def wait_for_match_ready(page: Page, username: str) -> list[str]:
    page.wait_for_function(
        """
        () => {
          const selectors = [
            '[data-testid="match-primary-action"]',
            '[data-testid="match-modal-primary-action"]',
          ];
          return selectors.some((selector) => {
            const node = document.querySelector(selector);
            return !!node && node.offsetParent !== null;
          });
        }
        """,
        timeout=MATCH_READY_TIMEOUT_MS,
    )

    found_selectors: list[str] = []
    for selector in (
        '[data-testid="match-primary-action"]',
        '[data-testid="match-modal-primary-action"]',
    ):
        locator = page.locator(selector)
        if locator.count() > 0 and locator.first.is_visible():
            found_selectors.append(selector)
            log(f"[{username}] ready action {selector} -> {locator.first.inner_text().strip()}")

    if "匹配成功！" not in page.inner_text("body"):
        raise RuntimeError(f"[{username}] match-ready actions appeared without visible success copy")

    return found_selectors


def click_first_visible(page: Page, selectors: tuple[str, ...], username: str, *, timeout_ms: int = 5000) -> str:
    for selector in selectors:
        locator = page.locator(selector)
        if locator.count() > 0 and locator.first.is_visible():
            log(f"[{username}] click {selector} -> {locator.first.inner_text().strip()}")
            locator.first.click(timeout=timeout_ms)
            return selector
    raise RuntimeError(f"[{username}] none of selectors are visible: {selectors}")


def wait_for_session_ready(page: Page, username: str) -> str:
    try:
        page.wait_for_url(re.compile(r".*/player/sessions/[^/?#]+.*"), timeout=ROUTE_TRANSITION_TIMEOUT_MS)
        log(f"[{username}] entered session route -> {page.url}")
    except PlaywrightTimeoutError:
        page.wait_for_url(re.compile(r".*/player/rooms/[^/?#]+/opening.*"), timeout=ROUTE_TRANSITION_TIMEOUT_MS)
        log(f"[{username}] entered opening route -> {page.url}")
        click_first_visible(
            page,
            (
                '[data-testid="opening-primary-action"]',
                '[data-testid="opening-enter-action"]',
                'button:has-text("进入剧情")',
            ),
            username,
        )
        page.wait_for_url(re.compile(r".*/player/sessions/[^/?#]+.*"), timeout=ROUTE_TRANSITION_TIMEOUT_MS)
        log(f"[{username}] entered session route after opening -> {page.url}")

    page.wait_for_selector('[data-testid="session-composer"]', timeout=ROUTE_TRANSITION_TIMEOUT_MS)
    page.wait_for_selector('[data-testid="session-action-content"]', timeout=ROUTE_TRANSITION_TIMEOUT_MS)
    page.wait_for_selector('[data-testid="submit-session-action"]', timeout=ROUTE_TRANSITION_TIMEOUT_MS)
    return page.url


def read_match_player_count(page: Page) -> tuple[int, int, str]:
    count_text = page.locator('[data-testid="match-player-count"]').first.inner_text().strip()
    match = re.search(r"(\d+)\s*/\s*(\d+)", count_text)
    if not match:
        raise RuntimeError(f"Unable to parse match player count from: {count_text}")
    current = int(match.group(1))
    required = int(match.group(2))
    normalized = f"{current}/{required}"
    return current, required, normalized


def dismiss_match_state(page: Page, username: str) -> None:
    for selector in (
        '[data-testid="match-modal-decline-action"]',
        '[data-testid="match-decline-action"]',
    ):
        locator = page.locator(selector)
        if locator.count() > 0 and locator.first.is_visible():
            locator.first.click()
            page.wait_for_timeout(300)
            log(f"[{username}] cleanup click {selector}")
            return


def main() -> int:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)

    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(headless=HEADLESS)
        jack_context = browser.new_context(viewport={"width": 1440, "height": 900})
        mask_context = browser.new_context(viewport={"width": 1440, "height": 900})
        jack_page = jack_context.new_page()
        mask_page = mask_context.new_page()

        try:
            login_to_lobby(jack_page, JACK_USERNAME)
            login_to_lobby(mask_page, MASK_USERNAME)

            option = discover_matchable_script(jack_page)
            open_script_detail(jack_page, JACK_USERNAME, option)
            open_script_detail(mask_page, MASK_USERNAME, option)

            start_match(jack_page, JACK_USERNAME)
            start_match(mask_page, MASK_USERNAME)

            ready_selectors = wait_for_match_ready(jack_page, JACK_USERNAME)
            current_count, required_count, count_text = read_match_player_count(jack_page)
            log(f"[jack] match-player-count -> {count_text}")
            if current_count > required_count:
                raise RuntimeError(
                    f"[jack] invalid match player count: {count_text} for script {option.script_id}"
                )
            if option.min_players == option.max_players == 2 and count_text != "2/2":
                raise RuntimeError(
                    f"[jack] expected 2/2 for two-player script {option.script_id}, got {count_text}"
                )

            click_first_visible(
                jack_page,
                (
                    '[data-testid="match-modal-primary-action"]',
                    '[data-testid="match-primary-action"]',
                ),
                JACK_USERNAME,
                timeout_ms=8000,
            )
            session_url = wait_for_session_ready(jack_page, JACK_USERNAME)
            log(f"[jack] session ready -> {session_url}")
            jack_page.screenshot(
                path=str(OUTPUT_DIR / "test_e2e_match_ready_jack.png"),
                full_page=True,
            )

            log(f"[jack] success route -> {jack_page.url}")
            log(f"[jack] success selectors -> {ready_selectors}")
            log("[result] PASS")
            return 0
        except PlaywrightTimeoutError as exc:
            jack_page.screenshot(
                path=str(OUTPUT_DIR / "test_e2e_match_ready_timeout.png"),
                full_page=True,
            )
            mask_page.screenshot(
                path=str(OUTPUT_DIR / "test_e2e_match_ready_timeout_mask.png"),
                full_page=True,
            )
            log(f"[result] TIMEOUT: {exc}")
            return 1
        except Exception as exc:
            jack_page.screenshot(
                path=str(OUTPUT_DIR / "test_e2e_match_ready_error.png"),
                full_page=True,
            )
            log(f"[result] ERROR: {exc}")
            return 1
        finally:
            try:
                dismiss_match_state(jack_page, JACK_USERNAME)
            except Exception:
                pass
            try:
                dismiss_match_state(mask_page, MASK_USERNAME)
            except Exception:
                pass
            jack_context.close()
            mask_context.close()
            browser.close()


if __name__ == "__main__":
    raise SystemExit(main())

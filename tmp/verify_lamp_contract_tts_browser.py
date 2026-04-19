from __future__ import annotations

import json
import sys
import time
from pathlib import Path

from playwright.sync_api import Page, sync_playwright


if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")


BASE_URL = "http://127.0.0.1:7200"
PASSWORD = "root"
PLAYER_SUMMARY = Path("output/browser-lamp-contract-player-actions/player-browser-actions-summary.json")
OUTPUT_DIR = Path("output/browser-lamp-contract-tts")


def log(message: str) -> None:
    print(message, flush=True)


def tts_probe_script() -> str:
    return """
    (() => {
      const calls = [];
      class FakeSpeechSynthesisUtterance {
        constructor(text) {
          this.text = String(text || '');
          this.rate = 1;
          this.lang = '';
          this.voice = null;
          this.onstart = null;
          this.onend = null;
          this.onerror = null;
        }
      }
      const speechSynthesis = {
        onvoiceschanged: null,
        getVoices() {
          return [{ name: 'Playwright zh-CN voice', lang: 'zh-CN' }];
        },
        speak(utterance) {
          calls.push({
            type: 'speak',
            text: String(utterance && utterance.text || ''),
            rate: utterance && utterance.rate,
            lang: utterance && utterance.lang,
          });
          window.setTimeout(() => utterance && utterance.onstart && utterance.onstart(), 0);
          window.setTimeout(() => utterance && utterance.onend && utterance.onend(), 20);
        },
        cancel() {
          calls.push({ type: 'cancel' });
        },
      };
      Object.defineProperty(window, 'SpeechSynthesisUtterance', {
        configurable: true,
        value: FakeSpeechSynthesisUtterance,
      });
      Object.defineProperty(window, 'speechSynthesis', {
        configurable: true,
        value: speechSynthesis,
      });
      Object.defineProperty(window, '__larpTtsCalls', {
        configurable: true,
        value: calls,
      });
    })();
    """


def login(page: Page, username: str) -> None:
    page.goto(f"{BASE_URL}/auth/login", wait_until="networkidle")
    page.locator('input[name="username"]').fill(username)
    page.locator('input[name="password"]').fill(PASSWORD)
    page.locator('button[aria-label="login"]').click(force=True)
    page.wait_for_url("**/larp/home", timeout=20000)
    log(f"[{username}] login ok")


def open_session(page: Page, username: str, session_id: str) -> None:
    page.goto(f"{BASE_URL}/player/sessions/{session_id}", wait_until="networkidle")
    page.wait_for_selector('[data-testid="session-composer"]', timeout=25000)
    page.wait_for_selector('[data-testid="session-action-content"]', timeout=25000)
    log(f"[{username}] session ready -> {session_id}")


def enable_tts(page: Page) -> None:
    page.locator('[title="语音朗读"]').click()
    page.locator('button:has-text("自动播报")').wait_for(state="visible", timeout=10000)
    auto_off = page.locator('button:has-text("自动播报关")')
    if auto_off.count() > 0 and auto_off.first.is_visible():
        auto_off.first.click()
    page.locator('button:has-text("自动播报开")').wait_for(state="visible", timeout=10000)
    log("[jack] tts enabled with auto-read")


def speak_call_count(page: Page) -> int:
    return int(page.evaluate(
        "() => (window.__larpTtsCalls || []).filter(call => call.type === 'speak').length",
    ))


def wait_for_speak_count(page: Page, expected: int, label: str, timeout: int = 25000) -> None:
    page.wait_for_function(
        """
        (expected) => (window.__larpTtsCalls || [])
          .filter(call => call.type === 'speak').length >= expected
        """,
        arg=expected,
        timeout=timeout,
    )
    log(f"[jack] tts speak observed -> {label}")


def submit_action(page: Page, username: str, label: str, content: str) -> None:
    composer = page.locator('[data-testid="session-composer"]')
    composer.locator(f'button:has-text("{label}")').click()
    page.locator('[data-testid="session-action-content"]').fill(content)
    page.locator('[data-testid="submit-session-action"]').click()
    page.wait_for_function(
        """
        (content) => {
          const bodyText = document.body && document.body.innerText || '';
          return bodyText.includes(content);
        }
        """,
        arg=content,
        timeout=180000,
    )
    log(f"[{username}] submitted -> {content}")


def collect_tts_calls(page: Page) -> list[dict[str, object]]:
    return page.evaluate("() => window.__larpTtsCalls || []")


def main() -> int:
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    player_summary = json.loads(PLAYER_SUMMARY.read_text(encoding="utf-8"))
    session_id = str(player_summary["sessionId"])
    timestamp = int(time.time())
    console_errors: dict[str, list[str]] = {"jack": [], "mask": []}

    with sync_playwright() as playwright:
        browser = playwright.chromium.launch(headless=True)
        jack_context = browser.new_context(viewport={"width": 1440, "height": 1000})
        jack_context.add_init_script(tts_probe_script())
        mask_context = browser.new_context(viewport={"width": 1440, "height": 1000})
        jack = jack_context.new_page()
        mask = mask_context.new_page()

        jack.on("pageerror", lambda exc: console_errors["jack"].append(str(exc)))
        mask.on("pageerror", lambda exc: console_errors["mask"].append(str(exc)))
        jack.on(
            "console",
            lambda message: console_errors["jack"].append(message.text)
            if message.type == "error"
            else None,
        )
        mask.on(
            "console",
            lambda message: console_errors["mask"].append(message.text)
            if message.type == "error"
            else None,
        )

        try:
            login(jack, "jack")
            open_session(jack, "jack", session_id)
            enable_tts(jack)

            before_manual = speak_call_count(jack)
            jack.locator('button:has-text("朗读全部")').click()
            wait_for_speak_count(jack, before_manual + 1, "manual read-all")

            jack_content = f"TTS验证 {timestamp}：我请更夫阿戚复述三更时灯牌为何错位。"
            before_reply = speak_call_count(jack)
            submit_action(jack, "jack", "说话", jack_content)
            wait_for_speak_count(jack, before_reply + 1, "reply after own action", timeout=35000)

            login(mask, "mask")
            open_session(mask, "mask", session_id)
            mask_content = f"TTS自动播报 {timestamp}：我补充小掌柜周循说旧契夹在账册第七页。"
            before_incoming = speak_call_count(jack)
            submit_action(mask, "mask", "说话", mask_content)
            jack.wait_for_function(
                """
                (content) => {
                  const bodyText = document.body && document.body.innerText || '';
                  return bodyText.includes(content);
                }
                """,
                arg=mask_content,
                timeout=45000,
            )
            wait_for_speak_count(jack, before_incoming + 1, "auto-read incoming", timeout=45000)

            screenshot = OUTPUT_DIR / "jack-tts-enabled.png"
            jack.screenshot(path=str(screenshot), full_page=True)
            tts_calls = collect_tts_calls(jack)
            speak_calls = [call for call in tts_calls if call.get("type") == "speak"]
            summary = {
                "sessionId": session_id,
                "checks": {
                    "manualReadAll": True,
                    "replyAfterOwnAction": True,
                    "autoReadIncoming": True,
                },
                "jackActionContent": jack_content,
                "maskIncomingContent": mask_content,
                "screenshot": str(screenshot),
                "speakCallCount": len(speak_calls),
                "speakCalls": speak_calls,
                "consoleErrors": console_errors,
            }
            summary_file = OUTPUT_DIR / "tts-browser-verification-summary.json"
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
            for name, page in (("jack", jack), ("mask", mask)):
                try:
                    page.screenshot(path=str(OUTPUT_DIR / f"{name}-tts-error.png"), full_page=True)
                except Exception:
                    pass
            log(f"FAIL: {exc}")
            return 1
        finally:
            jack_context.close()
            mask_context.close()
            browser.close()


if __name__ == "__main__":
    raise SystemExit(main())

"""Test quick return-to-room in lobby"""
from playwright.sync_api import sync_playwright
import time, sys

sys.stdout.reconfigure(encoding='utf-8')

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    context = browser.new_context(viewport={"width": 1280, "height": 800})
    page = context.new_page()

    # Login
    page.goto('http://127.0.0.1:7200/auth/login')
    page.wait_for_load_state('domcontentloaded')
    page.locator('input[name="username"]').fill('jack')
    page.locator('input[name="password"]').fill('root')
    page.locator('button[aria-label="login"]').click()
    try:
        page.wait_for_url('**/larp/home', timeout=10000)
    except:
        pass
    time.sleep(3)

    # Go to lobby
    page.goto('http://127.0.0.1:7200/player/lobby')
    page.wait_for_load_state('networkidle', timeout=15000)
    time.sleep(3)

    text = page.inner_text('body')

    checks = {
        'Continue Game button hidden (no active session)': '继续游戏' not in text,
        'Lobby dark bg': 'bg-[#0d0b09]' in page.content(),
        '脚本大厅 title': '剧本大厅' in text,
        'Search filter present': '剧本搜索' in text,
        'Script cards shown': '自动化回归剧本' in text,
        '开始匹配 button': '开始匹配' in text,
        '查看详情 button': '查看详情' in text,
    }
    print("\n=== Quick Return + Lobby Checks ===")
    for name, result in checks.items():
        print(f"  [{'PASS' if result else 'FAIL'}] {name}")

    # Check no console errors
    errors = []
    def on_error(msg):
        if msg.type == "error":
            errors.append(msg.text)
    page.on("console", on_error)

    if errors:
        print(f"\n  Console errors ({len(errors)}):")
        for e in errors[:3]:
            print(f"    {e[:120]}")

    browser.close()

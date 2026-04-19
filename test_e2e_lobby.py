"""Test lobby page renders with new design"""
from playwright.sync_api import sync_playwright
import time, sys

sys.stdout.reconfigure(encoding='utf-8')

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    context = browser.new_context(viewport={"width": 1280, "height": 800})
    page = context.new_page()

    errors = []
    page.on("console", lambda msg: errors.append(msg.text) if msg.type == "error" else None)

    # Login first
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
    time.sleep(5)

    html = page.content()
    text = page.inner_text('body')
    print(f"  URL: {page.url}")
    print(f"  Text length: {len(text)}")
    print(f"  First 400: {text[:400]}")

    checks = {
        'Dark bg': 'bg-[#0d0b09]' in html,
        '剧本大厅 title': '剧本大厅' in html,
        'Player Lobby label': 'Player Lobby' in html,
        '搜索 filter': '剧本搜索' in html,
        '题材 filter': '题材' in html,
        '搜索 button': '搜索' in html,
        '共 X 个剧本': '共' in html and '个剧本' in html,
        '开始匹配': '开始匹配' in html,
        '查看详情': '查看详情' in html,
        'Cards rendered': len(text) > 200,
    }
    print("\n=== Lobby Design Checks ===")
    for name, result in checks.items():
        print(f"  [{'PASS' if result else 'FAIL'}] {name}")

    if errors:
        print(f"\n  Console errors ({len(errors)}):")
        for e in errors[:5]:
            print(f"    {e[:120]}")

    browser.close()

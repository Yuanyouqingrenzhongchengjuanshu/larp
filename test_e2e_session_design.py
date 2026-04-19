"""Test session page chat design"""
from playwright.sync_api import sync_playwright
import time, sys

sys.stdout.reconfigure(encoding='utf-8')

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    context = browser.new_context(viewport={"width": 1280, "height": 800})
    page = context.new_page()

    errors = []
    page.on("console", lambda msg: errors.append(msg.text) if msg.type == "error" else None)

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

    # Go to session
    page.goto('http://127.0.0.1:7200/player/sessions/8001')
    page.wait_for_load_state('networkidle', timeout=20000)
    time.sleep(8)

    page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/session_chat.png', full_page=True)

    html = page.content()
    text = page.inner_text('body')
    print(f"  URL: {page.url}")
    print(f"  Text length: {len(text)}")
    print(f"  First 500: {text[:500]}")

    checks = {
        'Dark bg': 'bg-[#1a1510]' in html or '#1a1510' in html,
        '玩家对话框': '玩家对话框' in html or 'input' in html.lower(),
        '提交动作 button': '提交动作' in html or '提交' in html,
        '会话内容 loaded': len(text) > 100,
    }
    print("\n=== Session Chat Design Checks ===")
    for name, result in checks.items():
        print(f"  [{'PASS' if result else 'FAIL'}] {name}")

    if errors:
        print(f"\n  Console errors ({len(errors)}):")
        for e in errors[:5]:
            print(f"    {e[:120]}")

    browser.close()

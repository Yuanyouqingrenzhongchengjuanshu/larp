"""Test homepage renders with new design - with login"""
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

    # Now go to homepage
    page.goto('http://127.0.0.1:7200/larp/home')
    page.wait_for_load_state('networkidle', timeout=15000)
    time.sleep(3)

    print(f"  URL: {page.url}")
    html = page.content()
    text = page.inner_text('body')
    print(f"  Text length: {len(text)}")
    print(f"  First 300: {text[:300]}")

    checks = {
        'Dark bg theme': 'bg-[#0d0b09]' in html or '#0d0b09' in html,
        'Immersive title': '沉浸式国风剧本杀' in html,
        'Player card': '玩家端' in html,
        'Creator card': '创作端' in html,
        'Admin card': '系统管理' in html,
        'AI Dynamic plot': 'AI 动态剧情' in html,
        'Smart NPC': '智能 NPC' in html,
        'Page loaded': len(text) > 200,
    }
    print("\n=== Homepage Design Checks ===")
    for name, result in checks.items():
        print(f"  [{'PASS' if result else 'FAIL'}] {name}")

    if errors:
        print(f"\n  Console errors ({len(errors)}):")
        for e in errors[:5]:
            print(f"    {e[:120]}")

    browser.close()

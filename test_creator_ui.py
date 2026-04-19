"""Test creator pages UI - check theme, dark mode, and functionality"""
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

    # Navigate to creator scripts page
    page.goto('http://127.0.0.1:7200/creator/scripts')
    page.wait_for_load_state('networkidle', timeout=15000)
    time.sleep(3)

    page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/creator_scripts.png', full_page=True)
    html = page.content()
    text = page.inner_text('body')
    print("\n=== Creator Scripts Page ===")
    print(f"URL: {page.url}")
    print(f"Text length: {len(text)}")
    print(f"Has dark bg: {'#1a1510' in html or '#0d0b09' in html}")
    print(f"Has light bg (white/bright): {'bg-white' in html}")
    print(f"First 500 chars:\n{text[:500]}")

    # Navigate to script create
    page.goto('http://127.0.0.1:7200/creator/scripts/new')
    page.wait_for_load_state('networkidle', timeout=15000)
    time.sleep(3)
    page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/creator_create.png', full_page=True)
    text2 = page.inner_text('body')
    html2 = page.content()
    print("\n=== Creator Create Page ===")
    print(f"Has dark bg: {'#1a1510' in html2 or '#0d0b09' in html2}")
    print(f"Has light bg (white/bright): {'bg-white' in html2}")
    print(f"First 400 chars:\n{text2[:400]}")

    # Try creating a script without filling anything - test validation
    create_btn = page.locator('[data-testid="create-script"]')
    if create_btn.count() > 0:
        create_btn.click()
        time.sleep(2)
        text3 = page.inner_text('body')
        print("\nAfter clicking create (validation):")
        print(f"Has validation errors: {'必填' in text3 or '请填写' in text3}")

    if errors:
        print(f"\nConsole errors ({len(errors)}):")
        for e in errors[:5]:
            print(f"  {e[:120]}")

    browser.close()

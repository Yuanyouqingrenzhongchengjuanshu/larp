"""Verify - login then reload"""
from playwright.sync_api import sync_playwright
import time, sys

sys.stdout.reconfigure(encoding='utf-8')

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    context = browser.new_context(viewport={"width": 1280, "height": 800})
    page = context.new_page()

    errors = []
    page.on("console", lambda msg: errors.append(msg.text) if msg.type == "error" else None)

    # 1. Login
    page.goto('http://127.0.0.1:7200/auth/login')
    page.wait_for_load_state('domcontentloaded')
    page.wait_for_selector('button[aria-label="login"]', timeout=15000)
    page.locator('input[name="username"]').fill('jack')
    page.locator('input[name="password"]').fill('root')
    page.locator('button[aria-label="login"]').click()
    try:
        page.wait_for_url('**/larp/home', timeout=15000)
    except:
        pass
    time.sleep(5)
    print(f"  Login: {page.url}")

    # 2. Now go to script detail - Vite should use fresh module load
    page.goto('http://127.0.0.1:7200/player/scripts/4')
    page.wait_for_load_state('networkidle', timeout=20000)
    time.sleep(8)

    # 3. Check - if still wrong, force reload via JavaScript
    text = page.inner_text('body')
    if 'is not defined' in text or len(text) < 200:
        print("  First load failed, trying page.reload()...")
        page.reload()
        page.wait_for_load_state('networkidle', timeout=20000)
        time.sleep(8)

    page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/verify_detail.png', full_page=True)

    html = page.content()
    text = page.inner_text('body')
    print(f"\n  URL: {page.url}")
    print(f"  Text length: {len(text)}")
    print(f"  First 300: {text[:300]}")

    checks = {
        'New dark bg': 'bg-[#1a1510]' in html,
        'LoL Ready to Play': 'Ready to Play' in html,
        '萌新 option': '萌新' in html,
        '放宽匹配条件': '放宽' in html,
        '开始匹配 button': '开始匹配' in html,
        '剧本数据加载': len(text) > 200,
        'Error in page': 'is not defined' in text,
    }
    print("\n=== Checks ===")
    for name, result in checks.items():
        print(f"  [{'PASS' if result else 'FAIL'}] {name}")

    if errors:
        print(f"\n  Console errors ({len(errors)}):")
        for e in errors[:5]:
            print(f"    {e[:120]}")

    browser.close()

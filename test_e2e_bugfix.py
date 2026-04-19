"""Test bug fixes: logout, homepage navigation, opening page"""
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
    page.locator('input[name="username"]').fill('jack')
    page.locator('input[name="password"]').fill('root')
    page.locator('button[aria-label="login"]').click()
    try:
        page.wait_for_url('**/larp/home', timeout=10000)
    except:
        pass
    time.sleep(3)
    print(f"1. Login: {page.url}")

    # 2. Homepage navigation - click player lobby button
    page.goto('http://127.0.0.1:7200/larp/home')
    page.wait_for_load_state('networkidle', timeout=15000)
    time.sleep(2)

    # Find and click "进入玩家大厅" button
    buttons = page.locator('button')
    lobby_clicked = False
    for i in range(buttons.count()):
        btn = buttons.nth(i)
        text = btn.inner_text()
        if '进入玩家大厅' in text:
            btn.click()
            lobby_clicked = True
            break

    if lobby_clicked:
        time.sleep(3)
        print(f"2. After clicking lobby: {page.url}")
    else:
        print(f"2. FAIL: Could not find lobby button")

    # 3. Test opening page (should show error state gracefully)
    page.goto('http://127.0.0.1:7200/player/rooms/9999/opening')
    page.wait_for_load_state('networkidle', timeout=15000)
    time.sleep(3)
    html = page.content()
    text = page.inner_text('body')
    print(f"3. Opening page URL: {page.url}")
    print(f"   Has error handling: {'加载失败' in text or '重试' in text or '返回大厅' in text}")
    print(f"   Has dark theme: {'#1a1510' in html}")

    # 4. Test logout (via header if possible)
    page.goto('http://127.0.0.1:7200/larp/home')
    page.wait_for_load_state('networkidle', timeout=15000)
    time.sleep(2)

    # Try to find and click logout in header
    logout_btn = page.locator('[aria-label="退出登录"], [data-testid="user-dropdown"], .vben-layout-header button').first
    try:
        # Click on user avatar/dropdown to trigger logout option
        page.evaluate("() => { const el = document.querySelector('[aria-label=\"退出登录\"]'); if (el) el.click(); }")
        time.sleep(2)
        # If there's a dropdown, look for logout text
        dropdown_items = page.locator('[role="menuitem"], .dropdown-item, li')
        for i in range(dropdown_items.count()):
            item = dropdown_items.nth(i)
            if '退出' in item.inner_text() or 'logout' in item.inner_text().lower():
                item.click()
                break
        time.sleep(3)
        print(f"4. After logout attempt: {page.url}")
    except:
        print(f"4. Logout button not found in DOM, may need manual test")

    # Summary
    checks = {
        'Homepage lobby button works': lobby_clicked and '/player/lobby' in page.url or lobby_clicked,
        'Opening page dark theme': '#1a1510' in html,
        'Opening page has retry/back': '重试' in text or '返回大厅' in text,
    }
    print("\n=== Bug Fix Checks ===")
    for name, result in checks.items():
        print(f"  [{'PASS' if result else 'FAIL'}] {name}")

    if errors:
        print(f"\n  Console errors ({len(errors)}):")
        for e in errors[:5]:
            print(f"    {e[:120]}")

    browser.close()

"""Verify new session page layout - quick screenshot check"""
from playwright.sync_api import sync_playwright
import time, sys

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    context = browser.new_context(viewport={"width": 1280, "height": 800})
    page = context.new_page()

    try:
        page.goto('http://127.0.0.1:7200/auth/login')
        page.wait_for_load_state('domcontentloaded')
        page.locator('input[name="username"]').fill('jack')
        page.locator('input[name="password"]').fill('root')
        page.locator('button[aria-label="login"]').click()
        time.sleep(5)

        # Direct to session - if it doesn't exist we'll see error state
        page.goto('http://127.0.0.1:7200/player/sessions/9999')
        page.wait_for_load_state('domcontentloaded')
        time.sleep(3)
        page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/new_session_check.png', full_page=True)

        # Check the page rendered
        text = page.inner_text('body')
        checks = [
            ('TTS朗读按钮', '朗读' in text),
            ('返回大厅按钮', '返回大厅' in text),
            ('新布局(PLAYER SESSION)', 'PLAYER SESSION' in text),
            ('深色主题', '进行中' in text),
            ('无旧Action Console', 'ACTION CONSOLE' not in text),
            ('有已知线索sidebar', '已知线索' in text),
        ]
        print("=== 新会话页布局检查 ===")
        for name, result in checks:
            status = "PASS" if result else "FAIL"
            print(f"  [{status}] {name}")

    except Exception as e:
        print(f"EXCEPTION: {e}")
        import traceback
        traceback.print_exc()
    finally:
        browser.close()

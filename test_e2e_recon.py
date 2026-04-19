from playwright.sync_api import sync_playwright
import json

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    page = browser.new_page()

    # Capture console logs
    logs = []
    page.on("console", lambda msg: logs.append(f"[{msg.type}] {msg.text}"))
    page.on("pageerror", lambda err: logs.append(f"[PAGE_ERROR] {err}"))

    # 1. Navigate to login page
    print("=== Step 1: Navigate to login ===")
    page.goto('http://127.0.0.1:7200')
    page.wait_for_load_state('networkidle')
    page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/01_login.png', full_page=True)
    print(f"Title: {page.title()}")
    print(f"URL: {page.url}")

    # Check for login form elements
    print("\n=== Looking for login form ===")
    # Try common selectors
    inputs = page.locator('input').all()
    for inp in inputs:
        try:
            print(f"  input: type={inp.get_attribute('type')}, placeholder={inp.get_attribute('placeholder')}, name={inp.get_attribute('name')}, id={inp.get_attribute('id')}")
        except:
            pass

    buttons = page.locator('button').all()
    for btn in buttons:
        try:
            print(f"  button: text={btn.text_content()}, type={btn.get_attribute('type')}")
        except:
            pass

    # Try to find form elements
    forms = page.locator('form').all()
    for form in forms:
        print(f"  form: action={form.get_attribute('action')}")

    print(f"\nConsole logs ({len(logs)}):")
    for log in logs[:20]:
        print(f"  {log}")

    browser.close()

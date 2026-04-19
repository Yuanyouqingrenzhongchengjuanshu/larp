"""
沉浸式国风剧本杀平台 - 玩家主链路 E2E 测试
"""
from playwright.sync_api import sync_playwright
import time, threading, queue

RESULTS = []
def log(msg):
    print(f"[{time.strftime('%H:%M:%S')}] {msg}")
    RESULTS.append(msg)

event_q = queue.Queue()

def run_jack():
    with sync_playwright() as p:
        browser = p.chromium.launch(headless=True)
        context = browser.new_context(viewport={"width": 1280, "height": 800})
        page = context.new_page()
        errors = []
        page.on("console", lambda msg: errors.append(msg.text) if msg.type == "error" else None)

        try:
            log("[JACK] 登录")
            page.goto('http://127.0.0.1:7200/auth/login')
            page.wait_for_load_state('networkidle')
            page.locator('input[name="username"]').fill('jack')
            page.locator('input[name="password"]').fill('root')
            page.locator('button[aria-label="login"]').click()
            page.wait_for_url('**/larp/home', timeout=15000)

            # Match -> room
            page.goto('http://127.0.0.1:7200/player/scripts/4')
            page.wait_for_load_state('networkidle')
            page.wait_for_selector('button:has-text("开始匹配")', timeout=10000)
            time.sleep(1)
            page.locator('button:has-text("开始匹配")').click()
            time.sleep(5)

            for i in range(15):
                if page.get_by_role("button", name="进入房间").count() > 0:
                    page.get_by_role("button", name="进入房间").click()
                    break
                time.sleep(2)

            page.wait_for_load_state('networkidle')
            time.sleep(3)
            log(f"[JACK] 开场页: {page.url}")

            # Navigate to session
            page.goto('http://127.0.0.1:7200/player/sessions/8001')
            page.wait_for_load_state('networkidle')
            time.sleep(5)
            log(f"[JACK] 会话页: {page.url}")
            page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/jack_session.png', full_page=True)

            # Print all buttons
            all_btns = []
            for btn in page.locator('button').all():
                try:
                    t = btn.text_content().strip().replace('\n', ' ')
                    if t: all_btns.append(t)
                except: pass
            log(f"[JACK] 按钮列表: {all_btns}")

            # Find and fill textarea
            textarea = page.locator('textarea').first
            if textarea.count() > 0:
                log("[JACK] 找到输入框，填写动作")
                textarea.fill("我举起蜡烛，仔细观察周围的环境。")
                log("[JACK] 已填写动作文本")
                page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/jack_filled.png', full_page=True)

                # Find submit button (contains "提交")
                submit_btns = []
                for btn in page.locator('button').all():
                    try:
                        t = btn.text_content().strip()
                        if t and '提交' in t:
                            submit_btns.append((t, btn))
                    except: pass
                log(f"[JACK] 找到提交按钮: {[t for t, _ in submit_btns]}")

                if submit_btns:
                    t, btn = submit_btns[0]
                    log(f"[JACK] 点击'{t}'")
                    btn.click()
                    time.sleep(15)  # Wait for AI response
                    page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/jack_response.png', full_page=True)
                    log("[JACK] 已提交，等待AI回复...")
                    event_q.put(('jack_sent', True))

                    # Check updated timeline
                    text = page.inner_text('body')
                    if 'NPC' in text or '回复' in text or 'SPEAK' in text:
                        log("[JACK] 检测到NPC回复!")
                        event_q.put(('jack_npc_reply', True))
            else:
                log("[JACK] 没有找到textarea")
                page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/jack_no_input.png', full_page=True)

            if errors:
                for e in errors[:5]: log(f"[JACK] 错误: {e}")
        except Exception as e:
            log(f"[JACK] EXCEPTION: {e}")
            import traceback
            traceback.print_exc()
        finally:
            browser.close()

def run_mask():
    time.sleep(2)
    with sync_playwright() as p:
        browser = p.chromium.launch(headless=True)
        context = browser.new_context(viewport={"width": 1280, "height": 800})
        page = context.new_page()
        errors = []
        page.on("console", lambda msg: errors.append(msg.text) if msg.type == "error" else None)

        try:
            log("[MASK] 登录")
            page.goto('http://127.0.0.1:7200/auth/login')
            page.wait_for_load_state('networkidle')
            page.locator('input[name="username"]').fill('mask')
            page.locator('input[name="password"]').fill('root')
            page.locator('button[aria-label="login"]').click()
            page.wait_for_url('**/larp/home', timeout=15000)

            page.goto('http://127.0.0.1:7200/player/scripts/4')
            page.wait_for_load_state('networkidle')
            page.wait_for_selector('button:has-text("开始匹配")', timeout=10000)
            time.sleep(1)
            page.locator('button:has-text("开始匹配")').click()
            time.sleep(5)

            for i in range(15):
                if page.get_by_role("button", name="进入房间").count() > 0:
                    page.get_by_role("button", name="进入房间").click()
                    break
                time.sleep(2)

            page.wait_for_load_state('networkidle')
            time.sleep(3)
            log(f"[MASK] 开场页: {page.url}")

            page.goto('http://127.0.0.1:7200/player/sessions/8001')
            page.wait_for_load_state('networkidle')
            time.sleep(5)
            log(f"[MASK] 会话页: {page.url}")
            page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/mask_session.png', full_page=True)

            all_btns = []
            for btn in page.locator('button').all():
                try:
                    t = btn.text_content().strip().replace('\n', ' ')
                    if t: all_btns.append(t)
                except: pass
            log(f"[MASK] 按钮列表: {all_btns}")

            textarea = page.locator('textarea').first
            if textarea.count() > 0:
                log("[MASK] 找到输入框，填写动作")
                textarea.fill("我环顾四周，询问NPC这里发生了什么事。")
                log("[MASK] 已填写动作文本")
                page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/mask_filled.png', full_page=True)

                submit_btns = []
                for btn in page.locator('button').all():
                    try:
                        t = btn.text_content().strip()
                        if t and '提交' in t:
                            submit_btns.append((t, btn))
                    except: pass
                log(f"[MASK] 找到提交按钮: {[t for t, _ in submit_btns]}")

                if submit_btns:
                    t, btn = submit_btns[0]
                    log(f"[MASK] 点击'{t}'")
                    btn.click()
                    time.sleep(15)
                    page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/mask_response.png', full_page=True)
                    log("[MASK] 已提交，等待AI回复...")
                    event_q.put(('mask_sent', True))

                    text = page.inner_text('body')
                    if 'NPC' in text or '回复' in text or 'SPEAK' in text:
                        log("[MASK] 检测到NPC回复!")
                        event_q.put(('mask_npc_reply', True))
            else:
                log("[MASK] 没有找到textarea")
                page.screenshot(path='E:/Users/86186/Desktop/grauduation_code/triflow-main/output/mask_no_input.png', full_page=True)

            if errors:
                for e in errors[:5]: log(f"[MASK] 错误: {e}")
        except Exception as e:
            log(f"[MASK] EXCEPTION: {e}")
            import traceback
            traceback.print_exc()
        finally:
            browser.close()

t1 = threading.Thread(target=run_jack)
t2 = threading.Thread(target=run_mask)
log("=== 主链路: 匹配 -> 开场 -> 会话 -> 提交动作 -> AI回复 ===")
t1.start()
t2.start()
t1.join()
t2.join()

events = []
while not event_q.empty():
    events.append(event_q.get_nowait())
log(f"\n=== 最终事件: {events} ===")
log("=== 测试完成 ===")
print("\n".join(RESULTS))

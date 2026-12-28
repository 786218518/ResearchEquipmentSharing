import fs from 'node:fs'
import os from 'node:os'
import net from 'node:net'
import path from 'node:path'
import { spawn } from 'node:child_process'
import assert from 'node:assert/strict'

const BASE_URL = process.env.E2E_BASE_URL || 'http://localhost:5173'
const API_URL = process.env.E2E_API_URL || 'http://127.0.0.1:18080'
const SHOT_DIR = process.env.E2E_SHOT_DIR ? path.resolve(process.env.E2E_SHOT_DIR) : ''

// Safety guard: refuse non-local targets so this test can never mutate a remote/production DB.
function assertLoopback(urlStr, label) {
  const u = new URL(urlStr)
  if (!['127.0.0.1', 'localhost'].includes(u.hostname)) {
    throw new Error(`Refusing to run ${label} against non-local host: ${u.hostname}`)
  }
}
assertLoopback(BASE_URL, 'E2E_BASE_URL')
assertLoopback(API_URL, 'E2E_API_URL')

if (SHOT_DIR) {
  fs.mkdirSync(SHOT_DIR, { recursive: true })
}

async function fetchIsolationMarker(origin, label) {
  let r
  try {
    r = await fetch(`${origin}/api/_test/isolation`, {
      method: 'GET',
      redirect: 'error',
      headers: { Accept: 'application/json' }
    })
  } catch (err) {
    throw new Error(`Isolation check failed for ${label} (${origin}): request error or redirect blocked`)
  }
  if (!r.ok) {
    throw new Error(`Isolation check rejected for ${label} (${origin}): HTTP ${r.status}`)
  }
  let data
  try {
    data = await r.json()
  } catch {
    throw new Error(`Isolation check failed for ${label} (${origin}): invalid JSON response`)
  }
  if (
    !data ||
    data.isolated !== true ||
    data.database !== 'h2-mem' ||
    typeof data.instanceId !== 'string' ||
    data.instanceId.trim().length < 8
  ) {
    throw new Error(`Isolation check rejected for ${label} (${origin}): missing valid H2 memory marker`)
  }
  return data
}

async function verifySameIsolatedBackend() {
  const direct = await fetchIsolationMarker(API_URL, 'API_URL')
  const proxied = await fetchIsolationMarker(BASE_URL, 'BASE_URL /api proxy')
  if (direct.instanceId !== proxied.instanceId) {
    throw new Error(
      `Isolation mismatch: API_URL (${direct.instanceId}) and BASE_URL /api proxy (${proxied.instanceId}) do not point to the same H2 test instance. Aborting before login.`
    )
  }
}

async function getFreePort() {
  return new Promise((resolve, reject) => {
    const srv = net.createServer()
    srv.on('error', reject)
    srv.listen(0, '127.0.0.1', () => {
      const addr = srv.address()
      srv.close(() => resolve(addr.port))
    })
  })
}

function getBeijingTomorrow() {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit'
  }).formatToParts(new Date())
  const m = Object.fromEntries(parts.map((p) => [p.type, p.value]))
  const dt = new Date(Date.UTC(Number(m.year), Number(m.month) - 1, Number(m.day) + 1))
  return `${dt.getUTCFullYear()}-${String(dt.getUTCMonth() + 1).padStart(2, '0')}-${String(dt.getUTCDate()).padStart(2, '0')}`
}

const tomorrow = getBeijingTomorrow()
const runTag = String(Date.now()).slice(-5)
const instName = `联调光谱仪-${runTag}`
const rejectReason = `联调驳回：请补充样品说明-${runTag}`
const ratingComment = `联调评价：测试精准高效-${runTag}`
const newsTitle = `联调公告：共享平台检测通知-${runTag}`
const feedbackText = `联调建议：希望优化导出格式-${runTag}`
const feedbackReply = `联调回复：已收到并记录-${runTag}`

const browserPath = [
  'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
].find((p) => fs.existsSync(p))
if (!browserPath) throw new Error('No Edge or Chrome binary found')

await verifySameIsolatedBackend()

const debugPort = await getFreePort()
const profileDir = fs.mkdtempSync(path.join(os.tmpdir(), 'res-e2e-live-'))
const browser = spawn(
  browserPath,
  [
    '--headless=new',
    '--disable-background-networking',
    '--host-resolver-rules=MAP * ~NOTFOUND, EXCLUDE 127.0.0.1, EXCLUDE localhost',
    '--disable-gpu',
    '--no-first-run',
    '--no-default-browser-check',
    `--user-data-dir=${profileDir}`,
    `--remote-debugging-port=${debugPort}`,
    '--window-size=1440,900',
    'about:blank'
  ],
  { stdio: 'ignore' }
)

async function waitForDebugger() {
  for (let i = 0; i < 40; i++) {
    try {
      const r = await fetch(`http://127.0.0.1:${debugPort}/json/list`)
      if (r.ok) return r.json()
    } catch {}
    await new Promise((r) => setTimeout(r, 200))
  }
  throw new Error('CDP debugger did not start')
}

const errors = []
const steps = []

try {
  const targets = await waitForDebugger()
  const pageTarget = targets.find((t) => t.type === 'page') || targets[0]
  const ws = new WebSocket(pageTarget.webSocketDebuggerUrl)
  await new Promise((resolve, reject) => {
    ws.addEventListener('open', resolve)
    ws.addEventListener('error', reject)
  })

  let id = 1
  const pending = new Map()
  ws.addEventListener('message', (ev) => {
    const msg = JSON.parse(ev.data)
    if (msg.id && pending.has(msg.id)) {
      const { resolve, reject } = pending.get(msg.id)
      pending.delete(msg.id)
      if (msg.error) reject(new Error(msg.error.message))
      else resolve(msg.result)
    } else if (msg.method === 'Runtime.exceptionThrown') {
      const ex = msg.params.exceptionDetails
      errors.push(`Exception: ${ex.exception?.description || ex.text} @ ${ex.url || ''}:${ex.lineNumber ?? ''}`)
    } else if (msg.method === 'Runtime.consoleAPICalled' && msg.params.type === 'error') {
      errors.push(`ConsoleError: ${msg.params.args.map((a) => a.value || a.description).join(' ')}`)
    }
  })

  const send = (method, params = {}) =>
    new Promise((resolve, reject) => {
      const cid = id++
      pending.set(cid, { resolve, reject })
      ws.send(JSON.stringify({ id: cid, method, params }))
    })

  const evalJs = async (expression) => {
    const res = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })
    if (res.exceptionDetails) throw new Error(res.exceptionDetails.exception?.description || res.exceptionDetails.text)
    return res.result.value
  }

  const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

  const shot = async (name) => {
    if (!SHOT_DIR) return
    const res = await send('Page.captureScreenshot', { format: 'png' })
    fs.writeFileSync(path.join(SHOT_DIR, name), Buffer.from(res.data, 'base64'))
  }

  const waitForText = async (text, timeoutMs = 8000) => {
    const start = Date.now()
    while (Date.now() - start < timeoutMs) {
      const ok = await evalJs(`document.body?.innerText.includes(${JSON.stringify(text)}) ?? false`)
      if (ok) return true
      await sleep(150)
    }
    const snapshot = await evalJs(`document.body?.innerText.slice(0, 600) ?? '[document.body not created yet]'`)
    throw new Error(`Timed out waiting for text "${text}". Page snapshot:\n${snapshot}`)
  }

  const waitForBooking = async (label, expression, timeoutMs = 10000) => {
    const deadline = Date.now() + timeoutMs
    while (Date.now() < deadline) {
      const result = await evalJs(expression)
      if (result) return result
      await sleep(100)
    }
    const state = await evalJs(`({
      route: location.pathname + location.search,
      cards: Array.from(document.querySelectorAll('.instrument-card'), card =>
        [card.querySelector('.row-title')?.innerText, card.querySelector('a.btn')?.getAttribute('href')]),
      detail: document.querySelector('.detail-title')?.textContent.trim(),
      date: document.querySelector('#booking-date')?.value,
      enabledSlots: document.querySelectorAll('.booking-pane .slot-btn:enabled').length,
      submit: document.querySelector('.submit-action-btn')?.innerText,
      error: document.querySelector('.alert-error')?.innerText,
      snapshot: document.body?.innerText.slice(0, 500) ?? '[document.body not created yet]'
    })`)
    throw new Error(`Timed out waiting for ${label}: ${JSON.stringify(state)}`)
  }

  // The filter chip can already contain the name while the results are still loading.
  const openBooking = (name, date = null) => waitForBooking(`立即预约 ${name} ${date || 'today'}`, `(() => {
    const card = Array.from(document.querySelectorAll('.instrument-card')).find(el =>
      el.querySelector('.row-title')?.textContent.trim() === ${JSON.stringify(name)})
    const link = card?.querySelector('a.btn[href]')
    if (!link?.offsetHeight || link.textContent.trim() !== '立即预约' ||
        link.origin !== location.origin || link.pathname !== card.querySelector('.row-title').pathname ||
        new URLSearchParams(link.search).get('date') !== ${JSON.stringify(date)}) return false
    link.click()
    return link.pathname
  })()`)

  const bookTomorrow = async (instUrl, purpose) => {
    await waitForText('在线时段预约')
    const start = await waitForBooking(`${instName} ${tomorrow} available slot`, `(() => {
      if (location.pathname !== ${JSON.stringify(instUrl)} ||
          document.querySelector('.detail-title')?.textContent.trim() !== ${JSON.stringify(instName)} ||
          document.querySelector('#booking-date')?.value !== '${tomorrow}') return false
      const slot = document.querySelector('.booking-pane .slot-btn:enabled')
      const time = slot?.querySelector('.slot-time')?.innerText.slice(0, 5)
      if (!time || !slot.offsetHeight || !document.querySelector('#booking-purpose:enabled')) return false
      slot.click()
      return time
    })()`)
    await setInput('#booking-purpose', purpose)
    await waitForBooking(`submit ${tomorrow} ${start}`, `(() => {
      const btn = document.querySelector('.booking-pane button.submit-action-btn:enabled')
      if (!btn?.offsetHeight || btn.textContent.trim() !== ${JSON.stringify('预约 ' + tomorrow + ' ' + start)}) return false
      btn.click()
      return true
    })()`)
    await waitForBooking(`workspace row for ${purpose}`, `location.pathname === '/workspace/user' &&
      Array.from(document.querySelectorAll('tbody tr')).some(row =>
        row.innerText.includes(${JSON.stringify(instName)}) && row.innerText.includes(${JSON.stringify(purpose)}))`)
    return start
  }

  const setInput = async (selector, value) => {
    await evalJs(`(() => {
      const el = document.querySelector(${JSON.stringify(selector)});
      if (!el) throw new Error('Missing selector: ' + ${JSON.stringify(selector)});
      const proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : el.tagName === 'SELECT' ? HTMLSelectElement.prototype : HTMLInputElement.prototype;
      const setter = Object.getOwnPropertyDescriptor(proto, 'value').set;
      setter.call(el, ${JSON.stringify(value)});
      el.dispatchEvent(new Event('input', { bubbles: true }));
      el.dispatchEvent(new Event('change', { bubbles: true }));
    })()`)
  }

  const clickButton = async (label, scope = 'document') => {
    await evalJs(`(() => {
      const root = ${scope === 'document' ? 'document' : `document.querySelector(${JSON.stringify(scope)})`};
      if (!root) throw new Error('Missing scope');
      const btn = Array.from(root.querySelectorAll('button')).find(b => b.textContent.trim().includes(${JSON.stringify(label)}));
      if (!btn) throw new Error('Missing button: ' + ${JSON.stringify(label)});
      btn.click();
    })()`)
  }

  const logout = async () => {
    await evalJs(`(() => {
      const btn = document.querySelector('button[title="退出登录"]');
      if (btn) btn.click();
    })()`)
    await sleep(400)
  }

  const loginAs = async (username, password = 'Demo@12345') => {
    await logout()
    await send('Page.navigate', { url: `${BASE_URL}/login` })
    await waitForText('登录科研设备共享平台')
    await setInput('#auth-username', username)
    await setInput('#auth-password', password)
    await clickButton('立即登录')
    await sleep(900)
  }

  await send('Page.enable')
  await send('Runtime.enable')

  // Run anonymously after the H2 identity check, before the original 16 steps.
  const news = await (await fetch(`${API_URL}/api/news`, { redirect: 'error' })).json()
  assert.ok(news[0]?.title)
  for (const width of [1440, 390]) {
    const mobile = width === 390
    const entry = mobile ? '.mobile-assistant' : '.dock-assistant'
    await send('Emulation.setDeviceMetricsOverride', {
      width, height: mobile ? 844 : 900, deviceScaleFactor: 1, mobile
    })
    await send('Page.navigate', { url: `${BASE_URL}/instruments` })
    await waitForText('场发射扫描电子显微镜')
    const ask = async label => {
      assert.ok(await evalJs(`document.querySelector('${entry}').offsetWidth > 0`))
      await evalJs(`document.querySelector('${entry}').click()`)
      await clickButton(label, 'dialog[open]')
      await waitForText('本地实时查询')
      assert.ok(await evalJs(`(() => {
        const panel = document.querySelector('dialog[open]')
        const box = panel.getBoundingClientRect()
        return box.left >= 0 && box.right <= innerWidth && box.top >= 0 && box.bottom <= innerHeight &&
          [document.documentElement, panel, panel.querySelector('section')].every(el => el.scrollWidth <= el.clientWidth + 1)
      })()`), `Assistant overflow at ${width}: ${label}`)
    }
    const close = async () => {
      await evalJs("document.querySelector('dialog header button').click()")
      await sleep(100) // allow the native dialog close event to clear the previous response
      assert.equal(await evalJs("!!document.querySelector('dialog[open]')"), false)
    }
    await ask('明天北辰校区有哪些显微镜可约？')
    const cards = await evalJs(`Array.from(document.querySelectorAll('dialog article'), card => ({
      path: card.querySelector('a').pathname,
      name: card.querySelector('strong').innerText,
      text: card.innerText,
      starts: Array.from(card.querySelectorAll('.slots a'), a => a.innerText)
    }))`)
    assert.ok(cards.length > 0 && cards.length <= 5)
    for (const card of cards) {
      assert.match(card.name, /显微镜/)
      assert.ok(card.text.includes('北辰校区') && card.text.includes(tomorrow) && card.starts.length > 0)
    }
    await shot(`assistant-${width}-result.png`)
    await evalJs("document.querySelector('dialog .slots a').click()")
    await waitForText(`${tomorrow} 时段安排`)
    assert.equal(await evalJs('location.pathname'), cards[0].path)
    assert.equal(await evalJs("document.querySelector('#booking-date').value"), tomorrow)
    assert.ok(await evalJs("document.querySelector('.booking-pane').offsetHeight > 0"))
    assert.deepEqual(await evalJs("Array.from(document.querySelectorAll('.slot-btn:enabled .slot-time'), el => el.innerText.slice(0, 5))"), cards[0].starts)
    await sleep(600)
    await shot(`assistant-${width}-calendar.png`)
    await ask('这台仪器明天有空吗？')
    assert.deepEqual(await evalJs("Array.from(document.querySelectorAll('dialog article strong'), el => el.innerText)"), [cards[0].name])
    assert.equal(await evalJs("document.querySelector('dialog article a').pathname"), cards[0].path)
    await shot(`assistant-${width}-context.png`)
    await close()
    await ask('最近有哪些公告？')
    assert.ok((await evalJs("document.querySelector('dialog .answer').innerText")).includes(news[0].title))
    assert.equal(await evalJs("document.querySelector('dialog nav a').pathname"), '/news')
    await shot(`assistant-${width}-news.png`)
    await close()
    await ask('如何取消预约？')
    assert.match(await evalJs("document.querySelector('dialog .answer').innerText"), /待审核/)
    await shot(`assistant-${width}-cancel.png`)
    await evalJs(`document.querySelector('dialog a[href="/workspace/user"]').click()`)
    await waitForText('登录科研设备共享平台')
    assert.equal(await evalJs('location.pathname'), '/login')
    assert.equal(await evalJs("new URLSearchParams(location.search).get('redirect')"), '/workspace/user')
    steps.push(`assistant-${width}-calendar-context-news-cancel-login-ok`)
  }

  await send('Emulation.setDeviceMetricsOverride', { width: 1440, height: 900, deviceScaleFactor: 1, mobile: false })

  // 0. Public home screenshot & ECharts tabs check
  await send('Page.navigate', { url: `${BASE_URL}/` })
  await waitForText('场发射扫描电子显微镜')
  await shot('01-home-live.png')
  // Check ECharts tab switching and no exposed backend field names
  for (const tabLabel of ['院级单位预约', '仪器分类分布', '近30日预约趋势']) {
    await evalJs(`Array.from(document.querySelectorAll('.chart-tab')).find(b => b.textContent.includes(${JSON.stringify(tabLabel)}))?.click()`)
    await sleep(300)
    const hasCanvas = await evalJs(`Boolean(document.querySelector('.chart-canvas canvas'))`)
    assert.equal(hasCanvas, true, `Expected ECharts canvas after switching to ${tabLabel}`)
  }
  const leakedField = await evalJs(`document.body.innerText.includes('stats.trend') || document.body.innerText.includes('stats.unitUsage') || document.body.innerText.includes('stats.statusCounts')`)
  assert.equal(leakedField, false, 'Public home must not expose backend field names')
  steps.push('public-home-ok')

  // 1. UNIT creates a new instrument (Chinese category, English imageKey)
  await loginAs('unit')
  await waitForText('单位工作台')
  await clickButton('填报新仪器')
  await sleep(300)
  await evalJs(`(() => {
    const m = document.querySelector('.modal-panel');
    const inputs = m.querySelectorAll('input');
    const set = (el, val) => {
      const proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : el.tagName === 'SELECT' ? HTMLSelectElement.prototype : HTMLInputElement.prototype;
      Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, val);
      el.dispatchEvent(new Event('input', { bubbles: true }));
      el.dispatchEvent(new Event('change', { bubbles: true }));
    };
    set(inputs[0], ${JSON.stringify(instName)});
    set(inputs[1], 'SpecLive-X1');
    set(inputs[2], '联调光学实验室');
    set(inputs[3], '实验楼 Z901');
    const selects = m.querySelectorAll('select');
    set(selects[0], '光谱分析');
    const tas = m.querySelectorAll('textarea');
    set(tas[0], '用于真实前后端联调测试的高灵敏度光谱检测设备。');
    set(tas[1], '光谱范围：200-1100 nm\\n分辨率：0.5 nm');
  })()`)
  await clickButton('提交审核', '.modal-footer')
  await waitForText(instName)
  await shot('02-unit-created.png')
  steps.push('unit-create-instrument-ok')

  // 2. ADMIN approves the new instrument
  await loginAs('admin')
  await waitForText('主管工作台')
  await clickButton('仪器审核')
  await waitForText(instName)
  await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes(${JSON.stringify(instName)}));
    if (!tr) throw new Error('New instrument row not found for admin review');
    Array.from(tr.querySelectorAll('button')).find(b => b.textContent.trim() === '通过').click();
  })()`)
  await sleep(600)
  await shot('03-admin-approved.png')
  steps.push('admin-approve-instrument-ok')

  // 3. USER searches, finds new instrument, selects tomorrow & books slot
  await loginAs('user')
  await waitForText('个人工作台')
  // Verify clicking 立即预约 without date query opens 预约时间 tab directly
  await send('Page.navigate', { url: `${BASE_URL}/instruments` })
  await waitForText('场发射扫描电子显微镜')
  const calendarPath = await openBooking('场发射扫描电子显微镜')
  await waitForBooking('visible booking calendar', `location.pathname === ${JSON.stringify(calendarPath)} &&
    document.querySelector('.booking-pane #booking-date')?.offsetHeight > 0`)
  const bookingTabActive = await evalJs(`Array.from(document.querySelectorAll('.tab-btn')).find(b => b.textContent.includes('预约时间'))?.getAttribute('aria-selected') === 'true'`)
  assert.equal(bookingTabActive, true, 'Expected clicking 立即预约 without date to open 预约时间 tab')
  // Test week calendar next week / last week / today syncs #booking-date & clears selected slot
  const initialDate = await evalJs(`document.querySelector('#booking-date')?.value`)
  await clickButton('下一周')
  await waitForBooking('next week route and calendar', `(() => {
    const date = document.querySelector('#booking-date')?.value
    return date && date !== ${JSON.stringify(initialDate)} && new URLSearchParams(location.search).get('date') === date
  })()`)
  const nextWeekDate = await evalJs(`document.querySelector('#booking-date')?.value`)
  assert.notEqual(nextWeekDate, initialDate, 'Expected 下一周 to update selectedDate')
  assert.ok(await evalJs(`location.search.includes('date=${nextWeekDate}')`), 'Expected route query to sync with next week date')
  await clickButton('今天')
  await waitForBooking('today calendar', `document.querySelector('#booking-date')?.value === ${JSON.stringify(initialDate)}`)
  const backTodayDate = await evalJs(`document.querySelector('#booking-date')?.value`)
  assert.equal(backTodayDate, initialDate, 'Expected 今天 to restore today date')
  steps.push('week-calendar-and-tab-jump-ok')

  await send('Page.navigate', { url: `${BASE_URL}/instruments?q=${encodeURIComponent(instName)}&date=${tomorrow}` })
  const instUrl = await openBooking(instName, tomorrow)
  const firstStart = await bookTomorrow(instUrl, `首次联调预约申请-${runTag}`)
  await waitForText(instName)
  steps.push('user-search-and-book-ok')

  // 4. UNIT rejects booking with reason
  await loginAs('unit')
  await waitForText('单位工作台')
  await clickButton('预约审批')
  await waitForText(instName)
  await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes(${JSON.stringify(instName)}));
    Array.from(tr.querySelectorAll('button')).find(b => b.textContent.trim() === '驳回').click();
  })()`)
  await sleep(250)
  await setInput('#reject-reason', rejectReason)
  await clickButton('确认驳回', '.modal-footer')
  await sleep(600)
  steps.push('unit-reject-booking-ok')

  // 5. USER sees rejection reason & re-books released slot
  await loginAs('user')
  await waitForText(rejectReason)
  await shot('04-user-sees-reject-reason.png')
  await send('Page.navigate', { url: `${BASE_URL}${instUrl}?date=${tomorrow}` })
  const rebookedStart = await bookTomorrow(instUrl, `重新预约申请-${runTag}`)
  assert.equal(rebookedStart, firstStart, 'Expected the rejected slot to be available again')
  await waitForText(`重新预约申请-${runTag}`)
  steps.push('user-sees-reason-and-rebooks-ok')

  // 6. UNIT approves & marks completed
  await loginAs('unit')
  await waitForText('单位工作台')
  await clickButton('预约审批')
  await waitForText(`重新预约申请-${runTag}`)
  await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes(${JSON.stringify(`重新预约申请-${runTag}`)}));
    Array.from(tr.querySelectorAll('button')).find(b => b.textContent.trim() === '通过').click();
  })()`)
  await sleep(600)
  await evalJs(`Array.from(document.querySelectorAll('.filter-pill')).find(b => b.textContent.trim() === '已通过').click()`)
  await waitForText(`重新预约申请-${runTag}`)
  await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes(${JSON.stringify(`重新预约申请-${runTag}`)}));
    Array.from(tr.querySelectorAll('button')).find(b => b.textContent.trim() === '确认完成').click();
  })()`)
  await sleep(600)
  steps.push('unit-approve-and-complete-ok')

  // 7. USER rates completed booking & verifies public review on detail page
  await loginAs('user')
  await waitForText('个人工作台')
  await evalJs(`Array.from(document.querySelectorAll('.filter-pill')).find(b => b.textContent.trim() === '已完成').click()`)
  await waitForText(`重新预约申请-${runTag}`)
  await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes(${JSON.stringify(`重新预约申请-${runTag}`)}));
    Array.from(tr.querySelectorAll('button')).find(b => b.textContent.trim() === '评价服务').click();
  })()`)
  await sleep(250)
  await setInput('#rating-comment', ratingComment)
  await clickButton('提交评价', '.modal-footer')
  await sleep(600)
  await send('Page.navigate', { url: `${BASE_URL}${instUrl}` })
  await waitForText('服务评价')
  await evalJs(`Array.from(document.querySelectorAll('.tab-btn')).find(b => b.textContent.includes('服务评价')).click()`)
  await waitForText(ratingComment)
  await shot('05-public-rating-visible.png')
  steps.push('user-rating-and-public-view-ok')

  // 8. USER submits feedback
  await send('Page.navigate', { url: `${BASE_URL}/workspace/user` })
  await waitForText('意见建议')
  await clickButton('意见建议')
  await sleep(250)
  await setInput('#user-fb', feedbackText)
  await clickButton('提交建议')
  await waitForText(feedbackText)
  steps.push('user-feedback-submit-ok')

  // 9. ADMIN publishes news, replies to feedback, toggles zhangwei enabled state
  await loginAs('admin')
  await waitForText('主管工作台')
  await clickButton('通知公告')
  await sleep(250)
  await setInput('#news-title', newsTitle)
  await setInput('#news-content', '本条公告由真实前后端联调脚本发布。')
  await clickButton('发布公告')
  await waitForText(newsTitle)

  await clickButton('意见处理')
  await waitForText(feedbackText)
  await evalJs(`(() => {
    const card = Array.from(document.querySelectorAll('.feedback-item')).find(el => el.innerText.includes(${JSON.stringify(feedbackText)}));
    Array.from(card.querySelectorAll('button')).find(b => b.textContent.trim() === '回复建议').click();
  })()`)
  await sleep(250)
  await setInput('#reply-text', feedbackReply)
  await clickButton('发送回复', '.modal-footer')
  await waitForText(feedbackReply)

  await clickButton('账号管理')
  await waitForText('zhangwei')
  await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes('zhangwei'));
    Array.from(tr.querySelectorAll('button')).find(b => b.textContent.includes('停用')).click();
  })()`)
  await sleep(600)
  const disabledOk = await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes('zhangwei'));
    return tr.innerText.includes('已停用');
  })()`)
  assert.equal(disabledOk, true, 'Expected zhangwei to show 已停用')
  await shot('06-admin-users-disabled.png')
  steps.push('admin-news-reply-disable-ok')

  // Verify disabled user cannot log in
  await logout()
  await send('Page.navigate', { url: `${BASE_URL}/login` })
  await waitForText('登录科研设备共享平台')
  await setInput('#auth-username', 'zhangwei')
  await setInput('#auth-password', 'Demo@12345')
  await clickButton('立即登录')
  await sleep(700)
  const loginBlocked = await evalJs(`document.querySelector('.alert-error')?.innerText || ''`)
  assert.ok(loginBlocked.length > 0, 'Expected disabled user login to show error message')
  steps.push(`disabled-login-blocked-ok:${loginBlocked.trim()}`)

  // Verify published news appears publicly
  await send('Page.navigate', { url: `${BASE_URL}/news` })
  await waitForText(newsTitle)
  steps.push('public-news-visible-ok')

  // Verify user sees feedback reply
  await loginAs('user')
  await waitForText('个人工作台')
  await clickButton('意见建议')
  await waitForText(feedbackReply)
  steps.push('user-sees-feedback-reply-ok')

  // Re-enable zhangwei cleanly
  await loginAs('admin')
  await waitForText('主管工作台')
  await clickButton('账号管理')
  await waitForText('zhangwei')
  await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes('zhangwei'));
    Array.from(tr.querySelectorAll('button')).find(b => b.textContent.includes('启用')).click();
  })()`)
  await sleep(500)
  steps.push('admin-reenable-zhangwei-ok')

  // Mobile 390x844 header check (both school & platform visible)
  await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 2, mobile: true })
  await send('Page.navigate', { url: `${BASE_URL}/instruments` })
  await sleep(700)
  const mobileHeader = await evalJs(`(() => {
    const s = document.querySelector('.brand-school');
    const p = document.querySelector('.brand-platform');
    return {
      schoolVisible: Boolean(s && s.offsetHeight > 0 && s.textContent.includes('河北工业大学')),
      platformVisible: Boolean(p && p.offsetHeight > 0 && p.textContent.includes('共享平台')),
      overflow: document.documentElement.scrollWidth > document.documentElement.clientWidth + 2
    };
  })()`)
  assert.equal(mobileHeader.schoolVisible, true, 'Mobile header must display 河北工业大学')
  assert.equal(mobileHeader.platformVisible, true, 'Mobile header must display platform name')
  assert.equal(mobileHeader.overflow, false, 'Mobile list must not overflow horizontally')
  steps.push('mobile-header-and-list-ok')

  assert.equal(errors.length, 0, `Runtime errors found: ${errors.join('; ')}`)
  console.log(JSON.stringify({ status: 'PASS', steps, errors }, null, 2))
  ws.close()
} finally {
  browser.kill()
  await new Promise((r) => setTimeout(r, 300))
  try {
    fs.rmSync(profileDir, { recursive: true, force: true })
  } catch {
    // ignore transient Windows lock on exiting browser profile
  }
}

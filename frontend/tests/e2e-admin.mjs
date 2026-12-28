import fs from 'node:fs'
import os from 'node:os'
import net from 'node:net'
import path from 'node:path'
import { spawn } from 'node:child_process'
import assert from 'node:assert/strict'

const BASE_URL = process.env.E2E_BASE_URL || 'http://localhost:5173'
const API_URL = process.env.E2E_API_URL || 'http://127.0.0.1:18080'

function assertLoopback(urlStr, label) {
  const u = new URL(urlStr)
  if (!['127.0.0.1', 'localhost'].includes(u.hostname)) {
    throw new Error(`Refusing to run ${label} against non-local host: ${u.hostname}`)
  }
}
assertLoopback(BASE_URL, 'E2E_BASE_URL')
assertLoopback(API_URL, 'E2E_API_URL')

async function fetchIsolationMarker(origin, label) {
  const r = await fetch(`${origin}/api/_test/isolation`, {
    method: 'GET',
    redirect: 'error',
    headers: { Accept: 'application/json' }
  })
  if (!r.ok) throw new Error(`Isolation check failed for ${label} (${origin}): HTTP ${r.status}`)
  const data = await r.json()
  if (
    !data ||
    data.isolated !== true ||
    data.database !== 'h2-mem' ||
    typeof data.instanceId !== 'string' ||
    data.instanceId.trim().length < 8
  ) {
    throw new Error(`Isolation check rejected for ${label} (${origin}): invalid H2 memory marker`)
  }
  return data
}

async function verifySameIsolatedBackend() {
  const direct = await fetchIsolationMarker(API_URL, 'API_URL')
  const proxied = await fetchIsolationMarker(BASE_URL, 'BASE_URL /api proxy')
  if (direct.instanceId !== proxied.instanceId) {
    throw new Error(`Isolation mismatch: ${direct.instanceId} vs ${proxied.instanceId}`)
  }
  return direct.instanceId
}

async function apiLogin(username, password = 'Demo@12345') {
  const r = await fetch(`${API_URL}/api/auth/login`, {
    method: 'POST',
    redirect: 'error',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password })
  })
  if (!r.ok) throw new Error(`API login failed for ${username}: HTTP ${r.status}`)
  return r.json()
}

async function apiMe(token) {
  return fetch(`${API_URL}/api/auth/me`, {
    method: 'GET',
    redirect: 'error',
    headers: { Authorization: `Bearer ${token}` }
  })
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

const instanceId = await verifySameIsolatedBackend()
const runTag = String(Date.now()).slice(-5)

const browserPath = [
  'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
].find((p) => fs.existsSync(p))
if (!browserPath) throw new Error('No Edge or Chrome binary found')

const debugPort = await getFreePort()
const profileDir = fs.mkdtempSync(path.join(os.tmpdir(), 'res-e2e-admin-'))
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
const checks = []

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
      const text = msg.params.args.map((a) => a.value || a.description).join(' ')
      // Ignore expected 403 error logs generated during disabled-login negative tests if browser emits resource logs
      if (!text.includes('403 (Forbidden)')) {
        errors.push(`ConsoleError: ${text}`)
      }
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

  const waitForText = async (text, timeoutMs = 8000) => {
    const start = Date.now()
    while (Date.now() - start < timeoutMs) {
      const ok = await evalJs(`document.body?.innerText.includes(${JSON.stringify(text)}) ?? false`)
      if (ok) return true
      await sleep(120)
    }
    const snapshot = await evalJs(`document.body?.innerText.slice(0, 500) ?? '[empty]'`)
    throw new Error(`Timed out waiting for text "${text}". Snapshot:\n${snapshot}`)
  }

  const waitForPath = async (expectedPath, timeoutMs = 8000) => {
    const start = Date.now()
    while (Date.now() - start < timeoutMs) {
      const cur = await evalJs('location.pathname')
      if (cur === expectedPath) return true
      await sleep(100)
    }
    const cur = await evalJs('location.pathname + location.search')
    throw new Error(`Timed out waiting for path "${expectedPath}", current="${cur}"`)
  }

  const setInput = async (selector, value) => {
    await evalJs(`(() => {
      const el = document.querySelector(${JSON.stringify(selector)});
      if (!el) throw new Error('Missing selector: ' + ${JSON.stringify(selector)});
      const proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : el.tagName === 'SELECT' ? HTMLSelectElement.prototype : HTMLInputElement.prototype;
      Object.getOwnPropertyDescriptor(proto, 'value').set.call(el, ${JSON.stringify(value)});
      el.dispatchEvent(new Event('input', { bubbles: true }));
      el.dispatchEvent(new Event('change', { bubbles: true }));
    })()`)
  }

  const clickButton = async (label, scope = 'document') => {
    await evalJs(`(() => {
      const root = ${scope === 'document' ? 'document' : `document.querySelector(${JSON.stringify(scope)})`};
      if (!root) throw new Error('Missing scope: ' + ${JSON.stringify(scope)});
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
    await sleep(300)
    await evalJs(`localStorage.clear()`)
  }

  const loginAs = async (username, password = 'Demo@12345') => {
    await logout()
    await send('Page.navigate', { url: `${BASE_URL}/login` })
    await waitForText('登录科研设备共享平台')
    await setInput('#auth-username', username)
    await setInput('#auth-password', password)
    await clickButton('立即登录')
    await sleep(700)
  }

  await send('Page.enable')
  await send('Runtime.enable')

  // 1. Unauthenticated route guards
  await send('Page.navigate', { url: `${BASE_URL}/` })
  await sleep(300)
  await logout()
  for (const guarded of ['/workspace/user', '/workspace/unit', '/workspace/admin']) {
    await send('Page.navigate', { url: `${BASE_URL}${guarded}` })
    await waitForPath('/login')
    const redirectParam = await evalJs(`new URLSearchParams(location.search).get('redirect')`)
    assert.equal(redirectParam, guarded, `Expected redirect param ${guarded} for unauthenticated visit`)
  }
  checks.push('route-guard-unauthenticated-ok')

  // 2. Role route guards for USER, UNIT, ADMIN
  const roleMatrix = [
    { user: 'user', home: '/workspace/user', forbidden: ['/workspace/unit', '/workspace/admin'] },
    { user: 'unit', home: '/workspace/unit', forbidden: ['/workspace/user', '/workspace/admin'] },
    { user: 'admin', home: '/workspace/admin', forbidden: ['/workspace/user', '/workspace/unit'] }
  ]
  for (const entry of roleMatrix) {
    await loginAs(entry.user)
    await waitForPath(entry.home)
    for (const target of entry.forbidden) {
      await send('Page.navigate', { url: `${BASE_URL}${target}` })
      await waitForPath(entry.home)
    }
    checks.push(`route-guard-${entry.user}-ok`)
  }

  // 3. UserWorkspaceView checks (filters, refresh, feedback submit)
  await loginAs('user')
  await waitForPath('/workspace/user')
  await waitForText('个人工作台')
  for (const pill of ['全部', '待审批', '已通过', '已驳回', '已完成', '已取消']) {
    await clickButton(pill, '.status-filters')
    await sleep(120)
    const hasContent = await evalJs(`Boolean(document.querySelector('.data-table') || document.querySelector('.empty-box'))`)
    assert.equal(hasContent, true, `UserWorkspaceView filter "${pill}" should render table or empty state`)
  }
  await clickButton('刷新列表')
  await sleep(300)
  await clickButton('意见建议', '.tabs')
  const fbText = `专项验收建议-${runTag}`
  await setInput('#user-fb', fbText)
  await clickButton('提交建议')
  await waitForText(fbText)
  checks.push('user-workspace-filters-feedback-ok')

  // 4. UnitWorkspaceView checks (refresh, create modal open/close, booking filters & empty state, feedback tab)
  await loginAs('unit')
  await waitForPath('/workspace/unit')
  await waitForText('单位工作台')
  await clickButton('刷新列表')
  await sleep(300)
  await clickButton('填报新仪器')
  await waitForText('填报新仪器')
  await clickButton('取消', '.modal-footer')
  await sleep(150)

  await clickButton('预约审批', '.tabs')
  await sleep(250)
  for (const pill of ['待审批', '已通过', '已完成', '已驳回', '全部']) {
    await clickButton(pill, '.status-filters')
    await sleep(120)
    const hasContent = await evalJs(`Boolean(document.querySelector('.data-table') || document.querySelector('.empty-box'))`)
    assert.equal(hasContent, true, `UnitWorkspaceView booking filter "${pill}" should render table or empty state`)
  }
  // Check reject modal empty reason guard (require at least one PENDING booking in fixture)
  await clickButton('待审批', '.status-filters')
  await sleep(150)
  const hasPendingBooking = await evalJs(`Array.from(document.querySelectorAll('tbody tr button')).some(b => b.textContent.trim() === '驳回')`)
  assert.equal(hasPendingBooking, true, 'Expected at least one PENDING booking to verify unit reject empty-reason guard')
  await evalJs(`Array.from(document.querySelectorAll('tbody tr button')).find(b => b.textContent.trim() === '驳回').click()`)
  await waitForText('驳回预约申请')
  await clickButton('确认驳回', '.modal-footer')
  await waitForText('驳回预约必须填写理由')
  await clickButton('取消', '.modal-footer')
  checks.push('unit-booking-reject-empty-guard-ok')
  await clickButton('意见建议', '.tabs')
  await sleep(200)
  checks.push('unit-workspace-controls-ok')

  // 5. ADMIN stats parity with GET /api/stats and GET /api/bookings
  const adminAuth = await apiLogin('admin')
  const [statsRes, bookingsRes] = await Promise.all([
    fetch(`${API_URL}/api/stats`, { redirect: 'error' }),
    fetch(`${API_URL}/api/bookings`, {
      redirect: 'error',
      headers: { Authorization: `Bearer ${adminAuth.token}` }
    })
  ])
  assert.equal(statsRes.status, 200)
  assert.equal(bookingsRes.status, 200)
  const apiStats = await statsRes.json()
  const apiBookings = await bookingsRes.json()

  await loginAs('admin')
  await waitForPath('/workspace/admin')
  await waitForText('主管工作台')
  await sleep(500)

  const uiKpis = await evalJs(`Array.from(document.querySelectorAll('.kpi-card')).map(c => ({
    label: c.querySelector('.kpi-label')?.textContent.trim(),
    value: Number(c.querySelector('.kpi-value')?.textContent.trim())
  }))`)
  const findKpi = (label) => uiKpis.find((k) => k.label === label)?.value
  assert.equal(findKpi('开放共享仪器'), apiStats.instrumentCount, 'ADMIN KPI 开放共享仪器 mismatch')
  assert.equal(findKpi('入驻管理单位'), apiStats.unitCount, 'ADMIN KPI 入驻管理单位 mismatch')
  assert.equal(findKpi('累计预约申请'), apiStats.bookingCount, 'ADMIN KPI 累计预约申请 mismatch')
  assert.equal(findKpi('已完成测试'), apiStats.completedCount, 'ADMIN KPI 已完成测试 mismatch')

  const uiBars = await evalJs(`Array.from(document.querySelectorAll('.sub-panel')).map(p => ({
    title: p.querySelector('.sub-title')?.textContent.trim(),
    items: Array.from(p.querySelectorAll('.bar-item-head')).map(h => ({
      name: h.querySelector('span')?.textContent.trim(),
      countText: h.querySelector('strong')?.textContent.trim()
    }))
  }))`)
  const catPanel = uiBars.find((p) => p.title === '分类仪器分布')
  const topPanel = uiBars.find((p) => p.title === '热门预约仪器')
  assert.ok(catPanel, 'Missing 分类仪器分布 panel')
  assert.ok(topPanel, 'Missing 热门预约仪器 panel')
  assert.equal(catPanel.items.length, apiStats.categories.length, 'Categories count mismatch')
  for (let i = 0; i < apiStats.categories.length; i++) {
    assert.equal(catPanel.items[i].name, apiStats.categories[i].name)
    assert.equal(catPanel.items[i].countText, `${apiStats.categories[i].count} 台`)
  }
  assert.equal(topPanel.items.length, apiStats.topInstruments.length, 'Top instruments count mismatch')
  for (let i = 0; i < apiStats.topInstruments.length; i++) {
    assert.equal(topPanel.items[i].name, apiStats.topInstruments[i].name)
    assert.equal(topPanel.items[i].countText, `${apiStats.topInstruments[i].count} 次`)
  }

  const uiMiniKpis = await evalJs(`Array.from(document.querySelectorAll('.mini-kpi')).map(m => ({
    label: m.querySelector('span')?.textContent.trim(),
    value: Number(m.querySelector('strong')?.textContent.trim())
  }))`)
  const expectedStatuses = [
    ['待审批', 'PENDING'],
    ['已通过', 'APPROVED'],
    ['已完成', 'COMPLETED'],
    ['已驳回', 'REJECTED'],
    ['已取消', 'CANCELLED']
  ]
  for (const [label, status] of expectedStatuses) {
    const expected = apiBookings.filter((b) => b.status === status).length
    const actual = uiMiniKpis.find((m) => m.label === label)?.value
    assert.equal(actual, expected, `ADMIN mini-KPI ${label} (${status}) mismatch`)
  }
  await clickButton('刷新全平台数据')
  await sleep(400)
  checks.push(`admin-stats-parity-ok(inst=${apiStats.instrumentCount},cat=${apiStats.categories.length},top=${apiStats.topInstruments.length},bookings=${apiBookings.length})`)

  // 6. ADMIN instrument review tab filters & empty reject reason guard
  await clickButton('仪器审核', '.tabs')
  await sleep(250)
  for (const pill of ['待审核', '已通过', '已驳回', '全部']) {
    await clickButton(pill, '.status-filters')
    await sleep(120)
    const hasContent = await evalJs(`Boolean(document.querySelector('.data-table') || document.querySelector('.empty-box'))`)
    assert.equal(hasContent, true, `AdminWorkspaceView review filter "${pill}" should render table or empty state`)
  }
  await clickButton('待审核', '.status-filters')
  await sleep(150)
  const hasPendingInst = await evalJs(`Array.from(document.querySelectorAll('tbody tr button')).some(b => b.textContent.trim() === '驳回')`)
  assert.equal(hasPendingInst, true, 'Expected at least one PENDING instrument to verify admin reject empty-reason guard')
  await evalJs(`Array.from(document.querySelectorAll('tbody tr button')).find(b => b.textContent.trim() === '驳回').click()`)
  await waitForText('驳回仪器审核')
  await clickButton('确认驳回', '.modal-footer')
  await waitForText('驳回审核必须填写理由')
  await clickButton('取消', '.modal-footer')
  checks.push('admin-instrument-reject-empty-guard-ok')

  // 7. ADMIN news tab check
  await clickButton('通知公告', '.tabs')
  await sleep(200)
  const newsCount = await evalJs(`document.querySelectorAll('.news-manage-item').length`)
  assert.ok(newsCount >= 1, 'Expected existing news items on ADMIN news tab')
  checks.push(`admin-news-tab-ok(${newsCount})`)

  // 8. ADMIN feedback reply empty guard & reply
  await clickButton('意见处理', '.tabs')
  await waitForText(fbText)
  await evalJs(`(() => {
    const card = Array.from(document.querySelectorAll('.feedback-item')).find(el => el.innerText.includes(${JSON.stringify(fbText)}));
    Array.from(card.querySelectorAll('button')).find(b => b.textContent.trim() === '回复建议').click();
  })()`)
  await waitForText('回复意见建议')
  await clickButton('发送回复', '.modal-footer')
  await waitForText('请填写回复内容')
  const replyText = `专项验收回复-${runTag}`
  await setInput('#reply-text', replyText)
  await clickButton('发送回复', '.modal-footer')
  await waitForText(replyText)
  checks.push('admin-feedback-reply-guard-ok')

  // 9. ADMIN account management: disable/re-enable BOTH USER (zhangwei) AND UNIT (unit2) + token revocation + login block
  await clickButton('账号管理', '.tabs')
  await waitForText('admin')
  const adminRowCheck = await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.querySelector('td')?.textContent.trim() === 'admin');
    return { found: Boolean(tr), hasButton: Boolean(tr?.querySelector('button')) };
  })()`)
  assert.equal(adminRowCheck.found, true, 'Expected admin account row to exist in account management table')
  assert.equal(adminRowCheck.hasButton, false, 'ADMIN account row must not render a disable button')

  for (const target of [
    { username: 'zhangwei', roleLabel: 'USER', home: '/workspace/user' },
    { username: 'unit2', roleLabel: 'UNIT', home: '/workspace/unit' }
  ]) {
    // Capture an active token before disabling
    const preAuth = await apiLogin(target.username)
    assert.equal((await apiMe(preAuth.token)).status, 200, `Expected pre-disable token valid for ${target.username}`)

    // Disable via ADMIN UI
    await waitForText(target.username)
    await evalJs(`(() => {
      const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.querySelector('td')?.textContent.trim() === ${JSON.stringify(target.username)});
      if (!tr) throw new Error('Account row missing: ' + ${JSON.stringify(target.username)});
      Array.from(tr.querySelectorAll('button')).find(b => b.textContent.includes('停用账号')).click();
    })()`)
    await sleep(500)
    const disabledBadge = await evalJs(`(() => {
      const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.querySelector('td')?.textContent.trim() === ${JSON.stringify(target.username)});
      return tr?.innerText.includes('已停用') ?? false;
    })()`)
    assert.equal(disabledBadge, true, `Expected ${target.username} badge 已停用`)

    // Old token must be immediately invalidated (401)
    assert.equal((await apiMe(preAuth.token)).status, 401, `Expected old token 401 after disabling ${target.username}`)

    // Direct API re-login must return HTTP 403
    const blockedLoginRes = await fetch(`${API_URL}/api/auth/login`, {
      method: 'POST',
      redirect: 'error',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: target.username, password: 'Demo@12345' })
    })
    assert.equal(blockedLoginRes.status, 403, `Expected HTTP 403 when disabled ${target.username} attempts API login`)

    // Login via UI must be rejected with disabled error message
    await logout()
    await send('Page.navigate', { url: `${BASE_URL}/login` })
    await waitForText('登录科研设备共享平台')
    await setInput('#auth-username', target.username)
    await setInput('#auth-password', 'Demo@12345')
    await clickButton('立即登录')
    await sleep(600)
    const errText = await evalJs(`document.querySelector('.alert-error')?.innerText.trim() || ''`)
    assert.ok(errText.length > 0 && errText.includes('禁用'), `Expected disabled error for ${target.username}, got: ${errText}`)

    // Re-enable via ADMIN UI
    await loginAs('admin')
    await waitForPath('/workspace/admin')
    await clickButton('账号管理', '.tabs')
    await waitForText(target.username)
    await evalJs(`(() => {
      const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.querySelector('td')?.textContent.trim() === ${JSON.stringify(target.username)});
      Array.from(tr.querySelectorAll('button')).find(b => b.textContent.includes('启用账号')).click();
    })()`)
    await sleep(500)
    const enabledBadge = await evalJs(`(() => {
      const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.querySelector('td')?.textContent.trim() === ${JSON.stringify(target.username)});
      return tr?.innerText.includes('已启用') ?? false;
    })()`)
    assert.equal(enabledBadge, true, `Expected ${target.username} badge 已启用 after restore`)

    // Login via UI succeeds again and lands on proper role home
    await loginAs(target.username)
    await waitForPath(target.home)

    // Go back to admin users tab for next iteration
    await loginAs('admin')
    await waitForPath('/workspace/admin')
    await clickButton('账号管理', '.tabs')
    checks.push(`account-disable-revoke-403-restore-${target.username}(${target.roleLabel})-ok`)
  }

  assert.equal(errors.length, 0, `Runtime errors found: ${errors.join('; ')}`)
  console.log(JSON.stringify({ status: 'PASS', instanceId, checks, errors }, null, 2))
  ws.close()
} finally {
  browser.kill()
  await new Promise((r) => setTimeout(r, 300))
  try {
    fs.rmSync(profileDir, { recursive: true, force: true })
  } catch {
    // ignore transient Windows file lock on exiting browser profile
  }
}

import http from 'node:http'
import os from 'node:os'
import net from 'node:net'
import fs from 'node:fs'
import path from 'node:path'
import { spawn } from 'node:child_process'
import assert from 'node:assert/strict'

const DIST_DIR = path.resolve(process.argv[2] || 'dist')

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.png': 'image/png',
  '.svg': 'image/svg+xml',
  '.json': 'application/json; charset=utf-8'
}

const seedInstruments = [
  {
    id: 1,
    name: '场发射扫描电子显微镜',
    model: 'GeminiSEM 500',
    category: '显微成像',
    unitId: 1,
    unitName: '分析测试中心',
    lab: '微纳表征实验室',
    campus: '北辰校区',
    location: '实验楼 A302',
    description: '用于金属、陶瓷、半导体及高分子材料的表面微观形貌高分辨观察与元素能谱微区分析。',
    specs: '加速电压 0.02-30 kV；二次电子分辨率 0.5 nm @15 kV',
    imageKey: 'microscope',
    status: 'AVAILABLE',
    reviewStatus: 'APPROVED',
    reason: null,
    openStart: '09:00',
    openEnd: '17:00',
    rating: 4.5,
    reviewCount: 2,
    bookingCount: 3
  },
  {
    id: 5,
    name: '共聚焦显微拉曼光谱仪',
    model: 'LabRAM HR Evolution',
    category: '光谱分析',
    unitId: 1,
    unitName: '分析测试中心',
    lab: '光学分析实验室',
    campus: '红桥校区',
    location: '理学楼 D301',
    description: '可对二维材料、碳材料、催化剂与药物晶型进行无损拉曼成像及应力分析。',
    specs: '激光波长 532/633/785 nm；光谱分辨率 0.35 cm-1',
    imageKey: 'spectroscopy',
    status: 'AVAILABLE',
    reviewStatus: 'APPROVED',
    reason: null,
    openStart: '09:00',
    openEnd: '17:00',
    rating: 0,
    reviewCount: 0,
    bookingCount: 0
  }
]

const todayParts = new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Shanghai',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit'
}).formatToParts(new Date())
const tm = Object.fromEntries(todayParts.map((p) => [p.type, p.value]))
const today = `${tm.year}-${tm.month}-${tm.day}`

function addDays(dateStr, days) {
  const [y, m, d] = dateStr.split('-').map(Number)
  const dt = new Date(Date.UTC(y, m - 1, d + days))
  return `${dt.getUTCFullYear()}-${String(dt.getUTCMonth() + 1).padStart(2, '0')}-${String(dt.getUTCDate()).padStart(2, '0')}`
}

const dayPlus2 = addDays(today, 2)
const dayPlus3 = addDays(today, 3)

const recorded = {
  questions: [],
  categoryQueries: [],
  slotQueries: [],
  pageQueries: [],
  managePageQueries: [],
  fullListCalls: [],
  createdBodies: [],
  updatedBodies: []
}

const adminUser = {
  id: 3,
  username: 'admin',
  name: '李主管',
  role: 'ADMIN',
  unitId: null,
  unitName: null,
  enabled: true
}

// Generate 533 extra approved items (total 535 public approved) + 11 pending items for unitId=2
const bulkInstruments = [
  ...Array.from({ length: 533 }, (_, i) => ({
    id: 100 + i,
    name: `批量表征设备-${String(i + 1).padStart(3, '0')}`,
    model: `Bulk-${i + 1}`,
    category: '材料表征',
    unitId: 2,
    unitName: '材料与器件实验中心',
    lab: '表征实验室',
    campus: '北辰校区',
    location: '实验楼 C101',
    description: '用于分页性能与边界测试的演示设备。',
    specs: '分辨率：1.0 nm',
    imageKey: 'materials',
    status: 'AVAILABLE',
    reviewStatus: 'APPROVED',
    reason: null,
    openStart: '09:00',
    openEnd: '17:00',
    rating: i < 4 ? 4.9 - i * 0.1 : 0,
    reviewCount: i < 4 ? 5 - i : 0,
    bookingCount: i === 0 ? 50 : (i % 7)
  })),
  ...Array.from({ length: 11 }, (_, i) => ({
    id: 700 + i,
    name: `待审设备-${String(i + 1).padStart(2, '0')}`,
    model: `Pend-${i + 1}`,
    category: '材料表征',
    unitId: 2,
    unitName: '材料与器件实验中心',
    lab: '表征实验室',
    campus: '北辰校区',
    location: '实验楼 C202',
    description: '用于管理分页与审核边界测试的待审设备。',
    specs: '分辨率：2.0 nm',
    imageKey: 'materials',
    status: 'AVAILABLE',
    reviewStatus: 'PENDING',
    reason: null,
    openStart: '09:00',
    openEnd: '17:00',
    rating: 0,
    reviewCount: 0,
    bookingCount: 0
  }))
]

const allInstruments = [...seedInstruments, ...bulkInstruments]

function parsePageParams(sp) {
  const rawPage = sp.get('page')
  const rawSize = sp.get('size')
  const page = rawPage === null ? 1 : Number(rawPage)
  const size = rawSize === null ? 10 : Number(rawSize)
  if (!Number.isInteger(page) || page < 1 || !Number.isInteger(size) || size < 1 || size > 100) {
    return null
  }
  return { page, size }
}

function paginate(list, page, size) {
  const total = list.length
  const totalPages = total === 0 ? 0 : Math.ceil(total / size)
  const start = (page - 1) * size
  const items = start >= total ? [] : list.slice(start, start + size)
  return { items, page, size, total, totalPages }
}

const unitUser = {
  id: 2,
  username: 'unit',
  name: '王明远',
  role: 'UNIT',
  unitId: 1,
  unitName: '分析测试中心',
  enabled: true
}

function readJsonBody(req) {
  return new Promise((resolve) => {
    let raw = ''
    req.on('data', (chunk) => { raw += chunk })
    req.on('end', () => {
      try { resolve(raw ? JSON.parse(raw) : null) } catch { resolve(null) }
    })
  })
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://127.0.0.1')
  const pathname = url.pathname

  if (pathname.startsWith('/api/')) {
    res.setHeader('Content-Type', 'application/json; charset=utf-8')
    if (pathname === '/api/assistant/status' && req.method === 'GET') {
      return res.end(JSON.stringify({ enabled: true, model: 'gpt-6.1-sol' }))
    }
    if (pathname === '/api/assistant/ask' && req.method === 'POST') {
      const body = await readJsonBody(req)
      const retry = recorded.questions.at(-1)?.body.question === body.question
      recorded.questions.push({ body, privateData: req.headers.authorization || req.headers.cookie || req.headers.referer })
      if (body.question === '机器用完了去哪儿打分？') {
        return res.end(JSON.stringify({ answer: '在个人工作台评价已完成的预约。', mode: 'ai',
          aiModel: 'gpt-6.1-sol', instruments: [], links: [] }))
      }
      if (body.question === '超时测试' && !retry) return // 等待前端主动中断
      if (body.question === '重试测试' && !retry) {
        res.statusCode = 503
        return res.end(JSON.stringify({ message: '服务暂时不可用' }))
      }
      const { id, name, model, campus, location, status } = seedInstruments[0]
      return res.end(JSON.stringify({
        answer: retry ? '<b>测试</b>' : '北辰校区有 1 台显微镜符合条件。',
        mode: retry ? 'fallback' : 'local',
        aiModel: 'gpt-6.1-sol',
        instruments: [{ id, name, model, campus, location, status, date: addDays(today, 1), availableStarts: ['11:00'] }],
        links: [{ label: '预约指南', path: '/guide' }, { label: '危险链接', path: '//invalid.test' }]
      }))
    }
    if (pathname === '/api/stats') {
      return res.end(JSON.stringify({
        instrumentCount: seedInstruments.length,
        unitCount: 3,
        bookingCount: 11,
        completedCount: 5,
        categories: [
          { name: '显微成像', count: 1 },
          { name: '光谱分析', count: 1 }
        ],
        topInstruments: [{ id: 1, name: '场发射扫描电子显微镜', count: 3 }]
      }))
    }
    if (pathname === '/api/units') {
      return res.end(JSON.stringify([{ id: 1, name: '分析测试中心' }, { id: 2, name: '材料与器件实验中心' }]))
    }
    if (pathname === '/api/news') {
      return res.end(JSON.stringify([
        { id: 1, title: '开放预约通知', content: '欢迎校内课题组预约使用。', createdAt: `${today}T09:00:00+08:00` }
      ]))
    }
    if (pathname === '/api/auth/me') {
      if (req.headers.authorization === 'Bearer unit-token') {
        return res.end(JSON.stringify(unitUser))
      }
      if (req.headers.authorization === 'Bearer admin-token') {
        return res.end(JSON.stringify(adminUser))
      }
      res.statusCode = 401
      return res.end(JSON.stringify({ message: '未登录' }))
    }
    if (pathname === '/api/users') {
      return res.end(JSON.stringify([unitUser, adminUser]))
    }
    if (pathname === '/api/feedback') {
      return res.end(JSON.stringify([]))
    }
    if (pathname === '/api/bookings') {
      return res.end(JSON.stringify([]))
    }
    if (pathname === '/api/manage/instruments/page' && req.method === 'GET') {
      const pp = parsePageParams(url.searchParams)
      if (!pp) {
        res.statusCode = 400
        return res.end(JSON.stringify({ message: '分页参数无效' }))
      }
      const reviewStatus = url.searchParams.get('reviewStatus') || ''
      if (reviewStatus && !['PENDING', 'APPROVED', 'REJECTED'].includes(reviewStatus)) {
        res.statusCode = 400
        return res.end(JSON.stringify({ message: '审核状态无效' }))
      }
      const isAdmin = req.headers.authorization === 'Bearer admin-token'
      const scoped = isAdmin ? allInstruments : allInstruments.filter((i) => i.unitId === 1)
      const pendingCount = scoped.filter((i) => i.reviewStatus === 'PENDING').length
      const approvedCount = scoped.filter((i) => i.reviewStatus === 'APPROVED').length
      const filtered = scoped
        .filter((i) => !reviewStatus || i.reviewStatus === reviewStatus)
        .sort((a, b) => b.id - a.id)
      recorded.managePageQueries.push({ role: isAdmin ? 'ADMIN' : 'UNIT', reviewStatus, ...pp })
      return res.end(JSON.stringify({ ...paginate(filtered, pp.page, pp.size), pendingCount, approvedCount }))
    }
    if (pathname === '/api/manage/instruments') {
      recorded.fullListCalls.push('/api/manage/instruments')
      return res.end(JSON.stringify(seedInstruments))
    }
    const reviewMatch = pathname.match(/^\/api\/instruments\/(\d+)\/review$/)
    if (reviewMatch && req.method === 'POST') {
      const body = await readJsonBody(req)
      const target = allInstruments.find((i) => i.id === Number(reviewMatch[1]))
      if (target) {
        target.reviewStatus = body?.approved ? 'APPROVED' : 'REJECTED'
        target.reason = body?.approved ? null : (body?.reason || '')
      }
      return res.end(JSON.stringify(target || {}))
    }
    if (pathname === '/api/instruments' && req.method === 'POST') {
      const body = await readJsonBody(req)
      recorded.createdBodies.push(body)
      res.statusCode = 201
      return res.end(JSON.stringify({ ...body, id: 99, unitId: 1, unitName: '分析测试中心', reviewStatus: 'PENDING', rating: 0, reviewCount: 0, bookingCount: 0 }))
    }
    if (pathname === '/api/instruments/page' && req.method === 'GET') {
      const pp = parsePageParams(url.searchParams)
      const sort = url.searchParams.get('sort') || 'popular'
      if (!pp || !['popular', 'latest', 'rating'].includes(sort)) {
        res.statusCode = 400
        return res.end(JSON.stringify({ message: '参数无效' }))
      }
      const cat = url.searchParams.get('category') || ''
      const q = (url.searchParams.get('q') || '').toLowerCase()
      if (cat) recorded.categoryQueries.push(cat)
      recorded.pageQueries.push({ cat, q, sort, ...pp })
      const list = allInstruments.filter(
        (i) =>
          i.reviewStatus === 'APPROVED' &&
          (!cat || i.category === cat) &&
          (!q || i.name.toLowerCase().includes(q) || i.model.toLowerCase().includes(q))
      )
      if (sort === 'latest') {
        list.sort((a, b) => b.id - a.id)
      } else if (sort === 'rating') {
        list.sort((a, b) => {
          const ra = a.reviewCount > 0 ? Number(Number(a.rating).toFixed(1)) : 0
          const rb = b.reviewCount > 0 ? Number(Number(b.rating).toFixed(1)) : 0
          return rb - ra || (b.reviewCount || 0) - (a.reviewCount || 0) || a.id - b.id
        })
      } else {
        list.sort((a, b) => (b.bookingCount || 0) - (a.bookingCount || 0) || a.id - b.id)
      }
      return res.end(JSON.stringify(paginate(list, pp.page, pp.size)))
    }
    if (pathname === '/api/instruments' && req.method === 'GET') {
      recorded.fullListCalls.push('/api/instruments')
      const cat = url.searchParams.get('category') || ''
      const q = (url.searchParams.get('q') || '').toLowerCase()
      if (cat) recorded.categoryQueries.push(cat)
      const list = seedInstruments.filter(
        (i) => (!cat || i.category === cat) && (!q || i.name.toLowerCase().includes(q) || i.model.toLowerCase().includes(q))
      )
      return res.end(JSON.stringify(list))
    }
    const instMatch = pathname.match(/^\/api\/instruments\/(\d+)$/)
    if (instMatch && req.method === 'GET') {
      const item = seedInstruments.find((i) => i.id === Number(instMatch[1]))
      return res.end(JSON.stringify(item || seedInstruments[0]))
    }
    if (instMatch && req.method === 'PUT') {
      const body = await readJsonBody(req)
      recorded.updatedBodies.push(body)
      return res.end(JSON.stringify({ ...body, id: Number(instMatch[1]), unitId: 1, unitName: '分析测试中心', reviewStatus: 'PENDING', rating: 0, reviewCount: 0, bookingCount: 0 }))
    }
    const slotMatch = pathname.match(/^\/api\/instruments\/(\d+)\/slots$/)
    if (slotMatch) {
      const date = url.searchParams.get('date') || today
      recorded.slotQueries.push(date)
      const delay = date === dayPlus2 ? 700 : 80
      const payload = date === dayPlus2
        ? [{ start: '09:00', end: '10:00', available: true }]
        : date === dayPlus3
          ? [{ start: '15:00', end: '16:00', available: true }]
          : [{ start: '11:00', end: '12:00', available: true }]
      setTimeout(() => {
        res.end(JSON.stringify(payload))
      }, delay)
      return
    }
    const ratingMatch = pathname.match(/^\/api\/instruments\/(\d+)\/ratings$/)
    if (ratingMatch) {
      return res.end(JSON.stringify([]))
    }
    res.statusCode = 404
    return res.end(JSON.stringify({ message: '未模拟接口' }))
  }

  let filePath = path.join(DIST_DIR, pathname === '/' ? 'index.html' : pathname)
  if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
    filePath = path.join(DIST_DIR, 'index.html')
  }
  const ext = path.extname(filePath).toLowerCase()
  res.setHeader('Content-Type', MIME[ext] || 'application/octet-stream')
  fs.createReadStream(filePath).pipe(res)
})

await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve))
const port = server.address().port
const baseUrl = `http://127.0.0.1:${port}`

const browserPath = [
  'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe'
].find((p) => fs.existsSync(p))
if (!browserPath) throw new Error('No Edge or Chrome binary found')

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

const debugPort = await getFreePort()
const profileDir = fs.mkdtempSync(path.join(os.tmpdir(), 'res-e2e-smoke-'))
const browser = spawn(
  browserPath,
  [
    '--headless=new',
    '--disable-background-networking',
    '--host-resolver-rules=MAP * ~NOTFOUND, EXCLUDE 127.0.0.1',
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
      errors.push(`Exception: ${msg.params.exceptionDetails.text}`)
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
    if (res.exceptionDetails) throw new Error(res.exceptionDetails.text)
    return res.result.value
  }

  await send('Page.enable')
  await send('Runtime.enable')

  // 1. Chinese category filtering & date handoff from list -> detail -> login redirect
  await send('Page.navigate', { url: `${baseUrl}/instruments?category=${encodeURIComponent('光谱分析')}&date=${dayPlus2}` })
  await new Promise((r) => setTimeout(r, 800))
  const listCheck = await evalJs(`({
    cards: document.querySelectorAll('.instrument-card').length,
    href: document.querySelector('.instrument-card a.btn')?.getAttribute('href'),
    brokenImgs: Array.from(document.querySelectorAll('img')).filter(i => !i.complete || i.naturalWidth === 0).length
  })`)
  assert.equal(listCheck.cards, 1)
  assert.equal(listCheck.brokenImgs, 0)
  assert.ok(recorded.categoryQueries.includes('光谱分析'), 'Expected Chinese category query 光谱分析')
  assert.ok(listCheck.href.includes(`date=${dayPlus2}`), `Expected card link to carry date=${dayPlus2}, got ${listCheck.href}`)

  // 2. Detail page loads date from query, login redirect preserves date, rapid switch prevents stale overwrite
  await send('Page.navigate', { url: `${baseUrl}${listCheck.href}` })
  await new Promise((r) => setTimeout(r, 1000))
  const detailCheck = await evalJs(`({
    dateVal: document.querySelector('#booking-date')?.value,
    loginHref: Array.from(document.querySelectorAll('a')).find(a => a.textContent.includes('登录普通用户账号后预约'))?.getAttribute('href')
  })`)
  assert.equal(detailCheck.dateVal, dayPlus2)
  assert.ok(detailCheck.loginHref.includes(`date%3D${dayPlus2}`) || detailCheck.loginHref.includes(`date=${dayPlus2}`), `Expected login redirect to preserve date, got ${detailCheck.loginHref}`)

  // Trigger rapid switch: dayPlus2 (700ms slow) then dayPlus3 (80ms fast)
  await evalJs(`(() => {
    const input = document.querySelector('#booking-date');
    input.value = '${dayPlus2}'; input.dispatchEvent(new Event('input')); input.dispatchEvent(new Event('change'));
    setTimeout(() => {
      input.value = '${dayPlus3}'; input.dispatchEvent(new Event('input')); input.dispatchEvent(new Event('change'));
    }, 60);
  })()`)
  await new Promise((r) => setTimeout(r, 1100))
  const slotText = await evalJs(`document.querySelector('.slot-grid')?.innerText || ''`)
  assert.ok(slotText.includes('15:00–16:00'), `Expected fast newer date slot 15:00–16:00 to win race, got "${slotText}"`)

  const screenshots = fs.mkdtempSync(path.join(os.tmpdir(), 'res-assistant-'))
  const waitUntil = async (expression, attempts = 80) => {
    for (let i = 0; i < attempts; i++) {
      await new Promise(resolve => setTimeout(resolve, 100))
      if (await evalJs(expression)) return
    }
    assert.fail(expression)
  }
  for (const width of [1440, 390]) {
    const mobile = width === 390
    const entry = mobile ? '.mobile-assistant' : '.dock-assistant'
    const capture = async step => {
      const { data } = await send('Page.captureScreenshot', { format: 'png' })
      fs.writeFileSync(path.join(screenshots, width + '-' + step + '.png'), Buffer.from(data, 'base64'))
    }
    await send('Emulation.setDeviceMetricsOverride', { width, height: mobile ? 844 : 900, deviceScaleFactor: 1, mobile })
    await send('Page.navigate', { url: baseUrl + '/instruments' })
    await waitUntil("location.pathname === '/instruments' && document.querySelector('.instrument-card')")
    const open = "document.querySelector('" + entry + "').click()"
    assert.ok(await evalJs("document.querySelector('" + entry + "').offsetWidth > 0"))
    await capture('entry')
    await evalJs(open)
    await waitUntil("document.querySelector('dialog[open] .ai-example')")
    assert.ok(await evalJs("document.querySelector('.ai-example').getBoundingClientRect().bottom <= document.querySelector('dialog input').getBoundingClientRect().top"))
    await capture('questions')
    await evalJs("document.querySelector('.ai-example').click()")
    await waitUntil("document.querySelector('dialog .source')?.innerText.includes('AI 辅助回答 · gpt-6.1-sol')")
    assert.deepEqual(recorded.questions.at(-1).body, { question: '机器用完了去哪儿打分？' })
    await capture('ai')
    await evalJs("document.querySelector('dialog .again').click()")
    await evalJs("document.querySelector('.example').click()")
    await waitUntil("document.querySelector('dialog .slots a')")
    assert.equal(await evalJs("document.querySelector('dialog .source').innerText.trim()"), '本地实时查询')
    assert.deepEqual(recorded.questions.at(-1).body, { question: '明天北辰校区有哪些显微镜可约？' })
    assert.equal(await evalJs("document.querySelector('dialog nav').innerText"), '预约指南')
    assert.ok(await evalJs("document.querySelector('dialog').getBoundingClientRect().right <= innerWidth"))
    await capture('result')
    await evalJs("document.querySelector('dialog .slots a').click()")
    await waitUntil("location.pathname === '/instruments/1' && document.querySelector('.booking-pane')?.offsetHeight > 0")
    assert.equal(await evalJs("document.querySelector('#booking-date').value"), addDays(today, 1))
    await evalJs(open)
    const question = mobile ? '重试测试' : '超时测试'
    await evalJs(`const field = document.querySelector('dialog input'); field.value = ' ${question} '; field.dispatchEvent(new Event('input'))`)
    await evalJs("document.querySelector('dialog form button').click()")
    await waitUntil("document.querySelector('dialog .retry')", 200)
    assert.match(await evalJs("document.querySelector('dialog [role=alert]').innerText"), mobile ? /服务暂时不可用/ : /查询超时/)
    await capture('error')
    await evalJs("document.querySelector('dialog .retry').click()")
    await waitUntil("document.querySelector('dialog .source')?.innerText.includes('AI 未能判断 · 本地提示')")
    assert.equal(await evalJs("document.querySelector('dialog .source').innerText.includes('gpt-6.1-sol')"), false)
    assert.equal(await evalJs("document.querySelector('dialog .answer').innerText"), '<b>测试</b>')
    assert.deepEqual(recorded.questions.at(-1).body, { question, instrumentId: 1 })
    assert.ok(recorded.questions.every(q => !q.privateData))
    await evalJs("document.querySelector('dialog header button').click()")
    await waitUntil("!document.querySelector('dialog[open]')")
  }
  await send('Emulation.clearDeviceMetricsOverride')
  console.log('Assistant screenshots', screenshots)

  // 3. Unit workspace edit echoes Chinese category and saves Chinese category + English imageKey
  await send('Page.navigate', { url: `${baseUrl}/login` })
  await new Promise((r) => setTimeout(r, 400))
  await evalJs(`localStorage.setItem('res_portal_token', 'unit-token')`)
  await send('Page.navigate', { url: `${baseUrl}/workspace/unit` })
  await new Promise((r) => setTimeout(r, 800))
  await evalJs(`(() => {
    const tr = Array.from(document.querySelectorAll('tbody tr')).find(r => r.innerText.includes('场发射扫描电子显微镜'));
    Array.from(tr.querySelectorAll('button')).find(b => b.textContent.trim() === '编辑').click();
  })()`)
  await new Promise((r) => setTimeout(r, 300))
  const editEcho = await evalJs(`(() => {
    const selects = Array.from(document.querySelectorAll('.modal-panel select'));
    return { category: selects[0]?.value, imageKey: selects[1]?.value };
  })()`)
  assert.equal(editEcho.category, '显微成像')
  assert.equal(editEcho.imageKey, 'microscope')
  await evalJs(`Array.from(document.querySelectorAll('.modal-footer button')).find(b => b.textContent.includes('保存')).click()`)
  await new Promise((r) => setTimeout(r, 600))
  assert.equal(recorded.updatedBodies.length, 1)
  assert.equal(recorded.updatedBodies[0].category, '显微成像')
  assert.equal(recorded.updatedBodies[0].imageKey, 'microscope')

  // 3b. Pagination E2E: invalid huge page/size fallback, unsubmitted search input isolation, 535 items -> 54 pages, ellipsis, last page, size switch, sort/filter reset, detail back, admin pendingCount & clamp
  const beforeHugeLen = recorded.pageQueries.length
  await send('Page.navigate', { url: `${baseUrl}/instruments?page=2147483648&size=20xyz` })
  await waitUntil(`document.querySelector('.pagination-bar')?.innerText.includes('共 535 条') && document.querySelector('.pagination-bar')?.innerText.includes('第 1 / 54 页') && document.querySelectorAll('.instrument-card').length === 10`)
  const hugeReqs = recorded.pageQueries.slice(beforeHugeLen)
  assert.ok(hugeReqs.length >= 1 && hugeReqs.every((q) => q.page === 1 && q.size === 10), `Expected huge page/size to normalize to page=1 size=10, got ${JSON.stringify(hugeReqs)}`)

  // Typing in search box without submitting must NOT leak into pagination page 2
  const beforeDraftLen = recorded.pageQueries.length
  await evalJs(`(() => { const inp = document.querySelector('.search-input'); inp.value = '拉曼'; inp.dispatchEvent(new Event('input', { bubbles: true })); })()`)
  await evalJs(`Array.from(document.querySelectorAll('.pg-num-btn')).find(b => b.textContent.trim() === '2').click()`)
  await waitUntil(`location.search.includes('page=2') && document.querySelector('.pagination-bar')?.innerText.includes('第 2 / 54 页')`)
  const draftReqs = recorded.pageQueries.slice(beforeDraftLen)
  assert.ok(draftReqs.length >= 1 && draftReqs.every((q) => q.q === ''), `Expected unsubmitted search text not to leak into page 2 request, got ${JSON.stringify(draftReqs)}`)
  assert.equal(await evalJs(`location.search.includes('q=')`), false, 'Unsubmitted search text must not enter URL on page change')

  await send('Page.navigate', { url: `${baseUrl}/instruments` })
  await waitUntil(`document.querySelector('.pagination-bar')?.innerText.includes('共 535 条') && document.querySelectorAll('.instrument-card').length === 10`)
  const pgCheck1 = await evalJs(`({
    hasEllipsis: Boolean(document.querySelector('.pg-ellipsis')),
    text: document.querySelector('.pagination-bar')?.innerText.replace(/\\s+/g, ' ').trim()
  })`)
  assert.equal(pgCheck1.hasEllipsis, true, 'Expected ellipsis on 54-page list')
  assert.ok(pgCheck1.text.includes('第 1 / 54 页'), `Expected page 1/54, got ${pgCheck1.text}`)

  // Jump to last page (54) -> 5 items
  await evalJs(`Array.from(document.querySelectorAll('.pg-num-btn')).find(b => b.textContent.trim() === '54').click()`)
  await waitUntil(`location.search.includes('page=54') && document.querySelectorAll('.instrument-card').length === 5`)
  // Switch sort to latest -> resets to page 1
  await evalJs(`Array.from(document.querySelectorAll('.sort-tab')).find(b => b.textContent.includes('最新')).click()`)
  await waitUntil(`location.search.includes('sort=latest') && !location.search.includes('page=') && document.querySelectorAll('.instrument-card').length === 10`)
  // Switch size to 20 -> 27 pages
  await evalJs(`(() => { const s = document.querySelector('.pg-size-select'); s.value = '20'; s.dispatchEvent(new Event('change')); })()`)
  await waitUntil(`location.search.includes('size=20') && document.querySelector('.pagination-bar')?.innerText.includes('第 1 / 27 页') && document.querySelectorAll('.instrument-card').length === 20`)
  // Navigate to detail -> back restores size=20 & sort=latest
  const firstDetailHref = await evalJs(`document.querySelector('.instrument-card a.row-title')?.getAttribute('href')`)
  const firstDetailPath = firstDetailHref.split('?')[0]
  await evalJs(`document.querySelector('.instrument-card a.row-title').click()`)
  await waitUntil(`location.pathname === ${JSON.stringify(firstDetailPath)}`)
  assert.ok(recorded.pageQueries.some((q) => q.sort === 'rating' && q.page === 1 && q.size === 5), 'Expected detail sidebar high-rating request /api/instruments/page?sort=rating&page=1&size=5')
  await evalJs(`history.back()`)
  await waitUntil(`location.pathname === '/instruments' && location.search.includes('size=20') && location.search.includes('sort=latest')`)

  // Admin workspace: 11 pending items across 2 pages, approving the single item on page 2 clamps back to page 1
  await evalJs(`localStorage.setItem('res_portal_token', 'admin-token')`)
  await send('Page.navigate', { url: `${baseUrl}/workspace/admin` })
  await waitUntil(`document.querySelector('.tabs')?.innerText.includes('仪器审核')`)
  await evalJs(`Array.from(document.querySelectorAll('.tabs button')).find(b => b.textContent.includes('仪器审核')).click()`)
  await waitUntil(`document.querySelector('.pagination-bar')?.innerText.includes('共 11 条') && document.querySelectorAll('tbody tr').length === 10`)
  await evalJs(`Array.from(document.querySelectorAll('.pg-num-btn')).find(b => b.textContent.trim() === '2').click()`)
  await waitUntil(`document.querySelector('.pagination-bar')?.innerText.includes('第 2 / 2 页') && document.querySelectorAll('tbody tr').length === 1`)
  await evalJs(`Array.from(document.querySelectorAll('tbody tr button')).find(b => b.textContent.trim() === '通过').click()`)
  await waitUntil(`document.querySelector('.pagination-bar')?.innerText.includes('第 1 / 1 页') && document.querySelector('.pagination-bar')?.innerText.includes('共 10 条')`)
  const adminBadge = await evalJs(`Array.from(document.querySelectorAll('.tabs button')).find(b => b.textContent.includes('仪器审核'))?.querySelector('.tab-count')?.textContent.trim()`)
  assert.equal(adminBadge, '10', `Expected admin pending badge 10 after approving 1 of 11, got ${adminBadge}`)
  assert.equal(recorded.fullListCalls.length, 0, `Expected zero full-list instrument API calls, got: ${recorded.fullListCalls.join(',')}`)

  // Restore unit token for mobile checks below
  await evalJs(`localStorage.setItem('res_portal_token', 'unit-token')`)

  // 4. Mobile viewport overflow checks (390x844) + scroll to trigger lazy images
  await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 844, deviceScaleFactor: 2, mobile: true })
  const mobileChecks = []
  for (const r of ['/', '/instruments', `/instruments/1?date=${dayPlus3}`, '/workspace/unit']) {
    await send('Page.navigate', { url: `${baseUrl}${r}` })
    await new Promise((res) => setTimeout(res, 700))
    await evalJs(`window.scrollTo(0, document.body.scrollHeight)`)
    await new Promise((res) => setTimeout(res, 400))
    await evalJs(`window.scrollTo(0, 0)`)
    const m = await evalJs(`({
      scrollW: document.documentElement.scrollWidth,
      clientW: document.documentElement.clientWidth,
      brokenImgs: Array.from(document.querySelectorAll('img')).filter(i => i.complete && i.naturalWidth === 0).map(i => i.alt || i.src),
      totalImgs: document.querySelectorAll('img').length
    })`)
    mobileChecks.push({ route: r, ...m })
    assert.ok(m.scrollW <= m.clientW + 2, `Mobile horizontal overflow on ${r}: ${m.scrollW} > ${m.clientW}`)
    assert.equal(m.brokenImgs.length, 0, `Broken image on mobile ${r}: ${m.brokenImgs.join(', ')}`)
  }

  assert.equal(errors.length, 0, `Runtime errors found: ${errors.join('; ')}`)
  console.log(JSON.stringify({
    status: 'PASS',
    categoryQueries: recorded.categoryQueries,
    editEcho,
    updatedBodyCategory: recorded.updatedBodies[0].category,
    updatedBodyImageKey: recorded.updatedBodies[0].imageKey,
    slotRaceWinner: slotText.trim(),
    mobileChecks,
    errors
  }, null, 2))
  ws.close()
} finally {
  browser.kill()
  server.close()
  await new Promise((r) => setTimeout(r, 300))
  try {
    fs.rmSync(profileDir, { recursive: true, force: true })
  } catch {
    // ignore transient Windows lock on exiting browser profile
  }
}

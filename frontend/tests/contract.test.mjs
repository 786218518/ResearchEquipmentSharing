import test from 'node:test'
import assert from 'node:assert/strict'
import { parseAnswer, askAssistant, assistantEnabled } from '../src/api/assistant.js'
import { getBeijingToday } from '../src/utils/format.js'

import {
  CATEGORIES,
  CATEGORY_TO_IMAGE_KEY,
  IMAGE_KEY_TO_CATEGORY,
  HOT_SEARCHES,
  normalizeCategoryLabel,
  resolveImageKey
} from '../src/constants/domain.js'

import {
  getSafeSameOriginImageUrl as isSafeSameOriginImageUrl,
  getSafeRedirectPath
} from '../src/utils/url.js'

const SEED_APPROVED_INSTRUMENTS = [
  { name: '场发射扫描电子显微镜', model: 'GeminiSEM 500', category: '显微成像', imageKey: 'microscope' },
  { name: '激光共聚焦显微镜', model: 'TCS SP8', category: '显微成像', imageKey: 'microscope' },
  { name: '高分辨透射电子显微镜', model: 'Talos F200X', category: '显微成像', imageKey: 'microscope' },
  { name: '傅里叶变换红外光谱仪', model: 'Nicolet iS50', category: '光谱分析', imageKey: 'spectroscopy' },
  { name: '共聚焦显微拉曼光谱仪', model: 'LabRAM HR Evolution', category: '光谱分析', imageKey: 'spectroscopy' },
  { name: '紫外-可见-近红外分光光度计', model: 'Lambda 1050+', category: '光谱分析', imageKey: 'spectroscopy' },
  { name: '超高效液相色谱-三重四极杆质谱联用仪', model: 'ACQUITY UPLC-Xevo TQ-S', category: '色谱质谱', imageKey: 'chromatography' },
  { name: '气相色谱-质谱联用仪', model: '8890-5977C', category: '色谱质谱', imageKey: 'chromatography' },
  { name: 'X射线衍射仪', model: 'D8 ADVANCE', category: '材料表征', imageKey: 'materials' },
  { name: '同步热分析仪', model: 'STA 449 F5', category: '材料表征', imageKey: 'materials' },
  { name: '实时荧光定量PCR仪', model: 'CFX Opus 96', category: '生命科学', imageKey: 'biology' },
  { name: '电子万能材料试验机', model: 'Instron 5967', category: '其他仪器', imageKey: 'other' }
]

test('Chinese categories map strictly to English imageKeys and back', () => {
  assert.equal(CATEGORIES.length, 6)
  for (const cat of CATEGORIES) {
    assert.match(cat.label, /[\u4e00-\u9fa5]+/)
    assert.match(cat.key, /^[a-z]+$/)
    assert.equal(CATEGORY_TO_IMAGE_KEY[cat.label], cat.key)
    assert.equal(IMAGE_KEY_TO_CATEGORY[cat.key], cat.label)
    assert.equal(normalizeCategoryLabel(cat.label), cat.label)
    assert.equal(normalizeCategoryLabel(cat.key), cat.label)
    assert.equal(resolveImageKey(cat.key, cat.label), cat.key)
    assert.equal(resolveImageKey('', cat.label), cat.key)
  }
  assert.equal(resolveImageKey('unknown', '未知分类'), 'other')
})

test('every seed approved instrument resolves to its expected imageKey', () => {
  for (const inst of SEED_APPROVED_INSTRUMENTS) {
    assert.equal(normalizeCategoryLabel(inst.category), inst.category)
    assert.equal(resolveImageKey(inst.imageKey, inst.category), inst.imageKey)
  }
})

test('every hot search term matches at least one approved seed instrument', () => {
  for (const term of HOT_SEARCHES) {
    const lower = term.toLowerCase()
    const matched = SEED_APPROVED_INSTRUMENTS.some(
      (inst) => inst.name.toLowerCase().includes(lower) || inst.model.toLowerCase().includes(lower)
    )
    assert.equal(matched, true, `Hot search term "${term}" did not match any approved seed instrument`)
  }
})

test('same-origin imageUrl validator rejects cross-origin, backslash, and protocol-relative paths', () => {
  assert.equal(isSafeSameOriginImageUrl('/equipment-images/123.jpg'), '/equipment-images/123.jpg')
  assert.equal(isSafeSameOriginImageUrl('/equipment-images/a.png?v=1'), '/equipment-images/a.png?v=1')
  assert.equal(isSafeSameOriginImageUrl('//evil.example/x.jpg'), '')
  assert.equal(isSafeSameOriginImageUrl('/\\evil.example/x.jpg'), '')
  assert.equal(isSafeSameOriginImageUrl('\\\\evil.example\\x.jpg'), '')
  assert.equal(isSafeSameOriginImageUrl('https://evil.example/x.jpg'), '')
  assert.equal(isSafeSameOriginImageUrl('javascript:alert(1)'), '')
  assert.equal(isSafeSameOriginImageUrl('data:image/png;base64,abc'), '')
  assert.equal(isSafeSameOriginImageUrl('/equipment-images/\n123.jpg'), '')
  assert.equal(isSafeSameOriginImageUrl(''), '')
})

test('only explicit status enables the shortcut and only an AI answer can name an approved model', async t => {
  let enabled = false
  const fetch = t.mock.method(globalThis, 'fetch', async () => Response.json({ enabled }))
  assert.equal(await assistantEnabled(), false)
  enabled = 'true'
  assert.equal(await assistantEnabled(), false)
  enabled = true
  assert.equal(await assistantEnabled(), true)
  const [url, options] = fetch.mock.calls[0].arguments
  assert.equal(url, '/api/assistant/status')
  assert.equal(options.credentials, 'omit')
  assert.equal(options.redirect, 'error')
  fetch.mock.mockImplementation(async () => { throw new Error('offline') })
  assert.equal(await assistantEnabled(), false)
  const reply = { answer: '回答', links: [], instruments: [], aiModel: 'gpt-6.1-sol' }
  assert.equal(parseAnswer({ ...reply, mode: 'ai' }).aiModel, reply.aiModel)
  assert.equal(parseAnswer({ ...reply, mode: 'ai', aiModel: 'untrusted' }).aiModel, null)
  for (const mode of ['local', 'fallback']) assert.equal(parseAnswer({ ...reply, mode }).aiModel, null)
})

test('assistant sends only the trimmed question and optional id without credentials', async t => {
  const fetch = t.mock.method(globalThis, 'fetch', async () =>
    Response.json({ answer: '结果', mode: 'ai', links: [], instruments: [] }))
  await assert.rejects(askAssistant('   '))
  await assert.rejects(askAssistant('a'.repeat(301)))
  await askAssistant(' 怎么预约？ ', 1)
  assert.equal(fetch.mock.callCount(), 1)
  const [url, options] = fetch.mock.calls[0].arguments
  assert.equal(url, '/api/assistant/ask')
  assert.equal(options.method, 'POST')
  assert.equal(options.credentials, 'omit')
  assert.equal(options.redirect, 'error')
  assert.equal(options.referrerPolicy, 'no-referrer')
  assert.equal(new Headers(options.headers).has('Authorization'), false)
  assert.deepEqual(JSON.parse(options.body), { question: '怎么预约？', instrumentId: 1 })
})

test('assistant allows only public links and the exact guarded user workspace, with slots only on dated available instruments', () => {
  const card = { id: 1, name: '显微镜', status: 'AVAILABLE', date: getBeijingToday(), availableStarts: ['09:00', '24:00'] }
  const paths = ['/guide', '/instruments/3', '/news', '/workspace/user', '/workspace/admin', 'javascript:alert(1)',
    '/workspace', '/workspace/unit', '/workspace/user/', '/workspace/user?redirect=//evil.test',
    '/workspace/user#x', '/workspace/user/../admin', '/workspace%2Fuser', '//workspace/user',
    '//evil.test', '/instruments/../login', '/guide?url=bad', 'https://evil.test']
  const answer = {
    answer: '结果', mode: 'local', links: paths.map(path => ({ label: path, path })),
    instruments: [
      { ...card, id: '../admin' }, { ...card, date: '2025-02-30' }, card,
      { ...card, id: 2, date: null }, { ...card, id: 3, status: 'MAINTENANCE' },
      { ...card, id: 4, availableStarts: [] }, { ...card, id: 5 }, { ...card, id: 6 }
    ]
  }
  const { links, instruments } = parseAnswer(answer)
  assert.deepEqual(links.map(link => link.path), ['/guide', '/instruments/3', '/news', '/workspace/user'])
  assert.deepEqual(instruments.map(item => item.availableStarts), [['09:00'], [], [], [], ['09:00']])
  assert.throws(() => parseAnswer({ ...answer, mode: 'unknown' }))
})

test('safe redirect validator preserves valid booking redirects and rejects external or auth-loop paths', () => {
  assert.equal(getSafeRedirectPath('/instruments/1?tab=booking&date=2026-12-30'), '/instruments/1?tab=booking&date=2026-12-30')
  assert.equal(getSafeRedirectPath('/workspace/user'), '/workspace/user')
  assert.equal(getSafeRedirectPath('//evil.example/phish'), '')
  assert.equal(getSafeRedirectPath('/\\evil.example/phish'), '')
  assert.equal(getSafeRedirectPath('https://evil.example/phish'), '')
  assert.equal(getSafeRedirectPath('javascript:alert(1)'), '')
  assert.equal(getSafeRedirectPath('/login'), '')
  assert.equal(getSafeRedirectPath('/register?redirect=/'), '')
  assert.equal(getSafeRedirectPath('/instruments/1\nfoo'), '')
  assert.equal(getSafeRedirectPath(''), '')
})

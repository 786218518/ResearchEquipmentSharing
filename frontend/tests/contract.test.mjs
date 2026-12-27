import test from 'node:test'
import assert from 'node:assert/strict'
import {
  CATEGORIES,
  CATEGORY_TO_IMAGE_KEY,
  IMAGE_KEY_TO_CATEGORY,
  HOT_SEARCHES,
  normalizeCategoryLabel,
  resolveImageKey
} from '../src/constants/domain.js'

import { getSafeSameOriginImageUrl as isSafeSameOriginImageUrl } from '../src/utils/url.js'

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

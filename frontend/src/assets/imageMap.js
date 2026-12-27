import heroLab from './images/hero-lab.jpg'
import microscope from './images/microscope.jpg'
import spectroscopy from './images/spectroscopy.jpg'
import chromatography from './images/chromatography.jpg'
import materials from './images/materials.jpg'
import biology from './images/biology.jpg'
import other from './images/other.jpg'

import sem from './images/devices/sem.svg'
import confocal from './images/devices/confocal.svg'
import tem from './images/devices/tem.svg'
import ftir from './images/devices/ftir.svg'
import raman from './images/devices/raman.svg'
import uvvis from './images/devices/uvvis.svg'
import uplcMs from './images/devices/uplc-ms.svg'
import gcMs from './images/devices/gc-ms.svg'
import xrd from './images/devices/xrd.svg'
import tga from './images/devices/tga.svg'
import qpcr from './images/devices/qpcr.svg'
import utm from './images/devices/utm.svg'

export const HERO_IMAGE = heroLab

export const INSTRUMENT_IMAGES = {
  microscope,
  spectroscopy,
  chromatography,
  materials,
  biology,
  other
}

const DEVICE_MATCHERS = [
  { keywords: ['扫描电镜', '扫描电子显微', 'sem'], src: sem },
  { keywords: ['共聚焦显微', '激光共聚焦', 'confocal', 'sp8'], src: confocal },
  { keywords: ['透射电镜', '透射电子显微', 'tem', 'talos'], src: tem },
  { keywords: ['红外光谱', 'ftir', 'nicolet'], src: ftir },
  { keywords: ['拉曼', 'raman', 'labram'], src: raman },
  { keywords: ['紫外', '分光光度', 'uv-vis', 'lambda'], src: uvvis },
  { keywords: ['液相色谱', 'uplc', 'hplc', 'tq-s'], src: uplcMs },
  { keywords: ['气相色谱', 'gc-ms', '8890'], src: gcMs },
  { keywords: ['衍射', 'xrd', 'd8 advance'], src: xrd },
  { keywords: ['热分析', 'tga', 'dsc', 'sta 449'], src: tga },
  { keywords: ['pcr', 'cfx'], src: qpcr },
  { keywords: ['万能材料', '试验机', 'instron', '拉伸'], src: utm }
]

const CATEGORY_VARIANTS = {
  microscope: [sem, confocal, tem, microscope],
  spectroscopy: [ftir, raman, uvvis, spectroscopy],
  chromatography: [uplcMs, gcMs, chromatography],
  materials: [xrd, tga, materials],
  biology: [qpcr, biology],
  other: [utm, other]
}

export function getInstrumentImage(key, instrument = null) {
  if (instrument) {
    const haystack = `${instrument.name || ''} ${instrument.model || ''}`.toLowerCase()
    for (const matcher of DEVICE_MATCHERS) {
      if (matcher.keywords.some((kw) => haystack.includes(kw))) {
        return matcher.src
      }
    }
    const variants = CATEGORY_VARIANTS[key]
    if (variants && variants.length > 0) {
      const idNum = Number(instrument.id)
      const idx = Number.isFinite(idNum) && idNum > 0 ? Math.abs(Math.floor(idNum)) % variants.length : 0
      return variants[idx]
    }
  }
  return INSTRUMENT_IMAGES[key] || other
}

export { getSafeSameOriginImageUrl } from '@/utils/url'

<template>
  <section
    class="portal-carousel"
    aria-roledescription="carousel"
    aria-label="校园与实验室风采"
    tabindex="0"
    @mouseenter="paused = true"
    @mouseleave="paused = false"
    @keydown.left.prevent="prev"
    @keydown.right.prevent="next"
  >
    <div class="slides-viewport">
      <div
        v-for="(slide, idx) in slides"
        :key="slide.key"
        class="slide-item"
        :class="{ active: idx === currentIndex }"
        :aria-hidden="idx !== currentIndex"
      >
        <img :src="slide.src" :alt="slide.alt" />
      </div>
    </div>

    <button
      v-if="slides.length > 1"
      type="button"
      class="carousel-arrow prev"
      aria-label="上一张"
      @click="prev"
    >
      <ChevronLeft :size="24" />
    </button>
    <button
      v-if="slides.length > 1"
      type="button"
      class="carousel-arrow next"
      aria-label="下一张"
      @click="next"
    >
      <ChevronRight :size="24" />
    </button>

    <div v-if="slides.length > 1" class="carousel-dots" role="tablist" aria-label="轮播指示器">
      <button
        v-for="(slide, idx) in slides"
        :key="slide.key"
        type="button"
        class="dot-btn"
        :class="{ active: idx === currentIndex }"
        :aria-label="`切换到第 ${idx + 1} 张：${slide.alt}`"
        :aria-selected="idx === currentIndex"
        role="tab"
        @click="goTo(idx)"
      ></button>
    </div>
  </section>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { ChevronLeft, ChevronRight } from 'lucide-vue-next'
import campusHero from '@/assets/portal/campus-hero.jpg'
import labHero from '@/assets/portal/lab-hero.jpg'
import opticsHero from '@/assets/portal/optics-hero.jpg'

const slides = [
  { key: 'campus', src: campusHero, alt: '北方高校阳光校园全景示意' },
  { key: 'lab', src: labHero, alt: '现代高校分析测试实验室' },
  { key: 'optics', src: opticsHero, alt: '光学与工程科研中心' }
]

const currentIndex = ref(0)
const paused = ref(false)
let timer = null

function next() {
  currentIndex.value = (currentIndex.value + 1) % slides.length
}

function prev() {
  currentIndex.value = (currentIndex.value - 1 + slides.length) % slides.length
}

function goTo(idx) {
  currentIndex.value = idx
}

onMounted(() => {
  timer = window.setInterval(() => {
    if (!paused.value) next()
  }, 6000)
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<style scoped>
.portal-carousel {
  position: relative;
  width: 100%;
  height: 500px;
  overflow: hidden;
  background: #dcebf9;
  outline: none;
}

.slides-viewport {
  position: relative;
  width: 100%;
  height: 100%;
}

.slide-item {
  position: absolute;
  inset: 0;
  opacity: 0;
  transition: opacity 0.6s ease;
  pointer-events: none;
}

.slide-item.active {
  opacity: 1;
  pointer-events: auto;
}

.slide-item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: center;
}

.carousel-arrow {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  width: 42px;
  height: 42px;
  border: none;
  border-radius: 50%;
  background: rgba(15, 58, 115, 0.34);
  color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  opacity: 0;
  transition: opacity 0.2s ease, background-color 0.2s ease;
}

.portal-carousel:hover .carousel-arrow,
.portal-carousel:focus-within .carousel-arrow {
  opacity: 1;
}

.carousel-arrow:hover {
  background: rgba(29, 117, 229, 0.85);
}

.carousel-arrow.prev {
  left: 20px;
}

.carousel-arrow.next {
  right: 20px;
}

.carousel-dots {
  position: absolute;
  left: 50%;
  bottom: 18px;
  transform: translateX(-50%);
  display: flex;
  align-items: center;
  gap: 8px;
}

.dot-btn {
  width: 26px;
  height: 4px;
  border: none;
  padding: 0;
  border-radius: 2px;
  background: rgba(255, 255, 255, 0.52);
  cursor: pointer;
  transition: background-color 0.2s ease, width 0.2s ease;
}

.dot-btn.active {
  width: 38px;
  background: #ffffff;
}

@media (max-width: 960px) {
  .portal-carousel {
    height: 320px;
  }
}

@media (max-width: 640px) {
  .portal-carousel {
    height: 200px;
  }
  .carousel-arrow {
    width: 32px;
    height: 32px;
    opacity: 0.75;
  }
  .carousel-arrow.prev {
    left: 10px;
  }
  .carousel-arrow.next {
    right: 10px;
  }
  .carousel-dots {
    bottom: 10px;
  }
  .dot-btn {
    width: 18px;
    height: 3px;
  }
  .dot-btn.active {
    width: 28px;
  }
}
</style>

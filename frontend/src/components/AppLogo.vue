<template>
  <svg
    class="app-logo-mark"
    :width="size"
    :height="size"
    viewBox="0 0 40 40"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
  >
    <rect x="2" y="2" width="36" height="36" rx="9" fill="#0F4C81" />
    <circle cx="20" cy="20" r="10.5" stroke="#EAF2FB" stroke-width="2" />
    <polygon points="20,10.5 27.5,24 12.5,24" stroke="#7CC0FF" stroke-width="1.8" stroke-linejoin="round" fill="none" />
    <circle cx="20" cy="19.5" r="2.6" fill="#FFFFFF" />
    <line x1="20" y1="7" x2="20" y2="10.5" stroke="#FFFFFF" stroke-width="1.8" stroke-linecap="round" />
    <line x1="12" y1="28.5" x2="28" y2="28.5" stroke="#EAF2FB" stroke-width="1.8" stroke-linecap="round" />
  </svg>
</template>

<script setup>
defineProps({
  size: {
    type: [Number, String],
    default: 34
  }
})
</script>

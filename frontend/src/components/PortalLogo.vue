<template>
  <svg
    class="portal-logo-mark"
    :width="size"
    :height="size"
    viewBox="0 0 44 44"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
  >
    <path
      d="M22 3L38 11.5V23.5C38 32.1 31.1 38.4 22 41C12.9 38.4 6 32.1 6 23.5V11.5L22 3Z"
      stroke="#FFFFFF"
      stroke-width="2"
      stroke-linejoin="round"
      fill="rgba(255,255,255,0.12)"
    />
    <circle cx="22" cy="20" r="7.5" stroke="#FFFFFF" stroke-width="1.8" />
    <polygon points="22,13 27.5,23 16.5,23" stroke="#FFFFFF" stroke-width="1.5" stroke-linejoin="round" fill="none" />
    <circle cx="22" cy="19.5" r="2" fill="#FFFFFF" />
    <line x1="15" y1="29.5" x2="29" y2="29.5" stroke="#FFFFFF" stroke-width="1.8" stroke-linecap="round" />
    <line x1="18.5" y1="33" x2="25.5" y2="33" stroke="#FFFFFF" stroke-width="1.4" stroke-linecap="round" opacity="0.85" />
  </svg>
</template>

<script setup>
defineProps({
  size: {
    type: [Number, String],
    default: 40
  }
})
</script>

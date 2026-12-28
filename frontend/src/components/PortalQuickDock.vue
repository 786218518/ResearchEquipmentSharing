<template>
  <aside class="portal-dock" aria-label="快捷服务">
    <button type="button" class="dock-item dock-assistant" aria-haspopup="dialog" @click="$emit('assistant')">
      <BotMessageSquare :size="20" />
      <span>仪器助手</span>
    </button>
    <RouterLink to="/instruments" class="dock-item" title="预约服务">
      <CalendarCheck2 :size="18" />
      <span>预约</span>
    </RouterLink>
    <RouterLink to="/downloads" class="dock-item" title="文档下载">
      <FileDown :size="18" />
      <span>文档</span>
    </RouterLink>
    <RouterLink to="/guide" class="dock-item" title="使用帮助">
      <HelpCircle :size="18" />
      <span>帮助</span>
    </RouterLink>
    <button type="button" class="dock-item" title="回到顶部" @click="scrollTop">
      <ArrowUp :size="18" />
      <span>顶部</span>
    </button>
  </aside>
</template>

<script setup>
import { CalendarCheck2, FileDown, HelpCircle, ArrowUp, BotMessageSquare } from 'lucide-vue-next'

defineEmits(['assistant'])

function scrollTop() {
  window.scrollTo({ top: 0, behavior: 'smooth' })
}
</script>

<style scoped>
.portal-dock {
  position: fixed;
  right: 16px;
  bottom: 84px;
  z-index: 150;
  display: flex;
  flex-direction: column;
  background: #ffffff;
  border: 1px solid var(--border);
  border-radius: 4px;
  box-shadow: var(--shadow-md);
  overflow: hidden;
}

.dock-item {
  width: 52px;
  height: 52px;
  border: none;
  border-bottom: 1px solid var(--border);
  background: #ffffff;
  color: var(--text-body);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  font-size: 11px;
  cursor: pointer;
  transition: background-color 0.15s ease, color 0.15s ease;
}

.dock-item:last-child {
  border-bottom: none;
}

.dock-item:hover {
  background: var(--brand-sky);
  color: var(--brand-blue);
}

.dock-assistant,
.dock-assistant:hover {
  color: white;
  background: var(--brand-primary-hover);
  padding: 0;
}

.dock-assistant:hover {
  background: var(--brand-navy);
}

@media (max-width: 1024px) {
  .dock-item:not(.dock-assistant) {
    display: none;
  }
}

@media (max-width: 960px) {
  .portal-dock {
    display: none;
  }
}
</style>

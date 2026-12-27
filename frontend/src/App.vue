<template>
  <div class="app-shell">
    <PortalHeader @assistant="assistant.open()" />
    <main class="app-main">
      <RouterView />
    </main>
    <PortalFooter />
    <PortalQuickDock @assistant="assistant.open()" />
    <InstrumentAssistant ref="assistant" />
    <AppToast />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import InstrumentAssistant from '@/components/InstrumentAssistant.vue'
import PortalHeader from '@/components/PortalHeader.vue'
import PortalFooter from '@/components/PortalFooter.vue'
import PortalQuickDock from '@/components/PortalQuickDock.vue'
import AppToast from '@/components/AppToast.vue'

const assistant = ref(null)
</script>

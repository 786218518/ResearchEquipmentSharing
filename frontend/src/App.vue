<template>
  <div class="app-shell">
    <PortalHeader />
    <main class="app-main">
      <RouterView />
    </main>
    <PortalFooter />
    <PortalQuickDock />
    <AppToast />
  </div>
</template>

<script setup>
import PortalHeader from '@/components/PortalHeader.vue'
import PortalFooter from '@/components/PortalFooter.vue'
import PortalQuickDock from '@/components/PortalQuickDock.vue'
import AppToast from '@/components/AppToast.vue'
</script>

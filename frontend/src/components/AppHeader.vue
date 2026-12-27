<template>
  <header class="site-header">
    <div class="container header-inner">
      <RouterLink to="/" class="brand" @click="mobileOpen = false">
        <AppLogo :size="36" />
        <div class="brand-text">
          <span class="brand-title">科研设备共享平台</span>
          <span class="brand-sub">大型仪器开放预约门户</span>
        </div>
      </RouterLink>

      <nav class="nav-desktop" aria-label="主导航">
        <RouterLink to="/" class="nav-link" exact-active-class="active">首页</RouterLink>
        <RouterLink to="/instruments" class="nav-link" active-class="active">仪器预约</RouterLink>
        <RouterLink to="/news" class="nav-link" active-class="active">通知公告</RouterLink>
        <RouterLink to="/guide" class="nav-link" active-class="active">使用指南</RouterLink>
      </nav>

      <div class="header-actions">
        <template v-if="isAuthenticated">
          <RouterLink :to="workspacePath" class="btn btn-primary btn-sm">
            <LayoutDashboard :size="15" />
            <span>{{ workspaceLabel }}</span>
          </RouterLink>
          <div class="user-chip" :title="auth.state.user?.name || auth.state.user?.username">
            <span class="user-name">{{ auth.state.user?.name || auth.state.user?.username }}</span>
            <button type="button" class="logout-btn" title="退出登录" @click="handleLogout">
              <LogOut :size="15" />
            </button>
          </div>
        </template>
        <template v-else>
          <RouterLink to="/register" class="btn btn-ghost btn-sm nav-reg">注册</RouterLink>
          <RouterLink to="/login" class="btn btn-primary btn-sm">登录 / 工作台</RouterLink>
        </template>

        <button
          type="button"
          class="mobile-toggle"
          :aria-expanded="mobileOpen"
          aria-label="展开导航菜单"
          @click="mobileOpen = !mobileOpen"
        >
          <X v-if="mobileOpen" :size="20" />
          <Menu v-else :size="20" />
        </button>
      </div>
    </div>

    <div v-if="mobileOpen" class="nav-mobile">
      <div class="container nav-mobile-inner">
        <RouterLink to="/" class="nav-mobile-link" @click="mobileOpen = false">首页</RouterLink>
        <RouterLink to="/instruments" class="nav-mobile-link" @click="mobileOpen = false">仪器预约</RouterLink>
        <RouterLink to="/news" class="nav-mobile-link" @click="mobileOpen = false">通知公告</RouterLink>
        <RouterLink to="/guide" class="nav-mobile-link" @click="mobileOpen = false">使用指南</RouterLink>
        <div class="nav-mobile-divider"></div>
        <template v-if="isAuthenticated">
          <RouterLink :to="workspacePath" class="nav-mobile-link strong" @click="mobileOpen = false">
            进入{{ workspaceLabel }}（{{ auth.state.user?.name }}）
          </RouterLink>
          <button type="button" class="nav-mobile-link nav-mobile-btn" @click="handleLogout">
            退出登录
          </button>
        </template>
        <template v-else>
          <RouterLink to="/login" class="nav-mobile-link strong" @click="mobileOpen = false">登录</RouterLink>
          <RouterLink to="/register" class="nav-mobile-link" @click="mobileOpen = false">注册普通用户</RouterLink>
        </template>
      </div>
    </div>
  </header>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { Menu, X, LogOut, LayoutDashboard } from 'lucide-vue-next'
import AppLogo from './AppLogo.vue'
import { useAuth } from '@/stores/auth'
import { useToast } from '@/stores/toast'

const auth = useAuth()
const toast = useToast()
const router = useRouter()
const mobileOpen = ref(false)

const isAuthenticated = auth.isAuthenticated
const workspacePath = auth.workspacePath

const workspaceLabel = computed(() => {
  if (auth.role.value === 'ADMIN') return '主管工作台'
  if (auth.role.value === 'UNIT') return '单位工作台'
  return '个人工作台'
})

async function handleLogout() {
  mobileOpen.value = false
  await auth.logout()
  toast.info('已安全退出登录')
  router.push('/')
}
</script>

<style scoped>
.site-header {
  position: sticky;
  top: 0;
  z-index: 200;
  background: rgba(255, 255, 255, 0.96);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--border);
}

.header-inner {
  height: var(--nav-height);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
}

.brand {
  display: inline-flex;
  align-items: center;
  gap: 11px;
  flex-shrink: 0;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-title {
  font-size: 17px;
  font-weight: 700;
  color: var(--brand-navy);
  letter-spacing: 0.01em;
}

.brand-sub {
  font-size: 11px;
  color: var(--text-muted);
}

.nav-desktop {
  display: flex;
  align-items: center;
  gap: 6px;
}

.nav-link {
  padding: 8px 15px;
  border-radius: var(--radius-sm);
  font-size: 15px;
  font-weight: 500;
  color: var(--text-body);
  transition: color 0.15s ease, background-color 0.15s ease;
}

.nav-link:hover {
  color: var(--brand-primary);
  background: var(--brand-sky);
}

.nav-link.active {
  color: var(--brand-primary);
  font-weight: 600;
  background: var(--brand-sky);
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.user-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding-left: 10px;
  padding-right: 4px;
  height: 32px;
  border-radius: 999px;
  border: 1px solid var(--border);
  background: var(--surface-subtle);
}

.user-name {
  font-size: 13px;
  color: var(--text-main);
  max-width: 96px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.logout-btn {
  width: 24px;
  height: 24px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--text-muted);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.logout-btn:hover {
  background: var(--danger-bg);
  color: var(--danger);
}

.mobile-toggle {
  display: none;
  width: 36px;
  height: 36px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--surface);
  color: var(--text-main);
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.nav-mobile {
  display: none;
  border-top: 1px solid var(--border);
  background: var(--surface);
}

.nav-mobile-inner {
  padding-top: 10px;
  padding-bottom: 14px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.nav-mobile-link {
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  font-size: 15px;
  color: var(--text-body);
}

.nav-mobile-link:hover {
  background: var(--surface-subtle);
}

.nav-mobile-link.strong {
  color: var(--brand-primary);
  font-weight: 600;
}

.nav-mobile-btn {
  border: none;
  background: transparent;
  text-align: left;
  cursor: pointer;
  color: var(--danger);
}

.nav-mobile-divider {
  height: 1px;
  background: var(--border);
  margin: 6px 0;
}

@media (max-width: 860px) {
  .nav-desktop,
  .user-chip,
  .nav-reg {
    display: none;
  }
  .mobile-toggle {
    display: inline-flex;
  }
  .nav-mobile {
    display: block;
  }
}
</style>

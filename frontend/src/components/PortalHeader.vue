<template>
  <header class="portal-header">
    <div class="container portal-header-inner">
      <RouterLink to="/" class="portal-brand" @click="mobileOpen = false">
        <PortalLogo :size="40" />
        <div class="brand-copy">
          <span class="brand-school">河北工业大学</span>
          <span class="brand-sep" aria-hidden="true"></span>
          <span class="brand-platform">大型科研仪器共享平台</span>
        </div>
      </RouterLink>

      <div class="portal-header-right">
        <nav class="portal-nav" aria-label="主导航">
          <RouterLink
            v-for="item in navItems"
            :key="item.to"
            :to="item.to"
            class="portal-nav-link"
            :class="{ active: isActive(item.to) }"
          >
            {{ item.label }}
          </RouterLink>
        </nav>

        <div class="portal-capsules">
          <button type="button" class="mobile-assistant" aria-label="仪器助手" aria-haspopup="dialog"
            @click="mobileOpen = false; $emit('assistant')">
            <BotMessageSquare :size="18" />助手
          </button>
          <button
            type="button"
            class="capsule-btn"
            aria-label="打开搜索"
            @click="searchOpen = true"
          >
            <Search :size="15" />
            <span>搜索</span>
          </button>

          <template v-if="isAuthenticated">
            <RouterLink :to="workspacePath" class="capsule-btn capsule-strong">
              <User :size="15" />
              <span>{{ workspaceLabel }}</span>
            </RouterLink>
            <button
              type="button"
              class="capsule-icon-btn"
              title="退出登录"
              aria-label="退出登录"
              @click="handleLogout"
            >
              <LogOut :size="15" />
            </button>
          </template>
          <template v-else>
            <RouterLink to="/login" class="capsule-btn capsule-strong">
              <User :size="15" />
              <span>登录</span>
            </RouterLink>
          </template>

          <button
            type="button"
            class="mobile-menu-btn"
            :aria-expanded="mobileOpen"
            aria-label="展开菜单"
            @click="mobileOpen = !mobileOpen"
          >
            <X v-if="mobileOpen" :size="20" />
            <Menu v-else :size="20" />
          </button>
        </div>
      </div>
    </div>

    <div v-if="mobileOpen" class="portal-mobile-drawer">
      <div class="container drawer-inner">
        <RouterLink
          v-for="item in navItems"
          :key="item.to"
          :to="item.to"
          class="drawer-link"
          :class="{ active: isActive(item.to) }"
          @click="mobileOpen = false"
        >
          {{ item.label }}
        </RouterLink>
        <div class="drawer-divider"></div>
        <button type="button" class="drawer-link drawer-btn" @click="openSearchFromDrawer">
          <Search :size="15" />
          <span>搜索仪器 / 公告</span>
        </button>
        <template v-if="isAuthenticated">
          <RouterLink :to="workspacePath" class="drawer-link strong" @click="mobileOpen = false">
            进入{{ workspaceLabel }}（{{ auth.state.user?.name || auth.state.user?.username }}）
          </RouterLink>
          <button type="button" class="drawer-link drawer-btn danger" @click="handleLogout">
            退出登录
          </button>
        </template>
        <template v-else>
          <RouterLink to="/login" class="drawer-link strong" @click="mobileOpen = false">登录</RouterLink>
          <RouterLink to="/register" class="drawer-link" @click="mobileOpen = false">注册普通用户</RouterLink>
        </template>
      </div>
    </div>

    <PortalSearchModal :open="searchOpen" @close="searchOpen = false" />
  </header>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Search, User, LogOut, Menu, X, BotMessageSquare } from 'lucide-vue-next'
import PortalLogo from './PortalLogo.vue'
import PortalSearchModal from './PortalSearchModal.vue'
import { useAuth } from '@/stores/auth'
import { useToast } from '@/stores/toast'

defineEmits(['assistant'])

const auth = useAuth()
const toast = useToast()
const route = useRoute()
const router = useRouter()

const mobileOpen = ref(false)
const searchOpen = ref(false)

const navItems = [
  { label: '首页', to: '/' },
  { label: '预约服务', to: '/instruments' },
  { label: '平台概况', to: '/overview' },
  { label: '文档下载', to: '/downloads' },
  { label: '通知公告', to: '/news' },
  { label: '帮助', to: '/guide' }
]

const isAuthenticated = auth.isAuthenticated
const workspacePath = auth.workspacePath

const workspaceLabel = computed(() => {
  if (auth.role.value === 'ADMIN') return '主管工作台'
  if (auth.role.value === 'UNIT') return '单位工作台'
  return '个人工作台'
})

function isActive(target) {
  if (target === '/') return route.path === '/'
  return route.path.startsWith(target)
}

function openSearchFromDrawer() {
  mobileOpen.value = false
  searchOpen.value = true
}

async function handleLogout() {
  mobileOpen.value = false
  await auth.logout()
  toast.info('已安全退出登录')
  router.push('/')
}
</script>

<style scoped>
.portal-header {
  position: sticky;
  top: 0;
  z-index: 300;
  background: var(--brand-blue);
  color: #ffffff;
  box-shadow: 0 2px 10px rgba(13, 62, 128, 0.16);
}

.portal-header-inner {
  height: var(--nav-height);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}

.portal-brand {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: #ffffff;
  flex-shrink: 0;
  min-width: 0;
}

.brand-copy {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.brand-school {
  font-size: 19px;
  font-weight: 700;
  letter-spacing: 0.04em;
  white-space: nowrap;
}

.brand-sep {
  width: 1px;
  height: 22px;
  background: rgba(255, 255, 255, 0.45);
  flex-shrink: 0;
}

.brand-platform {
  font-size: 14px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.96);
  white-space: nowrap;
}

.portal-header-right {
  display: flex;
  align-items: center;
  gap: 20px;
  min-width: 0;
}

.portal-nav {
  display: flex;
  align-items: center;
  height: var(--nav-height);
  gap: 4px;
}

.portal-nav-link {
  position: relative;
  height: 100%;
  padding: 0 13px;
  display: inline-flex;
  align-items: center;
  font-size: 14px;
  font-weight: 500;
  color: rgba(255, 255, 255, 0.92);
  white-space: nowrap;
  transition: color 0.15s ease, background-color 0.15s ease;
}

.portal-nav-link:hover {
  color: #ffffff;
  background: rgba(255, 255, 255, 0.09);
}

.portal-nav-link.active {
  color: #ffffff;
  font-weight: 600;
}

.portal-nav-link.active::after {
  content: '';
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: 0;
  height: 4px;
  background: #ffffff;
  border-radius: 2px 2px 0 0;
}

.portal-capsules {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.capsule-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 32px;
  padding: 0 13px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.35);
  background: rgba(255, 255, 255, 0.16);
  color: #ffffff;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  white-space: nowrap;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.capsule-btn:hover {
  background: rgba(255, 255, 255, 0.28);
  border-color: rgba(255, 255, 255, 0.65);
}

.capsule-strong {
  background: rgba(255, 255, 255, 0.22);
}

.capsule-icon-btn {
  width: 32px;
  height: 32px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.35);
  background: rgba(255, 255, 255, 0.14);
  color: #ffffff;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.capsule-icon-btn:hover {
  background: rgba(255, 255, 255, 0.28);
}

.mobile-menu-btn {
  display: none;
  width: 36px;
  height: 36px;
  border-radius: 4px;
  border: 1px solid rgba(255, 255, 255, 0.4);
  background: rgba(255, 255, 255, 0.12);
  color: #ffffff;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}

.portal-mobile-drawer {
  display: none;
  background: #ffffff;
  color: var(--text-main);
  border-bottom: 1px solid var(--border);
  box-shadow: var(--shadow-md);
}

.drawer-inner {
  padding-top: 10px;
  padding-bottom: 14px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.drawer-link {
  padding: 10px 12px;
  border-radius: 4px;
  font-size: 14px;
  color: var(--text-body);
  display: flex;
  align-items: center;
  gap: 8px;
}

.drawer-link:hover {
  background: var(--brand-sky);
  color: var(--brand-blue);
}

.drawer-link.active {
  background: var(--brand-sky);
  color: var(--brand-blue);
  font-weight: 600;
}

.drawer-link.strong {
  color: var(--brand-blue);
  font-weight: 600;
}

.drawer-btn {
  border: none;
  background: transparent;
  text-align: left;
  cursor: pointer;
  width: 100%;
}

.drawer-btn.danger {
  color: var(--danger);
}

.drawer-divider {
  height: 1px;
  background: var(--border);
  margin: 6px 0;
}

@media (max-width: 1120px) {
  .portal-nav-link {
    padding: 0 9px;
    font-size: 13px;
  }
  .brand-school {
    font-size: 17px;
  }
  .brand-platform {
    font-size: 13px;
  }
}

.mobile-assistant {
  display: none;
  align-items: center;
  gap: 4px;
  padding: 6px 9px;
  border: 1px solid #ffffff66;
  border-radius: 5px;
  color: white;
  background: var(--brand-primary-hover);
  white-space: nowrap;
  cursor: pointer;
}

@media (max-width: 960px) {
  .mobile-assistant {
    display: inline-flex;
  }
  .portal-header-inner {
    height: 62px;
    gap: 10px;
  }
  .portal-nav,
  .capsule-btn,
  .capsule-icon-btn {
    display: none;
  }
  .mobile-menu-btn {
    display: inline-flex;
  }
  .portal-mobile-drawer {
    display: block;
  }
  .portal-brand {
    gap: 8px;
    overflow: hidden;
  }
  .brand-copy {
    gap: 6px;
    overflow: hidden;
  }
  .brand-school {
    font-size: 15px;
  }
  .brand-sep {
    height: 15px;
  }
  .brand-platform {
    font-size: 12px;
    overflow: hidden;
    text-overflow: ellipsis;
  }
}

@media (max-width: 520px) {
  .brand-copy {
    flex-direction: column;
    align-items: flex-start;
    gap: 1px;
    line-height: 1.15;
  }
  .brand-sep {
    display: none;
  }
  .brand-school {
    font-size: 14px;
  }
  .brand-platform {
    display: block;
    font-size: 11px;
    color: rgba(255, 255, 255, 0.9);
  }
}
</style>

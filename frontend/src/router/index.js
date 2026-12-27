import { createRouter, createWebHistory } from 'vue-router'
import { useAuth } from '@/stores/auth'
import { ROLE_MAP } from '@/constants/domain'

const routes = [
  {
    path: '/',
    name: 'home',
    component: () => import('@/views/HomeView.vue'),
    meta: { title: '首页 - 科研设备共享平台' }
  },
  {
    path: '/instruments',
    name: 'instruments',
    component: () => import('@/views/InstrumentsView.vue'),
    meta: { title: '仪器预约 - 科研设备共享平台' }
  },
  {
    path: '/instruments/:id',
    name: 'instrument-detail',
    component: () => import('@/views/InstrumentDetailView.vue'),
    meta: { title: '仪器详情 - 科研设备共享平台' }
  },
  {
    path: '/news',
    name: 'news',
    component: () => import('@/views/NewsView.vue'),
    meta: { title: '通知公告 - 大型科研仪器共享平台' }
  },
  {
    path: '/overview',
    name: 'overview',
    component: () => import('@/views/PortalOverviewView.vue'),
    meta: { title: '平台概况 - 大型科研仪器共享平台' }
  },
  {
    path: '/downloads',
    name: 'downloads',
    component: () => import('@/views/PortalDownloadsView.vue'),
    meta: { title: '文档下载 - 大型科研仪器共享平台' }
  },
  {
    path: '/guide',
    name: 'guide',
    component: () => import('@/views/GuideView.vue'),
    meta: { title: '使用指南 - 大型科研仪器共享平台' }
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/AuthView.vue'),
    meta: { title: '登录 - 科研设备共享平台', mode: 'login' }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/AuthView.vue'),
    meta: { title: '注册 - 科研设备共享平台', mode: 'register' }
  },
  {
    path: '/workspace',
    redirect: () => {
      const auth = useAuth()
      return auth.isAuthenticated.value ? ROLE_MAP[auth.role.value]?.home || '/' : '/login'
    }
  },
  {
    path: '/workspace/user',
    name: 'workspace-user',
    component: () => import('@/views/UserWorkspaceView.vue'),
    meta: { title: '个人工作台 - 科研设备共享平台', requiresAuth: true, roles: ['USER'] }
  },
  {
    path: '/workspace/unit',
    name: 'workspace-unit',
    component: () => import('@/views/UnitWorkspaceView.vue'),
    meta: { title: '单位工作台 - 科研设备共享平台', requiresAuth: true, roles: ['UNIT'] }
  },
  {
    path: '/workspace/admin',
    name: 'workspace-admin',
    component: () => import('@/views/AdminWorkspaceView.vue'),
    meta: { title: '主管工作台 - 科研设备共享平台', requiresAuth: true, roles: ['ADMIN'] }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('@/views/NotFoundView.vue'),
    meta: { title: '页面不存在 - 科研设备共享平台' }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.hash) return { el: to.hash, behavior: 'smooth' }
    return { top: 0 }
  }
})

router.beforeEach(async (to) => {
  const auth = useAuth()
  if (!auth.state.ready) {
    await auth.init()
  }

  if (to.meta.requiresAuth) {
    if (!auth.isAuthenticated.value) {
      return {
        path: '/login',
        query: { redirect: to.fullPath }
      }
    }
    if (Array.isArray(to.meta.roles) && !to.meta.roles.includes(auth.role.value)) {
      return {
        path: ROLE_MAP[auth.role.value]?.home || '/'
      }
    }
  }

  if ((to.path === '/login' || to.path === '/register') && auth.isAuthenticated.value) {
    return ROLE_MAP[auth.role.value]?.home || '/'
  }

  if (to.meta.title) {
    document.title = to.meta.title
  }
  return true
})

export default router

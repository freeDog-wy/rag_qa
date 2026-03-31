import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/login/index.vue'),
    meta: {
      noAuth: true
    }
  },
  {
    path: '/',
    redirect: '/knowledge'
  },
  {
    path: '/knowledge',
    name: 'knowledge',
    component: () => import('@/views/knowledge/index.vue'),
    meta: {
      requiresAuth: true
    }
  },
  {
    path: '/document/:kbId',
    name: 'document',
    component: () => import('@/views/document/index.vue'),
    meta: {
      requiresAuth: true
    }
  },
  {
    path: '/chat/:kbId',
    name: 'chat',
    component: () => import('@/views/chat/index.vue'),
    meta: {
      requiresAuth: true
    }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token')
  if (to.meta.requiresAuth && !token) {
    next('/login')
  } else if (to.path === '/login' && token) {
    next('/knowledge')
  } else {
    next()
  }
})

export default router

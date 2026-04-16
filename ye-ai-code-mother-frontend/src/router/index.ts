import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '@/views/HomeView.vue'
import UserLogin from '@/views/user/UserLogin.vue'
import UserRegister from '@/views/user/UserRegister.vue'
import UserManange from '@/views/admin/UserManange.vue'
import AppManage from '@/views/admin/AppManage.vue'
import AppEdit from '@/views/admin/AppEdit.vue'
import AppChatView from '@/views/app/AppChatView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      name: 'home',
      component: HomeView,
    },
    {
      path: '/user/userLogin',
      name: '用户登录',
      component: UserLogin,
    },
    {
      path: '/user/userRegister',
      name: '用户注册',
      component: UserRegister,
    },
    {
      path: '/admin/UserManange',
      name: '用户管理',
      component: UserManange,
    },
    {
      path: '/admin/AppManage',
      name: '应用管理',
      component: AppManage,
    },
    {
      path: '/admin/app/edit',
      name: '编辑应用',
      component: AppEdit,
    },
    {
      path: '/app/chat/:id',
      name: '应用对话',
      component: AppChatView,
    },
  ],
})

export default router

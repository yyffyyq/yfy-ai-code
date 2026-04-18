<script setup lang="ts">
import { ref, reactive, onMounted, computed } from 'vue'
import { message } from 'ant-design-vue'
import {
  listMyAppVoByPage,
  listAppVoByPage,
  addApp,
} from '@/api/appController'
import { UploadOutlined, BulbOutlined } from '@ant-design/icons-vue'
import { useRouter } from 'vue-router'
import { userLoginUserStore } from '@/stores/loginUser'

const router = useRouter()
const loginUserStore = userLoginUserStore()

// 判断是否已登录
const isLoggedIn = computed(() => !!loginUserStore.loginUser.id)

// 用户提示词输入
const promptInput = ref('')

// 快速开始标签
const quickTags = ref([
  '一个个人博客网站',
  '企业网站',
  '电商运营后台',
  '暗黑话题社区',
])

// 我的应用分页数据
const myAppsLoading = ref(false)
const myAppsPagination = reactive({
  current: 1,
  pageSize: 6,
  total: 0,
})
const myAppsList = ref<API.AppVO[]>([])

// 精选应用分页数据
const featuredAppsLoading = ref(false)
const featuredAppsPagination = reactive({
  current: 1,
  pageSize: 6,
  total: 0,
})
const featuredAppsList = ref<API.AppVO[]>([])

// 加载我的应用列表
const loadMyApps = async () => {
  try {
    myAppsLoading.value = true
    const res = await listMyAppVoByPage({
      pageNum: myAppsPagination.current,
      pageSize: myAppsPagination.pageSize,
    })
    if (res.data.code === 0 && res.data.data) {
      myAppsList.value = res.data.data.records || []
      myAppsPagination.total = res.data.data.totalRow || 0
    }
  } catch (error) {
    message.error('加载我的应用失败')
  } finally {
    myAppsLoading.value = false
  }
}

// 加载精选应用列表
const loadFeaturedApps = async () => {
  try {
    featuredAppsLoading.value = true
    const res = await listAppVoByPage({
      pageNum: featuredAppsPagination.current,
      pageSize: featuredAppsPagination.pageSize,
    })
    if (res.data.code === 0 && res.data.data) {
      featuredAppsList.value = res.data.data.records || []
      featuredAppsPagination.total = res.data.data.totalRow || 0
    }
  } catch (error) {
    message.error('加载精选应用失败')
  } finally {
    featuredAppsLoading.value = false
  }
}

// 提交提示词创建应用
const handleSubmitPrompt = async () => {
  // 检查是否登录
  if (!isLoggedIn.value) {
    message.warning('请先登录')
    router.push('/user/userLogin')
    return
  }

  if (!promptInput.value.trim()) {
    message.warning('请输入提示词')
    return
  }

  try {
    const res = await addApp({
      initPrompt: promptInput.value,
    })
    if (res.data.code === 0 && res.data.data) {
      message.success('应用创建成功')
      const rawAppId = res.data.data
      const appId = String(rawAppId)
      console.log('[HomeView] Raw appId from API:', rawAppId, typeof rawAppId)
      console.log('[HomeView] String appId for URL:', appId)
      promptInput.value = ''
      // 跳转到对话页面
      router.push(`/app/chat/${appId}`)
    } else {
      message.error('创建失败：' + res.data.message)
    }
  } catch (error) {
    message.error('创建失败')
  }
}

// 点击快速标签
const handleQuickTagClick = (tag: string) => {
  promptInput.value = `使用 NoCode 创建一个${tag}`
}

// 我的应用分页变化
const handleMyAppsPageChange = (page: number) => {
  myAppsPagination.current = page
  loadMyApps()
}

// 精选应用分页变化
const handleFeaturedAppsPageChange = (page: number) => {
  featuredAppsPagination.current = page
  loadFeaturedApps()
}

// 计算时间差
const getTimeAgo = (timeStr?: string) => {
  if (!timeStr) return '未知时间'
  const now = new Date()
  const time = new Date(timeStr)
  const diff = now.getTime() - time.getTime()
  const minutes = Math.floor(diff / 60000)
  const hours = Math.floor(diff / 3600000)
  const days = Math.floor(diff / 86400000)
  const weeks = Math.floor(days / 7)

  if (minutes < 60) return `${minutes}分钟前`
  if (hours < 24) return `${hours}小时前`
  if (days < 7) return `${days}天前`
  if (weeks < 4) return `${weeks}周前`
  return `${Math.floor(days / 30)}个月前`
}

// 页面挂载时加载数据
onMounted(() => {
  // 只有登录后才加载我的应用
  if (isLoggedIn.value) {
    loadMyApps()
  }
  loadFeaturedApps()
})
</script>

<template>
  <div class="home-container">
    <!-- Hero Section -->
    <div class="hero-section">
      <div class="hero-content">
        <div class="hero-title">
          <span>一句话</span>
          <img src="@/assets/log.png" alt="logo" class="title-logo" />
          <span>呈所想</span>
        </div>
        <div class="hero-subtitle">与 AI 对话轻松创建应用和网站</div>

        <!-- Prompt Input Box -->
        <div class="prompt-container">
          <a-textarea
            v-model:value="promptInput"
            class="prompt-input"
            :auto-size="{ minRows: 4, maxRows: 8 }"
            placeholder="使用 NoCode 创建一个高效的小工具,帮我计算......"
          />
          <div class="prompt-actions">
            <div class="prompt-buttons">
              <a-button class="action-btn">
                <upload-outlined />
                上传
              </a-button>
              <a-button class="action-btn">
                <bulb-outlined />
                优化
              </a-button>
            </div>
            <a-button
              type="primary"
              class="submit-btn"
              :disabled="!promptInput.trim()"
              @click="handleSubmitPrompt"
            >
              <template #icon>
                <svg
                  viewBox="0 0 24 24"
                  width="20"
                  height="20"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="2.5"
                >
                  <path d="M12 19V5M5 12l7-7 7 7" />
                </svg>
              </template>
            </a-button>
          </div>
        </div>

        <!-- Quick Start Tags -->
        <div class="quick-tags">
          <a-button
            v-for="tag in quickTags"
            :key="tag"
            class="tag-btn"
            @click="handleQuickTagClick(tag)"
          >
            {{ tag }}
          </a-button>
        </div>
      </div>
    </div>

    <!-- My Works Section -->
    <div class="section-container" v-if="isLoggedIn">
      <div class="section-content">
        <h2 class="section-title">我的作品</h2>
        <a-spin :spinning="myAppsLoading">
          <div class="apps-grid">
            <div
              v-for="app in myAppsList"
              :key="app.id"
              class="app-card"
              @click="router.push(`/app/chat/${String(app.id)}`)"
            >
              <div class="app-preview">
                <img
                  v-if="app.cover"
                  :src="app.cover"
                  :alt="app.appName"
                  class="app-cover"
                />
                <div v-else class="app-cover-placeholder">
                  <div class="placeholder-mockup">
                    <div class="mockup-header">
                      <div class="mockup-dot"></div>
                      <div class="mockup-bar"></div>
                    </div>
                    <div class="mockup-body">
                      <div class="mockup-sidebar">
                        <div class="mockup-icon"></div>
                        <div class="mockup-line"></div>
                        <div class="mockup-line"></div>
                      </div>
                      <div class="mockup-content">
                        <div class="mockup-line long"></div>
                        <div class="mockup-line"></div>
                        <div class="mockup-line medium"></div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
              <div class="app-info">
                <h3 class="app-name">{{ app.appName || '未命名应用' }}</h3>
                <p class="app-time">创建于 {{ getTimeAgo(app.createTime) }}</p>
              </div>
            </div>
          </div>
        </a-spin>
        <div class="pagination-wrapper" v-if="myAppsPagination.total > myAppsPagination.pageSize">
          <a-pagination
            v-model:current="myAppsPagination.current"
            :total="myAppsPagination.total"
            :page-size="myAppsPagination.pageSize"
            :show-size-changer="false"
            @change="handleMyAppsPageChange"
          />
        </div>
      </div>
    </div>

    <!-- Featured Cases Section -->
    <div class="section-container">
      <div class="section-content">
        <h2 class="section-title">精选案例</h2>
        <a-spin :spinning="featuredAppsLoading">
          <div class="apps-grid">
            <div
              v-for="app in featuredAppsList"
              :key="app.id"
              class="app-card featured-card"
              @click="router.push(`/app/chat/${String(app.id)}`)"
            >
              <div class="app-preview">
                <img
                  v-if="app.cover"
                  :src="app.cover"
                  :alt="app.appName"
                  class="app-cover"
                />
                <div v-else class="app-cover-placeholder">
                  <div class="placeholder-mockup featured-mockup">
                    <div class="mockup-header">
                      <div class="mockup-title"></div>
                      <div class="mockup-badge"></div>
                    </div>
                    <div class="mockup-content-area">
                      <div class="mockup-image"></div>
                      <div class="mockup-text">
                        <div class="mockup-line long"></div>
                        <div class="mockup-line"></div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
              <div class="app-info">
                <div class="app-header">
                  <h3 class="app-name">{{ app.appName || '未命名应用' }}</h3>
                  <span class="app-type-tag">
                    {{ app.codeGenType || '应用' }}
                  </span>
                </div>
                <div class="app-author">
                  <a-avatar
                    v-if="app.user?.userAvatar"
                    :src="app.user.userAvatar"
                    :size="24"
                  />
                  <a-avatar v-else :size="24" style="background: #667eea">
                    {{ app.user?.userName?.charAt(0) || 'N' }}
                  </a-avatar>
                  <span class="author-name">{{ app.user?.userName || 'NoCode 官方' }}</span>
                </div>
              </div>
            </div>
          </div>
        </a-spin>
        <div
          class="pagination-wrapper"
          v-if="featuredAppsPagination.total > featuredAppsPagination.pageSize"
        >
          <a-pagination
            v-model:current="featuredAppsPagination.current"
            :total="featuredAppsPagination.total"
            :page-size="featuredAppsPagination.pageSize"
            :show-size-changer="false"
            @change="handleFeaturedAppsPageChange"
          />
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.home-container {
  min-height: 100vh;
  background: linear-gradient(180deg, #fafbfc 0%, #e8f5f7 40%, #b8e6f0 100%);
}

/* Hero Section */
.hero-section {
  width: 100%;
  padding: 80px 20px 60px;
  background: linear-gradient(180deg, #fafbfc 0%, #e8f5f7 100%);
}

.hero-content {
  max-width: 900px;
  margin: 0 auto;
  text-align: center;
}

.hero-title {
  font-size: 64px;
  font-weight: bold;
  color: #1a1a1a;
  margin-bottom: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 20px;
  letter-spacing: 2px;
}

.title-logo {
  width: 56px;
  height: 56px;
  object-fit: contain;
}

.hero-subtitle {
  font-size: 20px;
  color: #666;
  margin-bottom: 48px;
  font-weight: 400;
}

/* Prompt Input */
.prompt-container {
  background: white;
  border-radius: 24px;
  padding: 24px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.08);
  margin-bottom: 32px;
  position: relative;
  border: 1px solid rgba(0, 0, 0, 0.04);
}

.prompt-input {
  border: none !important;
  box-shadow: none !important;
  font-size: 18px;
  line-height: 1.6;
  resize: none;
  color: #333;
}

.prompt-input :deep(textarea) {
  border: none !important;
  box-shadow: none !important;
  min-height: 120px;
}

.prompt-input :deep(textarea::placeholder) {
  color: #b0b8c4;
}

.prompt-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid #f0f2f5;
}

.prompt-buttons {
  display: flex;
  gap: 12px;
}

.action-btn {
  background: #f5f7fa;
  border: none;
  border-radius: 20px;
  padding: 8px 20px;
  color: #666;
  font-size: 14px;
  transition: all 0.3s;
}

.action-btn:hover {
  background: #e8eaed;
  color: #333;
}

.submit-btn {
  width: 48px;
  height: 48px;
  border-radius: 50%;
  background: #b0b8c4;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.3s;
}

.submit-btn:not([disabled]) {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.3);
}

.submit-btn:not([disabled]):hover {
  transform: scale(1.05);
  box-shadow: 0 6px 16px rgba(102, 126, 234, 0.4);
}

.submit-btn[disabled] {
  cursor: not-allowed;
  opacity: 0.6;
}

/* Quick Tags */
.quick-tags {
  display: flex;
  gap: 12px;
  justify-content: center;
  flex-wrap: wrap;
}

.tag-btn {
  background: rgba(255, 255, 255, 0.95);
  border: 1px solid #e0e4e8;
  border-radius: 20px;
  padding: 10px 24px;
  color: #555;
  font-size: 15px;
  transition: all 0.3s;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
}

.tag-btn:hover {
  background: white;
  border-color: #667eea;
  color: #667eea;
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.2);
}

/* Section Container */
.section-container {
  width: 100%;
  padding: 0 20px 60px;
}

.section-content {
  max-width: 1200px;
  margin: 0 auto;
  background: white;
  border-radius: 24px;
  padding: 48px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.06);
  border: 1px solid rgba(0, 0, 0, 0.04);
}

.section-title {
  font-size: 32px;
  font-weight: bold;
  color: #1a1a1a;
  margin: 0 0 32px 0;
  letter-spacing: 1px;
}

/* Apps Grid */
.apps-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 24px;
  margin-bottom: 32px;
}

.app-card {
  background: white;
  border-radius: 16px;
  overflow: hidden;
  border: 1px solid #e8eaed;
  transition: all 0.3s cubic-bezier(0.4, 0, 0.2, 1);
  cursor: pointer;
}

.app-card:hover {
  transform: translateY(-4px);
  box-shadow: 0 12px 32px rgba(0, 0, 0, 0.12);
  border-color: #667eea;
}

.app-preview {
  width: 100%;
  height: 220px;
  overflow: hidden;
  background: #f8f9fa;
  position: relative;
}

.app-cover {
  width: 100%;
  height: 100%;
  object-fit: cover;
  transition: transform 0.3s;
}

.app-card:hover .app-cover {
  transform: scale(1.05);
}

.app-cover-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #f8f9fa 0%, #e9ecef 100%);
  padding: 16px;
}

.placeholder-mockup {
  width: 100%;
  height: 100%;
  background: white;
  border-radius: 8px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
  overflow: hidden;
}

.mockup-header {
  height: 32px;
  background: #f0f2f5;
  display: flex;
  align-items: center;
  padding: 0 12px;
  gap: 8px;
}

.mockup-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #d0d5dd;
}

.mockup-bar {
  flex: 1;
  height: 6px;
  background: #e0e4e8;
  border-radius: 3px;
}

.mockup-body {
  display: flex;
  height: calc(100% - 32px);
  padding: 12px;
  gap: 12px;
}

.mockup-sidebar {
  width: 60px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.mockup-icon {
  width: 32px;
  height: 32px;
  border-radius: 6px;
  background: #e8eaed;
}

.mockup-line {
  height: 6px;
  background: #f0f2f5;
  border-radius: 3px;
}

.mockup-line.long {
  width: 100%;
}

.mockup-line.medium {
  width: 70%;
}

.mockup-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

/* Featured Card Mockup */
.featured-mockup .mockup-header {
  justify-content: space-between;
  padding: 0 16px;
}

.mockup-title {
  width: 100px;
  height: 8px;
  background: #d0d5dd;
  border-radius: 4px;
}

.mockup-badge {
  width: 40px;
  height: 16px;
  background: #667eea;
  border-radius: 8px;
  opacity: 0.6;
}

.mockup-content-area {
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.mockup-image {
  width: 100%;
  height: 80px;
  background: linear-gradient(135deg, #e8eaed 0%, #f0f2f5 100%);
  border-radius: 6px;
}

.mockup-text {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.app-info {
  padding: 20px;
}

.app-name {
  font-size: 18px;
  font-weight: 600;
  color: #1a1a1a;
  margin: 0 0 8px 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-time {
  font-size: 14px;
  color: #8b95a5;
  margin: 0;
  font-weight: 400;
}

/* Featured Card Styles */
.featured-card .app-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
  gap: 8px;
}

.app-type-tag {
  background: #f0f2f5;
  color: #666;
  padding: 4px 12px;
  border-radius: 12px;
  font-size: 12px;
  white-space: nowrap;
  font-weight: 500;
}

.app-author {
  display: flex;
  align-items: center;
  gap: 8px;
}

.author-name {
  font-size: 14px;
  color: #666;
  font-weight: 400;
}

/* Pagination */
.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 32px;
}

/* Responsive Design */
@media (max-width: 1200px) {
  .apps-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 768px) {
  .hero-section {
    padding: 60px 16px 40px;
  }

  .hero-title {
    font-size: 40px;
    gap: 12px;
  }

  .title-logo {
    width: 40px;
    height: 40px;
  }

  .hero-subtitle {
    font-size: 16px;
    margin-bottom: 32px;
  }

  .prompt-container {
    padding: 16px;
    border-radius: 16px;
  }

  .prompt-input {
    font-size: 16px;
  }

  .prompt-input :deep(textarea) {
    min-height: 80px;
  }

  .section-container {
    padding: 0 16px 40px;
  }

  .section-content {
    padding: 24px;
    border-radius: 16px;
  }

  .section-title {
    font-size: 24px;
    margin-bottom: 24px;
  }

  .apps-grid {
    grid-template-columns: 1fr;
    gap: 16px;
  }

  .app-preview {
    height: 180px;
  }

  .quick-tags {
    gap: 8px;
  }

  .tag-btn {
    padding: 8px 16px;
    font-size: 14px;
  }
}

@media (max-width: 480px) {
  .hero-title {
    font-size: 32px;
  }

  .prompt-actions {
    flex-direction: column;
    gap: 12px;
  }

  .prompt-buttons {
    width: 100%;
    justify-content: space-between;
  }

  .submit-btn {
    width: 100%;
    border-radius: 24px;
  }
}
</style>

<script setup lang="ts">
import { ref, reactive, onMounted, nextTick, watch } from 'vue'
import { message } from 'ant-design-vue'
import { useRoute, useRouter } from 'vue-router'
import {
  getAppVoById,
  deloyApp,
} from '@/api/appController'
import {
  RocketOutlined,
  SendOutlined,
  UploadOutlined,
  EditOutlined,
  BulbOutlined,
} from '@ant-design/icons-vue'

const route = useRoute()
const router = useRouter()
const appId = route.params.id as string

// Debug logging
console.log('[AppChatView] Route params:', route.params)
console.log('[AppChatView] appId from route:', appId, typeof appId)
console.log('[AppChatView] Full URL:', window.location.href)

// 应用信息
const appInfo = ref<API.AppVO>({})
const loading = ref(false)

// 消息列表
interface Message {
  id: string
  role: 'user' | 'assistant'
  content: string
  timestamp: Date
}

const messages = ref<Message[]>([])
const inputMessage = ref('')
const sending = ref(false)
const generating = ref(false)

// 网页预览
const previewUrl = ref('')
const showPreview = ref(false)
const deployed = ref(false)

// 消息区域引用
const messagesContainerRef = ref<HTMLElement>()

// 加载应用详情
const loadAppDetail = async () => {
  if (!appId) {
    message.error('应用ID不存在')
    return
  }
  try {
    loading.value = true
    const res = await getAppVoById({ id: String(appId) })
    if (res.data.code === 0 && res.data.data) {
      appInfo.value = res.data.data
      // 如果应用已部署，显示预览
      if (res.data.data.deployKey) {
        previewUrl.value = `http://localhost:8989/api/static/${res.data.data.deployKey}/`
        showPreview.value = true
        deployed.value = true
      }
      // 初始提示词不再自动发送，需要用户手动点击发送按钮
      // if (appInfo.value.initPrompt) {
      //   await autoSendInitPrompt()
      // }
    } else {
      message.error('获取应用详情失败')
    }
  } catch (error) {
    message.error('获取应用详情失败' + error)
  } finally {
    loading.value = false
  }
}

// 自动发送初始提示词
const autoSendInitPrompt = async () => {
  if (!appInfo.value.initPrompt) return

  // 添加用户消息
  const userMessage: Message = {
    id: Date.now().toString(),
    role: 'user',
    content: appInfo.value.initPrompt,
    timestamp: new Date(),
  }
  messages.value.push(userMessage)

  // 调用SSE接口
  await callGenerateApi(appInfo.value.initPrompt)
}

// 调用生成接口（SSE）
const callGenerateApi = async (userMessage: string) => {
  generating.value = true
  showPreview.value = false

  // 添加AI消息占位
  const aiMessageId = (Date.now() + 1).toString()
  const aiMessage: Message = {
    id: aiMessageId,
    role: 'assistant',
    content: '',
    timestamp: new Date(),
  }
  messages.value.push(aiMessage)

  try {
    const response = await fetch(
      `http://localhost:8989/api/app/chat/generate/code?appId=${String(appId)}&usermessage=${encodeURIComponent(userMessage)}`,
      {
        method: 'GET',
        credentials: 'include',
      }
    )

    if (!response.ok) {
      throw new Error('请求失败')
    }

    const reader = response.body?.getReader()
    const decoder = new TextDecoder()

    if (!reader) {
      throw new Error('无法读取响应')
    }

    let fullContent = ''

    while (true) {
      const { done, value } = await reader.read()
      if (done) break

      const chunk = decoder.decode(value, { stream: true })
      const lines = chunk.split('\n')

      // 流式输出效果

      for (const line of lines) {
        if (line.startsWith('data:')) {
          const data = line.slice(5).trim()
          if (data && data !== '[DONE]') {
            try {
              const parsed = JSON.parse(data)
              // 优先使用 'd' 字段（后端流式数据格式），其次使用 'content' 字段
              const content = parsed.d !== undefined ? parsed.d : parsed.content
              if (content !== undefined) {
                fullContent += content
                // 更新消息内容
                const msg = messages.value.find((m) => m.id === aiMessageId)
                if (msg) {
                  msg.content = fullContent
                }
                scrollToBottom()
              }
            } catch (e) {
              // 如果不是JSON，直接追加
              fullContent += data
              const msg = messages.value.find((m) => m.id === aiMessageId)
              if (msg) {
                msg.content = fullContent
              }
              scrollToBottom()
            }
          }
        }
      }
    }

    // 生成完成，显示预览
    showPreview.value = true
  } catch (error) {
    message.error('生成失败')
    const msg = messages.value.find((m) => m.id === aiMessageId)
    if (msg) {
      msg.content = '生成失败，请重试'
    }
  } finally {
    generating.value = false
    scrollToBottom()
  }
}

// 发送消息
const handleSendMessage = async () => {
  if (!inputMessage.value.trim() || sending.value || generating.value) return

  const content = inputMessage.value.trim()
  inputMessage.value = ''

  // 添加用户消息
  const userMessage: Message = {
    id: Date.now().toString(),
    role: 'user',
    content: content,
    timestamp: new Date(),
  }
  messages.value.push(userMessage)

  scrollToBottom()

  // 调用生成接口
  await callGenerateApi(content)
}

// 滚动到底部
const scrollToBottom = () => {
  nextTick(() => {
    if (messagesContainerRef.value) {
      messagesContainerRef.value.scrollTop = messagesContainerRef.value.scrollHeight
    }
  })
}

// 部署应用
const handleDeploy = async () => {
  try {
    const res = await deloyApp({ appId: String(appId) })
    if (res.data.code === 0 && res.data.data) {
      message.success('部署成功')
      previewUrl.value = res.data.data
      showPreview.value = true
      deployed.value = true
    } else {
      message.error('部署失败：' + res.data.message)
    }
  } catch (error) {
    message.error('部署失败')
  }
}

// 格式化时间
const formatTime = (date: Date) => {
  return date.toLocaleTimeString('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
  })
}

onMounted(() => {
  loadAppDetail()
})
</script>

<template>
  <div class="chat-view-container">
    <!-- 顶部栏 -->
    <div class="chat-header">
      <div class="header-left">
        <img src="@/assets/log.png" alt="logo" class="header-logo" />
        <span class="app-name">{{ appInfo.appName || '未命名应用' }}</span>
      </div>
      <a-button
        type="primary"
        class="deploy-btn"
        :loading="generating"
        @click="handleDeploy"
      >
        <template #icon>
          <RocketOutlined />
        </template>
        部署
      </a-button>
    </div>

    <!-- 核心内容区域 -->
    <div class="chat-content">
      <!-- 左侧对话区域 -->
      <div class="chat-panel">
        <!-- 消息区域 -->
        <div ref="messagesContainerRef" class="messages-container">
          <div
            v-for="msg in messages"
            :key="msg.id"
            class="message-wrapper"
            :class="{ 'user-message': msg.role === 'user', 'ai-message': msg.role === 'assistant' }"
          >
            <div class="message-content">
              <div class="message-avatar">
                <img
                  v-if="msg.role === 'assistant'"
                  src="@/assets/log.png"
                  alt="AI"
                  class="avatar-img"
                />
                <a-avatar v-else style="background: #667eea">
                  {{ appInfo.user?.userName?.charAt(0) || 'U' }}
                </a-avatar>
              </div>
              <div class="message-body">
                <div class="message-text" v-html="msg.content.replace(/\n/g, '<br>')"></div>
                <div class="message-time">{{ formatTime(msg.timestamp) }}</div>
              </div>
            </div>
          </div>
          <div v-if="generating" class="message-wrapper ai-message">
            <div class="message-content">
              <div class="message-avatar">
                <img src="@/assets/log.png" alt="AI" class="avatar-img" />
              </div>
              <div class="message-body">
                <div class="typing-indicator">
                  <span></span>
                  <span></span>
                  <span></span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- 输入框区域 -->
        <div class="input-container">
          <div class="input-wrapper">
            <a-textarea
              v-model:value="inputMessage"
              class="message-input"
              :auto-size="{ minRows: 3, maxRows: 6 }"
              placeholder="描述越详细，页面越具体，可以一步一步完善生成效果"
              @pressEnter.prevent="handleSendMessage"
            />
            <div class="input-actions">
              <div class="input-buttons">
                <a-button class="input-btn">
                  <UploadOutlined />
                  上传
                </a-button>
                <a-button class="input-btn">
                  <EditOutlined />
                  编辑
                </a-button>
                <a-button class="input-btn">
                  <BulbOutlined />
                  优化
                </a-button>
              </div>
              <a-button
                type="primary"
                class="send-btn"
                :disabled="!inputMessage.trim() || generating"
                @click="handleSendMessage"
              >
                <SendOutlined />
              </a-button>
            </div>
          </div>
        </div>
      </div>

      <!-- 右侧预览区域 -->
      <div v-if="showPreview" class="preview-panel">
        <div class="preview-header">
          <span class="preview-title">生成后的网页展示</span>
        </div>
        <div class="preview-content">
          <iframe
            v-if="previewUrl"
            :src="previewUrl"
            class="preview-iframe"
            sandbox="allow-scripts allow-same-origin allow-forms"
          ></iframe>
          <div v-else class="preview-placeholder">
            <img src="@/assets/log.png" alt="placeholder" class="placeholder-img" />
            <p>网页预览区域</p>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.chat-view-container {
  height: calc(100vh - 64px);
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #fafbfc 0%, #e8f5f7 40%, #b8e6f0 100%);
  width: 100%;
  overflow: hidden;
}

/* 顶部栏 */
.chat-header {
  height: 64px;
  background: rgba(255, 255, 255, 0.95);
  backdrop-filter: blur(10px);
  border-bottom: 1px solid rgba(0, 0, 0, 0.04);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  margin: 8px 8px 0;
  border-radius: 16px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.06);
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.header-logo {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  object-fit: contain;
}

.app-name {
  font-size: 18px;
  font-weight: 600;
  color: #1a1a1a;
  letter-spacing: 0.5px;
}

.deploy-btn {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border: none;
  border-radius: 24px;
  padding: 0 24px;
  height: 40px;
  font-size: 14px;
  font-weight: 500;
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.3);
  transition: all 0.3s;
}

.deploy-btn:hover {
  transform: scale(1.02);
  box-shadow: 0 6px 16px rgba(102, 126, 234, 0.4);
}

/* 核心内容区域 */
.chat-content {
  flex: 1;
  display: flex;
  overflow: hidden;
  padding: 8px;
  gap: 8px;
}

/* 左侧对话区域 */
.chat-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 320px;
  max-width: 60%;
  background: white;
  border-radius: 16px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.06);
  border: 1px solid rgba(0, 0, 0, 0.04);
  overflow: hidden;
}

/* 消息区域 */
.messages-container {
  flex: 1;
  overflow-y: auto;
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.message-wrapper {
  display: flex;
}

.message-wrapper.user-message {
  justify-content: flex-end;
}

.message-wrapper.ai-message {
  justify-content: flex-start;
}

.message-content {
  display: flex;
  gap: 12px;
  max-width: 80%;
}

.user-message .message-content {
  flex-direction: row-reverse;
}

.message-avatar {
  flex-shrink: 0;
}

.avatar-img {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  object-fit: contain;
}

.message-body {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.user-message .message-body {
  align-items: flex-end;
}

.ai-message .message-body {
  align-items: flex-start;
}

.message-text {
  padding: 14px 18px;
  border-radius: 18px;
  font-size: 15px;
  line-height: 1.7;
  word-break: break-word;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
}

.user-message .message-text {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
  border-bottom-right-radius: 6px;
}

.ai-message .message-text {
  background: linear-gradient(135deg, #f8f9fa 0%, #e9ecef 100%);
  color: #333;
  border-bottom-left-radius: 6px;
}

.message-time {
  font-size: 12px;
  color: #8b95a5;
  font-weight: 400;
}

/* 打字动画 */
.typing-indicator {
  display: flex;
  gap: 6px;
  padding: 18px;
  background: linear-gradient(135deg, #f8f9fa 0%, #e9ecef 100%);
  border-radius: 18px;
  border-bottom-left-radius: 6px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.04);
}

.typing-indicator span {
  width: 8px;
  height: 8px;
  background: #999;
  border-radius: 50%;
  animation: typing 1.4s infinite ease-in-out both;
}

.typing-indicator span:nth-child(1) {
  animation-delay: -0.32s;
}

.typing-indicator span:nth-child(2) {
  animation-delay: -0.16s;
}

@keyframes typing {
  0%,
  80%,
  100% {
    transform: scale(0);
  }
  40% {
    transform: scale(1);
  }
}

/* 输入框区域 */
.input-container {
  padding: 20px 24px;
  border-top: 1px solid #f0f2f5;
  background: white;
}

.input-wrapper {
  background: #f5f7fa;
  border-radius: 20px;
  padding: 20px;
}

.message-input {
  border: none !important;
  background: transparent !important;
  box-shadow: none !important;
  font-size: 15px;
  resize: none;
  color: #333;
}

.message-input :deep(textarea) {
  border: none !important;
  box-shadow: none !important;
  background: transparent !important;
}

.message-input :deep(textarea::placeholder) {
  color: #b0b8c4;
}

.input-actions {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 12px;
}

.input-buttons {
  display: flex;
  gap: 8px;
}

.input-btn {
  background: transparent;
  border: none;
  color: #666;
  font-size: 14px;
  padding: 6px 14px;
  border-radius: 12px;
  transition: all 0.3s;
}

.input-btn:hover {
  background: #e8eaed;
  color: #333;
}

.send-btn {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.3);
  transition: all 0.3s;
}

.send-btn:not([disabled]):hover {
  transform: scale(1.05);
  box-shadow: 0 6px 16px rgba(102, 126, 234, 0.4);
}

.send-btn[disabled] {
  background: #b0b8c4;
  opacity: 0.6;
}

/* 右侧预览区域 */
.preview-panel {
  flex: 1.2;
  display: flex;
  flex-direction: column;
  background: white;
  border-radius: 16px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.06);
  border: 1px solid rgba(0, 0, 0, 0.04);
  min-width: 320px;
  overflow: hidden;
}

.preview-header {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: white;
  border-bottom: 1px solid #f0f2f5;
}

.preview-title {
  font-size: 15px;
  color: #667eea;
  font-weight: 500;
  letter-spacing: 0.5px;
}

.preview-content {
  flex: 1;
  padding: 20px;
  overflow: hidden;
  background: linear-gradient(135deg, #f8f9fa 0%, #e9ecef 100%);
}

.preview-iframe {
  width: 100%;
  height: 100%;
  border: none;
  border-radius: 12px;
  background: white;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
}

.preview-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  background: white;
  border-radius: 12px;
  color: #8b95a5;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
}

.placeholder-img {
  width: 72px;
  height: 72px;
  margin-bottom: 20px;
  opacity: 0.4;
}

/* 响应式设计 */
@media (max-width: 1024px) {
  .chat-panel {
    max-width: 100%;
  }

  .preview-panel {
    display: none;
  }
}
</style>

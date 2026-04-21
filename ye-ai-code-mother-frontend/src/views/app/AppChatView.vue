<script setup lang="ts">
import { ref, reactive, onMounted, onUnmounted, nextTick, watch } from 'vue'
import { message } from 'ant-design-vue'
import { useRoute, useRouter } from 'vue-router'
import { marked } from 'marked'
import {
  getAppVoById,
  deloyApp,
  chatToGenerate,
} from '@/api/appController'
import {
  RocketOutlined,
  SendOutlined,
  UploadOutlined,
  EditOutlined,
  BulbOutlined,
  PauseOutlined,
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

// 用于取消生成请求
const abortController = ref<AbortController | null>(null)
const eventSourceRef = ref<EventSource | null>(null)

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
        previewUrl.value = `http://localhost/${res.data.data.deployKey}/`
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

// todo 这一块内容可以学习一下
// 生成代码 - 使用 EventSource 处理流式响应
const generateCode = async (userMessage: string, aiMessageIndex: number) => {
  return new Promise<void>((resolve) => {
    let streamCompleted = false
    let fullContent = ''

    const baseURL = 'http://localhost:8989/api'

    const params = new URLSearchParams({
      appId: appId || '',
      usermessage: userMessage,
    })

    const url = `${baseURL}/app/chat/generate/code?${params}`

    // 创建 EventSource 连接
    const es = new EventSource(url, {
      withCredentials: true,
    })
    eventSourceRef.value = es

    const cleanup = () => {
      if (streamCompleted) return
      streamCompleted = true
      generating.value = false
      es.close()
      eventSourceRef.value = null
      resolve()
    }

    // 处理接收到的消息
    es.onmessage = function (event) {
      if (streamCompleted) return

      try {
        // 解析JSON包装的数据
        const parsed = JSON.parse(event.data)
        const content = parsed.d

        // 拼接内容
        if (content !== undefined && content !== null) {
          fullContent += content
          messages.value[aiMessageIndex]!.content = fullContent
          scrollToBottom()
        }
      } catch (error) {
        console.error('解析消息失败:', error)
      }
    }

    // 处理done事件
    es.addEventListener('done', function () {
      if (streamCompleted) return

      cleanup()

      // 延迟部署，确保后端已完成处理
      setTimeout(() => {
        handleDeploy()
      }, 1000)
    })

    // 处理错误
    es.onerror = function () {
      if (streamCompleted || !generating.value) return

      cleanup()

      if (!fullContent) {
        messages.value[aiMessageIndex]!.content = '抱歉，生成过程中出现了错误，请重试。'
        message.error('生成失败，请重试')
      }
    }
  })
}


// 调用生成接口（SSE 流式输出）
const callGenerateApi = async (userMessage: string) => {
  generating.value = true
  showPreview.value = false

  // 添加AI消息占位
  const aiMessage: Message = {
    id: (Date.now() + 1).toString(),
    role: 'assistant',
    content: '',
    timestamp: new Date(),
  }
  messages.value.push(aiMessage)

  const aiMessageIndex = messages.value.length - 1

  try {
    await generateCode(userMessage, aiMessageIndex)
  } catch (error) {
    console.error('生成异常:', error)
    generating.value = false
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

// 停止生成
const handleStopGenerate = () => {
  generating.value = false
  if (eventSourceRef.value) {
    eventSourceRef.value.close()
    eventSourceRef.value = null
  }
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
      // 添加时间戳参数清除 iframe 缓存
      const url = res.data.data
      const separator = url.includes('?') ? '&' : '?'
      previewUrl.value = url + separator + '_t=' + Date.now()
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

// 渲染 Markdown
const renderMarkdown = (content: string): string => {
  if (!content) return ''
  return marked.parse(content, { async: false }) as string
}

onMounted(() => {
  loadAppDetail()
})

onUnmounted(() => {
  if (eventSourceRef.value) {
    eventSourceRef.value.close()
    eventSourceRef.value = null
  }
  if (abortController.value) {
    abortController.value.abort()
    abortController.value = null
  }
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
            v-for="(msg, index) in messages"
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
                <div
                  v-if="msg.role === 'assistant' && msg.content"
                  class="message-text markdown-body"
                  v-html="renderMarkdown(msg.content)"
                ></div>
                <div
                  v-else-if="msg.role === 'assistant' && !msg.content && generating && index === messages.length - 1"
                  class="typing-indicator"
                >
                  <span></span>
                  <span></span>
                  <span></span>
                </div>
                <div v-else class="message-text" v-html="(msg.content || '').replace(/\n/g, '<br>')"></div>
                <div class="message-time">{{ formatTime(msg.timestamp) }}</div>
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
                v-if="!generating"
                type="primary"
                class="send-btn"
                :disabled="!inputMessage.trim()"
                @click="handleSendMessage"
              >
                <SendOutlined />
              </a-button>
              <a-button
                v-else
                type="primary"
                danger
                class="send-btn"
                @click="handleStopGenerate"
              >
                <PauseOutlined />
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

/* Markdown 内容样式 */
.markdown-body {
  font-size: 15px;
  line-height: 1.7;
  color: #333;
  word-break: break-word;
}

.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3),
.markdown-body :deep(h4),
.markdown-body :deep(h5),
.markdown-body :deep(h6) {
  margin-top: 16px;
  margin-bottom: 12px;
  font-weight: 600;
  line-height: 1.4;
  color: #1a1a1a;
}

.markdown-body :deep(h1) { font-size: 22px; }
.markdown-body :deep(h2) { font-size: 19px; }
.markdown-body :deep(h3) { font-size: 17px; }
.markdown-body :deep(h4) { font-size: 15px; }

.markdown-body :deep(p) {
  margin: 0 0 12px 0;
}

.markdown-body :deep(p:last-child) {
  margin-bottom: 0;
}

.markdown-body :deep(pre) {
  background: #f4f5f7;
  border-radius: 10px;
  padding: 14px 16px;
  overflow-x: auto;
  margin: 10px 0;
  font-family: 'Fira Code', 'SF Mono', Monaco, 'Cascadia Code', monospace;
  font-size: 13px;
  line-height: 1.6;
}

.markdown-body :deep(code) {
  background: rgba(102, 126, 234, 0.08);
  color: #667eea;
  padding: 2px 6px;
  border-radius: 5px;
  font-family: 'Fira Code', 'SF Mono', Monaco, 'Cascadia Code', monospace;
  font-size: 13px;
}

.markdown-body :deep(pre code) {
  background: transparent;
  color: #333;
  padding: 0;
  border-radius: 0;
}

.markdown-body :deep(ul),
.markdown-body :deep(ol) {
  margin: 10px 0;
  padding-left: 22px;
}

.markdown-body :deep(li) {
  margin: 4px 0;
}

.markdown-body :deep(a) {
  color: #667eea;
  text-decoration: none;
  border-bottom: 1px solid rgba(102, 126, 234, 0.3);
  transition: border-color 0.2s;
}

.markdown-body :deep(a:hover) {
  border-bottom-color: #667eea;
}

.markdown-body :deep(blockquote) {
  margin: 10px 0;
  padding: 10px 16px;
  border-left: 4px solid #667eea;
  background: rgba(102, 126, 234, 0.05);
  border-radius: 0 8px 8px 0;
  color: #555;
}

.markdown-body :deep(blockquote p:last-child) {
  margin-bottom: 0;
}

.markdown-body :deep(table) {
  width: 100%;
  border-collapse: collapse;
  margin: 10px 0;
  font-size: 14px;
}

.markdown-body :deep(th),
.markdown-body :deep(td) {
  border: 1px solid #e8eaed;
  padding: 8px 12px;
  text-align: left;
}

.markdown-body :deep(th) {
  background: #f8f9fa;
  font-weight: 600;
}

.markdown-body :deep(tr:nth-child(even)) {
  background: #fafbfc;
}

.markdown-body :deep(hr) {
  border: none;
  border-top: 1px solid #e8eaed;
  margin: 14px 0;
}

.markdown-body :deep(strong) {
  font-weight: 600;
  color: #1a1a1a;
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

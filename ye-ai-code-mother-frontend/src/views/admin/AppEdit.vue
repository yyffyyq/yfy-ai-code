<template>
  <div id="appEditPage">
    <a-card title="编辑应用信息" :bordered="false">
      <a-form
        :model="formState"
        :label-col="{ span: 4 }"
        :wrapper-col="{ span: 16 }"
        @finish="handleSubmit"
      >
        <a-form-item label="应用ID">
          <a-input v-model:value="formState.id" disabled />
        </a-form-item>

        <a-form-item
          label="应用名称"
          name="appName"
          :rules="[{ required: true, message: '请输入应用名称' }]"
        >
          <a-input
            v-model:value="formState.appName"
            placeholder="请输入应用名称"
            :max-length="50"
            show-count
          />
        </a-form-item>

        <a-form-item label="应用封面" name="cover">
          <a-input
            v-model:value="formState.cover"
            placeholder="请输入封面图片URL"
          />
          <div v-if="formState.cover" class="cover-preview">
            <img :src="formState.cover" alt="封面预览" />
          </div>
        </a-form-item>

        <a-form-item label="优先级" name="priority">
          <a-input-number
            v-model:value="formState.priority"
            :min="0"
            :max="100"
            placeholder="请输入优先级"
            style="width: 200px"
          />
          <div class="priority-hint">
            <a-tag v-if="formState.priority === 99" color="red">精选应用</a-tag>
            <a-tag v-else color="blue">普通应用</a-tag>
            <span class="hint-text">优先级为 99 时会被标记为精选应用</span>
          </div>
        </a-form-item>

        <a-form-item :wrapper-col="{ offset: 4, span: 16 }">
          <a-space>
            <a-button type="primary" html-type="submit" :loading="submitting">
              保存
            </a-button>
            <a-button @click="handleCancel">取消</a-button>
          </a-space>
        </a-form-item>
      </a-form>
    </a-card>
  </div>
</template>

<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { getAppById, adminUpdateApp, updateApp } from '@/api/appController'
import { userLoginUserStore } from '@/stores/loginUser'

const route = useRoute()
const router = useRouter()
const loginUserStore = userLoginUserStore()
const submitting = ref(false)

const appId = route.query.id as string
const isAdmin = loginUserStore.loginUser.userRole === 'admin'

// 表单状态
type FormState = API.AppEditRequest & { id?: string | number }
const formState = reactive<FormState>({
  id: undefined,
  appName: '',
  cover: '',
  priority: 0,
})

// 加载应用详情
const loadAppDetail = async () => {
  if (!appId) {
    message.error('应用ID不存在')
    router.back()
    return
  }

  try {
    const res = await getAppById({ id: Number(appId) })
    if (res.data.code === 0 && res.data.data) {
      const app = res.data.data
      // 检查权限：普通用户只能编辑自己的应用
      if (!isAdmin && String(app.userId) !== String(loginUserStore.loginUser.id)) {
        message.error('没有权限编辑此应用')
        router.back()
        return
      }

      formState.id = String(app.id) as any
      formState.appName = app.appName || ''
      formState.cover = app.cover || ''
      formState.priority = app.priority || 0
    } else {
      message.error('获取应用详情失败')
      router.back()
    }
  } catch (error) {
    message.error('获取应用详情失败')
    router.back()
  }
}

// 提交表单
const handleSubmit = async () => {
  if (!formState.appName?.trim()) {
    message.warning('请输入应用名称')
    return
  }

  submitting.value = true
  try {
    let res
    if (isAdmin) {
      // 管理员使用 adminUpdateApp
      res = await adminUpdateApp({
        id: Number(appId),
        appName: formState.appName,
        cover: formState.cover,
        priority: formState.priority,
      })
    } else {
      // 普通用户使用 updateApp（只能修改名称）
      res = await updateApp({
        id: Number(appId),
        appName: formState.appName,
      })
    }

    if (res.data.code === 0) {
      message.success('保存成功')
      router.back()
    } else {
      message.error('保存失败：' + res.data.message)
    }
  } catch (error) {
    message.error('保存失败')
  } finally {
    submitting.value = false
  }
}

// 取消
const handleCancel = () => {
  router.back()
}

onMounted(() => {
  loadAppDetail()
})
</script>

<style scoped>
#appEditPage {
  max-width: 800px;
  margin: 0 auto;
  padding: 24px;
}

.cover-preview {
  margin-top: 12px;
  width: 200px;
  height: 120px;
  border-radius: 8px;
  overflow: hidden;
  border: 1px solid #e8eaed;
}

.cover-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.priority-hint {
  margin-top: 8px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.hint-text {
  color: #999;
  font-size: 13px;
}
</style>

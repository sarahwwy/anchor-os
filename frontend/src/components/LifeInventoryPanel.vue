<script setup>
import { onMounted, ref } from 'vue'
import { NButton, NCard, NEmpty, NInput, NInputNumber, NModal, NPopconfirm, NSelect, NTab, NTabs, NTag, useMessage } from 'naive-ui'
import { stageBApi } from '../api/stageB'

const props = defineProps({
  initialSubTab: { type: String, default: 'items' },
})

const message = useMessage()
const subTab = ref(props.initialSubTab === 'loans' ? 'loans' : 'items')
const items = ref([])
const loans = ref([])
const itemKeyword = ref('')

const showItemModal = ref(false)
const editingItemId = ref(null)
const itemForm = ref({ name: '', category: '数码', quantity: 1, location: '', status: 'IN_USE', notes: '' })

const showLoanModal = ref(false)
const loanForm = ref({
  itemId: null,
  itemName: '',
  direction: 'LEND',
  counterparty: '',
  loanDate: new Date().toISOString().slice(0, 10),
  dueDate: '',
  notes: '',
})

const itemCats = ['数码', '家电', '书籍', '工具', '运动', '日用', '其他'].map((v) => ({ label: v, value: v }))
const itemStatuses = [
  { label: '在用', value: 'IN_USE' },
  { label: '闲置', value: 'IDLE' },
  { label: '借出中', value: 'LENT' },
  { label: '已处理', value: 'DISPOSED' },
]

async function loadAll() {
  try {
    const [itList, lnList] = await Promise.all([
      stageBApi.listItems(itemKeyword.value),
      stageBApi.listLoans('ALL'),
    ])
    items.value = itList || []
    loans.value = lnList || []
  } catch (err) {
    message.error(err.message)
  }
}

function openCreateItem() {
  editingItemId.value = null
  itemForm.value = { name: '', category: '数码', quantity: 1, location: '', status: 'IN_USE', notes: '' }
  showItemModal.value = true
}

function openEditItem(it) {
  editingItemId.value = it.id
  itemForm.value = {
    name: it.name,
    category: it.category || '数码',
    quantity: it.quantity || 1,
    location: it.location || '',
    status: it.status || 'IN_USE',
    notes: it.notes || '',
  }
  showItemModal.value = true
}

async function saveItem() {
  if (!itemForm.value.name.trim()) return
  try {
    if (editingItemId.value) {
      await stageBApi.updateItem(editingItemId.value, itemForm.value)
      message.success('物品已更新')
    } else {
      await stageBApi.createItem(itemForm.value)
      message.success('已加入物品清单')
    }
    showItemModal.value = false
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function deleteItem(id) {
  try {
    await stageBApi.deleteItem(id)
    message.success('已删除物品')
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

function openCreateLoan(item = null) {
  loanForm.value = {
    itemId: item ? item.id : null,
    itemName: item ? item.name : '',
    direction: 'LEND',
    counterparty: '',
    loanDate: new Date().toISOString().slice(0, 10),
    dueDate: '',
    notes: '',
  }
  showLoanModal.value = true
}

async function saveLoan() {
  if (!loanForm.value.counterparty.trim() || (!loanForm.value.itemName.trim() && !loanForm.value.itemId)) {
    message.warning('请填写物品名称和借还对象')
    return
  }
  try {
    await stageBApi.createLoan({
      ...loanForm.value,
      dueDate: loanForm.value.dueDate || null,
    })
    message.success('借还记录已登记')
    showLoanModal.value = false
    subTab.value = 'loans'
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function returnLoan(id) {
  try {
    await stageBApi.returnLoan(id)
    message.success('已标记归还 ✓')
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

async function deleteLoan(id) {
  try {
    await stageBApi.deleteLoan(id)
    message.success('已删除借还记录')
    await loadAll()
  } catch (err) {
    message.error(err.message)
  }
}

function itemStatusLabel(s) {
  return { IN_USE: '在用', IDLE: '闲置', LENT: '借出中', DISPOSED: '已处理' }[s] || s
}
function itemStatusType(s) {
  return { IN_USE: 'success', IDLE: 'default', LENT: 'warning', DISPOSED: 'error' }[s] || 'default'
}

onMounted(loadAll)
</script>

<template>
  <div style="display: flex; flex-direction: column; gap: 14px">
    <div class="flex-between" style="flex-wrap: wrap; gap: 10px">
      <NTabs v-model:value="subTab" type="segment" size="small" style="width: 260px">
        <NTab name="items">物品清单 ({{ items.length }})</NTab>
        <NTab name="loans">借还记录 ({{ loans.length }})</NTab>
      </NTabs>
      <div class="flex-row" style="gap: 8px">
        <NInput
          v-if="subTab === 'items'"
          v-model:value="itemKeyword"
          size="small"
          clearable
          placeholder="搜索物品或存放位置..."
          style="width: 190px"
          @keyup.enter="loadAll"
          @clear="loadAll"
        />
        <NButton v-if="subTab === 'items'" type="primary" size="small" @click="openCreateItem">+ 添加物品</NButton>
        <NButton v-else type="primary" size="small" @click="openCreateLoan()">+ 登记借还</NButton>
      </div>
    </div>

    <!-- 物品清单 -->
    <template v-if="subTab === 'items'">
      <NCard v-if="items.length === 0">
        <NEmpty description="暂无物品清单，把常找不到的物品和存放位置记下来吧" />
      </NCard>
      <div v-else class="grid-2" style="gap: 12px">
        <NCard v-for="it in items" :key="it.id" :bordered="true" content-style="padding: 16px 18px;">
          <div class="flex-between-start" style="gap: 8px">
            <div>
              <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
                <strong style="font-size: 15px">{{ it.name }}</strong>
                <NTag size="tiny" :type="itemStatusType(it.status)" :bordered="false">{{ itemStatusLabel(it.status) }}</NTag>
                <NTag size="tiny" :bordered="false">x{{ it.quantity }}</NTag>
              </div>
              <div class="muted" style="font-size: 12.5px; margin-top: 6px">
                📍 存放：{{ it.location || '未登记位置' }}
                <span v-if="it.category"> · {{ it.category }}</span>
              </div>
              <div v-if="it.notes" class="muted" style="font-size: 12px; margin-top: 3px">{{ it.notes }}</div>
            </div>
            <div class="flex-row" style="gap: 4px; flex-shrink: 0">
              <NButton v-if="it.status !== 'LENT'" size="tiny" secondary @click="openCreateLoan(it)">借出</NButton>
              <NButton size="tiny" quaternary @click="openEditItem(it)">编辑</NButton>
              <NPopconfirm @positive-click="deleteItem(it.id)">
                <template #trigger>
                  <NButton size="tiny" quaternary type="error">删除</NButton>
                </template>
                确认删除该物品？
              </NPopconfirm>
            </div>
          </div>
        </NCard>
      </div>
    </template>

    <!-- 借还记录 -->
    <template v-else>
      <NCard v-if="loans.length === 0">
        <NEmpty description="暂无借还记录，东西借出去记得记一笔防遗忘" />
      </NCard>
      <div v-else class="grid-2" style="gap: 12px">
        <NCard v-for="ln in loans" :key="ln.id" :bordered="true" content-style="padding: 16px 18px;">
          <div class="flex-between-start" style="gap: 8px">
            <div>
              <div class="flex-row" style="gap: 6px; flex-wrap: wrap">
                <NTag size="tiny" :type="ln.direction === 'LEND' ? 'warning' : 'info'" :bordered="false">
                  {{ ln.direction === 'LEND' ? '借出' : '借入' }}
                </NTag>
                <strong style="font-size: 15px">{{ ln.itemName }}</strong>
                <NTag size="tiny" :type="ln.status === 'RETURNED' ? 'success' : 'error'" :bordered="false">
                  {{ ln.status === 'RETURNED' ? '已归还' : '借出中' }}
                </NTag>
              </div>
              <div class="muted tnum" style="font-size: 12.5px; margin-top: 6px">
                对方：<strong>{{ ln.counterparty }}</strong> · 日期：{{ ln.loanDate }}
                <span v-if="ln.returnDate"> · 归还于 {{ ln.returnDate }}</span>
                <span v-else-if="ln.dueDate"> · 预计归还 {{ ln.dueDate }}</span>
              </div>
              <div v-if="ln.notes" class="muted" style="font-size: 12px; margin-top: 3px">{{ ln.notes }}</div>
            </div>
            <div class="flex-row" style="gap: 4px; flex-shrink: 0">
              <NButton v-if="ln.status !== 'RETURNED'" size="tiny" type="primary" secondary @click="returnLoan(ln.id)">
                标记归还 ✓
              </NButton>
              <NPopconfirm @positive-click="deleteLoan(ln.id)">
                <template #trigger>
                  <NButton size="tiny" quaternary type="error">删除</NButton>
                </template>
                确认删除该借还记录？
              </NPopconfirm>
            </div>
          </div>
        </NCard>
      </div>
    </template>

    <!-- 添加/编辑物品弹窗 -->
    <NModal v-model:show="showItemModal" preset="card" :title="editingItemId ? '编辑物品' : '添加个人物品'" style="width: min(460px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div>
          <label class="field-label">物品名称 *</label>
          <NInput v-model:value="itemForm.name" placeholder="如：降噪耳机 / 备用钥匙 / 电钻工具箱" />
        </div>
        <div class="grid-3">
          <div>
            <label class="field-label">分类</label>
            <NSelect v-model:value="itemForm.category" :options="itemCats" />
          </div>
          <div>
            <label class="field-label">数量</label>
            <NInputNumber v-model:value="itemForm.quantity" :min="1" style="width: 100%" />
          </div>
          <div>
            <label class="field-label">状态</label>
            <NSelect v-model:value="itemForm.status" :options="itemStatuses" />
          </div>
        </div>
        <div>
          <label class="field-label">存放位置</label>
          <NInput v-model:value="itemForm.location" placeholder="如：书房-抽屉 / 阳台-储物柜" />
        </div>
        <div>
          <label class="field-label">备注</label>
          <NInput v-model:value="itemForm.notes" placeholder="保修期、序列号或补充说明" />
        </div>
        <div class="modal-actions">
          <NButton @click="showItemModal = false">取消</NButton>
          <NButton type="primary" :disabled="!itemForm.name.trim()" @click="saveItem">保存</NButton>
        </div>
      </div>
    </NModal>

    <!-- 登记借还弹窗 -->
    <NModal v-model:show="showLoanModal" preset="card" title="登记借还记录" style="width: min(460px, 94vw)">
      <div style="display: flex; flex-direction: column; gap: 12px">
        <div class="grid-2">
          <div>
            <label class="field-label">方向</label>
            <NSelect
              v-model:value="loanForm.direction"
              :options="[{ label: '借出给别人', value: 'LEND' }, { label: '向别人借入', value: 'BORROW' }]"
            />
          </div>
          <div>
            <label class="field-label">对方姓名 *</label>
            <NInput v-model:value="loanForm.counterparty" placeholder="如：刘明 / 小张" />
          </div>
        </div>
        <div>
          <label class="field-label">物品名称 *</label>
          <NInput v-model:value="loanForm.itemName" placeholder="如：《深度工作》/ 充电宝" />
        </div>
        <div class="grid-2">
          <div>
            <label class="field-label">借还日期</label>
            <input v-model="loanForm.loanDate" type="date" class="field" />
          </div>
          <div>
            <label class="field-label">预计归还日（可选）</label>
            <input v-model="loanForm.dueDate" type="date" class="field" />
          </div>
        </div>
        <div>
          <label class="field-label">备注</label>
          <NInput v-model:value="loanForm.notes" placeholder="可选" />
        </div>
        <div class="modal-actions">
          <NButton @click="showLoanModal = false">取消</NButton>
          <NButton type="primary" @click="saveLoan">保存记录</NButton>
        </div>
      </div>
    </NModal>
  </div>
</template>

<template>
  <dialog ref="panel" aria-labelledby="assistant-title" @close="reset">
    <header>
      <BotMessageSquare :size="24" />
      <strong id="assistant-title">仪器助手</strong>
      <button aria-label="关闭仪器助手" @click="panel.close()"><X :size="20" /></button>
    </header>
    <section ref="content" aria-live="polite">
      <template v-if="!question">
        <h3>{{ instrumentId ? '想了解当前仪器？' : '想查哪台仪器？' }}</h3>
        <p>可以查询仪器位置、可约时段和预约流程。</p>
        <button v-for="[icon, label] in examples" :key="label" class="example" @click="ask(label)">
          <component :is="icon" :size="16" />{{ label }}<ChevronRight :size="15" />
        </button>
        <button v-if="enabled" class="example ai-example" @click="ask(aiQuestion)">
          <Sparkles :size="16" />{{ aiQuestion }}<small>试用 AI</small>
        </button>
      </template>
      <template v-else>
        <div class="question">{{ question }}</div>
        <p v-if="busy">正在查询…</p>
        <div v-else-if="error" role="alert">
          {{ error }}
          <button class="retry" @click="ask(question)"><RefreshCw :size="14" />重试</button>
        </div>
        <template v-else-if="result">
          <small class="source">
            <Sparkles v-if="result.mode === 'ai'" :size="14" /><Database v-else :size="14" />
            {{ sources[result.mode] }}{{ result.aiModel ? ' · ' + result.aiModel : '' }}
          </small>
          <p class="answer">{{ result.answer }}</p>
          <article v-for="item in result.instruments" :key="item.id">
            <RouterLink :to="'/instruments/' + item.id" @click="panel.close()">
              <strong>{{ item.name }}</strong><span>详情 ›</span>
            </RouterLink>
            <small v-if="item.model">{{ item.model }}</small>
            <div><MapPin :size="14" />{{ item.campus }} {{ item.location }}</div>
            <div>
              <CalendarDays :size="14" />{{ item.date }}
              <span v-if="item.status === 'MAINTENANCE'">维护中</span>
              <span v-else-if="!item.date">未查询时段</span>
              <span v-else-if="!item.availableStarts.length">暂无可约时段</span>
              <span v-else>可约开始时间</span>
            </div>
            <div v-if="item.availableStarts.length" class="slots">
              <a v-for="start in item.availableStarts" :key="start" @click="panel.close()"
                :href="'/instruments/' + item.id + '?tab=booking&date=' + item.date + '&focus=schedule'">
                {{ start }}
              </a>
            </div>
          </article>
          <small v-if="result.instruments.some(item => item.availableStarts.length)">点击时段查看当日安排，需自行选择并提交预约。</small>
          <nav>
            <RouterLink v-for="link in result.links" :key="link.path" :to="link.path" @click="panel.close()">
              {{ link.label }}<ChevronRight :size="14" />
            </RouterLink>
          </nav>
        </template>
        <button v-if="!busy" class="again" @click="question = ''">返回常用问题</button>
      </template>
    </section>
    <footer>
      <small><ShieldCheck :size="15" />可能使用外部 AI，请勿输入个人信息。</small>
      <form @submit.prevent="ask(draft)">
        <input v-model="draft" aria-label="输入问题" maxlength="300" autocomplete="off" :disabled="busy"
          :placeholder="instrumentId ? '询问当前仪器…' : '输入问题，最多 300 字'" />
        <button aria-label="发送" :disabled="busy || !draft.trim()"><Send :size="17" /></button>
      </form>
    </footer>
  </dialog>
</template>

<script setup>
import { computed, ref, watch, onBeforeUnmount } from 'vue'
import { useRoute } from 'vue-router'
import {
  BotMessageSquare, X, Send, MapPin, CalendarDays, ShieldCheck, Database, RefreshCw,
  ChevronRight, BookOpen, Megaphone, CalendarX, Sparkles
} from 'lucide-vue-next'
import { askAssistant, assistantEnabled, sources } from '@/api/assistant'

const route = useRoute()
const instrumentId = computed(() => route.name === 'instrument-detail' && /^[1-9]\d*$/.test(route.params.id)
  ? Number(route.params.id) : undefined)
const examples = computed(() => [
  [CalendarDays, instrumentId.value ? '这台仪器明天有空吗？' : '明天北辰校区有哪些显微镜可约？'],
  [MapPin, instrumentId.value ? '这台仪器在哪儿？' : '扫描电镜在哪儿？'],
  [BookOpen, '怎么预约仪器？'],
  [CalendarX, '如何取消预约？'],
  [Megaphone, '最近有哪些公告？']
])
const panel = ref(null)
const content = ref(null)
const draft = ref('')
const question = ref('')
const result = ref(null)
const error = ref('')
const busy = ref(false)
const enabled = ref(false)
const aiQuestion = '机器用完了去哪儿打分？'
let statusRequest
let pending

async function open() {
  panel.value.showModal()
  const request = new AbortController()
  statusRequest = request
  const timer = setTimeout(() => request.abort(), 3000)
  const available = await assistantEnabled(request.signal)
  clearTimeout(timer)
  if (statusRequest === request) enabled.value = available
}

function reset() {
  statusRequest?.abort()
  statusRequest = null
  enabled.value = false
  pending?.abort()
  pending = null
  busy.value = false
  draft.value = question.value = error.value = ''
  result.value = null
}

async function ask(text) {
  if (busy.value || !text.trim()) return
  question.value = text.trim()
  draft.value = error.value = ''
  result.value = null
  busy.value = true
  content.value.scrollTop = 0
  const request = new AbortController()
  pending = request
  const timer = setTimeout(() => request.abort(), 15000)
  try {
    const response = await askAssistant(question.value, instrumentId.value, request.signal)
    if (pending === request) result.value = response
  } catch (err) {
    if (pending !== request) return
    error.value = request.signal.aborted ? '查询超时，请重试。'
      : err instanceof TypeError || err instanceof SyntaxError ? '助手暂时不可用，请稍后重试。' : err.message
  } finally {
    clearTimeout(timer)
    if (pending === request) {
      busy.value = false
      pending = null
    }
  }
}

watch(() => route.fullPath, () => panel.value?.close())
onBeforeUnmount(reset)
defineExpose({ open })
</script>

<style scoped>
dialog {
  position: fixed;
  inset: auto 82px 84px auto;
  width: 394px;
  max-width: calc(100vw - 24px);
  max-height: calc(100dvh - 100px);
  border: 0;
  border-radius: 10px;
  margin: 0;
  padding: 0;
  color: var(--text-body);
  background: white;
  box-shadow: 0 12px 42px #082d5e40;
  overflow: hidden;
}
dialog[open] { display: flex; flex-direction: column; }
dialog::backdrop { background: #0e3a731a; }
header, button, a, form, small, article div, nav {
  display: flex;
  align-items: center;
  gap: 7px;
}
button, a {
  background: none;
  color: var(--brand-primary-hover);
  cursor: pointer;
  border: 0;
  padding: 0;
}
header {
  padding: 13px 16px;
  background: linear-gradient(110deg, var(--brand-navy), var(--brand-primary-hover));
  font-size: 17px;
  color: white;
}
header button { margin-left: auto; padding: 5px; color: inherit; }
section { padding: 18px; overflow: auto; overscroll-behavior: contain; overflow-wrap: anywhere; }
h3, p { margin: 0 0 10px; }
h3 { color: var(--brand-navy); margin-bottom: 4px; }
.example {
  margin-top: 8px;
  padding: 10px;
  border: 1px solid var(--border);
  border-radius: 5px;
  width: 100%;
  text-align: left;
  color: var(--text-body);
}
svg { flex-shrink: 0; }
.example svg { color: var(--brand-primary-hover); }
.example svg:last-child { margin-left: auto; }
.example:hover, article { background: var(--brand-sky); }
.ai-example { border-color: var(--brand-border-blue); color: var(--brand-navy); }
.ai-example small { margin-left: auto; color: var(--brand-primary-hover); white-space: nowrap; }
.question {
  background: var(--brand-primary-hover);
  color: white;
  margin: 0 0 16px auto;
  padding: 8px 12px;
  width: fit-content;
  max-width: 90%;
  border-radius: 8px 8px 0 8px;
}
small { font-size: 12px; color: var(--text-muted); }
.source { color: var(--success); margin-bottom: 6px; }
.answer { white-space: pre-wrap; }
article { padding: 12px; margin: 10px 0; border-radius: 6px; font-size: 13px; }
article a { justify-content: space-between; font-size: 14px; }
article a span { white-space: nowrap; font-size: 12px; }
article div, nav { margin-top: 6px; }
.slots, nav { flex-wrap: wrap; }
.slots a { border: 1px solid var(--brand-border-blue); background: white; border-radius: 4px; padding: 4px 9px; }
.slots a:hover { background: var(--brand-primary-hover); color: white; }
.retry, .again { margin-top: 12px; font-size: 13px; }
footer { padding: 12px 16px 16px; border-top: 1px solid var(--border); }
form { border: 1px solid var(--border-strong); border-radius: 6px; padding: 5px; margin-top: 8px; }
form:focus-within { border-color: var(--brand-blue); }
input { flex: 1; min-width: 0; outline: none; border: none; padding: 6px; }
form button { padding: 9px; background: var(--brand-primary-hover); color: white; border-radius: 4px; }
form button:disabled { background: var(--text-light); cursor: default; }
@media (max-width: 960px) {
  dialog { inset: auto 0 0; margin: 0 auto; width: 100%; max-width: 520px; max-height: 90dvh; border-radius: 12px 12px 0 0; }
  dialog::backdrop { background: #09274d66; }
  footer { padding-bottom: calc(14px + env(safe-area-inset-bottom)); }
  input { font-size: 16px; }
}
</style>

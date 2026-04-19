<script setup>
import { ref, onMounted, computed, nextTick } from 'vue';

const loading = ref(true);
const error = ref('');
const health = ref(null);
const ragStatus = ref(null);

const question = ref('');
/** 与 /api/health 的 maxQuestionLength 对齐，未加载时默认 4000 */
const questionMaxLen = computed(() => {
  const n = health.value?.maxQuestionLength;
  return typeof n === 'number' && n > 0 ? n : 4000;
});
const canSubmit = computed(() => question.value.trim().length > 0 && !askLoading.value);
/** Neo4j 未开启时说明为何无图谱摘要（US-401 / 可追溯说明） */
const graphEmptyHint = computed(() => {
  if (health.value?.neo4jEnabled === true) {
    return '当前未命中可用图谱关联信息。';
  }
  return '后端未开启 Neo4j 事理图谱，因此暂无案件—法条—判决关联摘要。若需启用，请在 application.yml 中设置 legal.neo4j.enabled=true 并连接图数据库后重启后端。';
});
/** RAG 无可用片段时，在咨询区顶部提示（与「后端连接状态」呼应，便于首次克隆排障） */
const ragIndexEmpty = computed(() => {
  if (loading.value || error.value || !ragStatus.value) {
    return false;
  }
  const n = ragStatus.value.fragmentCount;
  return typeof n === 'number' && n === 0;
});
const askLoading = ref(false);
const askError = ref('');
const askResult = ref(null);
/** 与当前展示结果对应的成功提交文本（US-102 可追溯） */
const lastSubmittedQuestion = ref('');
/** 上述成功提交在本机记录的时间（与「本次提问」成对展示） */
const lastSubmittedAt = ref(null);
/** 服务端应答时间（ISO 字符串，来自 API `answeredAt`） */
const lastAnsweredAtIso = ref('');

function formatLastSubmittedAt(d) {
  if (!(d instanceof Date) || Number.isNaN(d.getTime())) {
    return '';
  }
  return d.toLocaleString('zh-CN', {
    year: 'numeric',
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  });
}

function formatServerAnsweredAt(iso) {
  if (typeof iso !== 'string' || !iso) {
    return '';
  }
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) {
    return '';
  }
  return d.toLocaleString('zh-CN', {
    year: 'numeric',
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  });
}

/** 成功返回答案后滚动到结果区（US-102 展示） */
const answerOutputRef = ref(null);
/** 校验/请求失败后滚动到错误提示（US-101） */
const askErrorRef = ref(null);

/** 与系统「减少动态效果」一致，避免不必要的平滑滚动（PRD §1.3 体验） */
function scrollBehaviorPreference() {
  if (typeof window === 'undefined') {
    return 'smooth';
  }
  return window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth';
}

async function scrollToAskError() {
  await nextTick();
  askErrorRef.value?.scrollIntoView({ behavior: scrollBehaviorPreference(), block: 'nearest' });
}

/** 将常见英文网络错误转为简短中文（US-101 可识别提示） */
function humanizeNetworkError(message) {
  if (typeof message !== 'string' || !message) {
    return message;
  }
  const m = message.trim();
  if (m === 'Failed to fetch' || m === 'Load failed' || m.includes('NetworkError')) {
    return '无法连接服务器（请确认本机后端已启动，且与前端开发代理端口一致）';
  }
  if (m === 'Network request failed') {
    return '网络请求失败（请检查网络或后端是否可用）';
  }
  return message;
}

async function loadBackendStatus() {
  loading.value = true;
  error.value = '';
  ragStatus.value = null;
  try {
    const healthRes = await fetch('/api/health');
    if (!healthRes.ok) {
      throw new Error(`健康检查失败（HTTP ${healthRes.status}）`);
    }
    health.value = await healthRes.json();

    const ragRes = await fetch('/api/rag/status');
    if (!ragRes.ok) {
      throw new Error(`RAG 状态查询失败（HTTP ${ragRes.status}）`);
    }
    ragStatus.value = await ragRes.json();
  } catch (e) {
    health.value = null;
    ragStatus.value = null;
    error.value = humanizeNetworkError(e instanceof Error ? e.message : String(e));
  } finally {
    loading.value = false;
  }
}

function onQuestionKeydown(e) {
  if (e.key !== 'Enter') {
    return;
  }
  if (!(e.ctrlKey || e.metaKey)) {
    return;
  }
  e.preventDefault();
  if (!canSubmit.value) {
    return;
  }
  submitQuestion();
}

async function submitQuestion() {
  const trimmedQuestion = question.value.trim();
  if (!trimmedQuestion) {
    askError.value = '问题内容不能为空';
    askResult.value = null;
    await scrollToAskError();
    return;
  }
  askLoading.value = true;
  askError.value = '';
  askResult.value = null;
  try {
    const res = await fetch('/api/ask', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question: trimmedQuestion }),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      throw new Error(data.error || `问答请求失败（HTTP ${res.status}）`);
    }
    const echoed =
      typeof data.question === 'string' && data.question.length > 0 ? data.question : trimmedQuestion;
    lastSubmittedQuestion.value = echoed;
    lastSubmittedAt.value = new Date();
    lastAnsweredAtIso.value = typeof data.answeredAt === 'string' ? data.answeredAt : '';
    askResult.value = data;
    await nextTick();
    answerOutputRef.value?.scrollIntoView({ behavior: scrollBehaviorPreference(), block: 'start' });
  } catch (e) {
    askError.value = humanizeNetworkError(e instanceof Error ? e.message : String(e));
    await scrollToAskError();
  } finally {
    askLoading.value = false;
  }
}

onMounted(loadBackendStatus);
</script>

<template>
  <div class="layout">
    <a href="#main-content" class="skip-to-main" hreflang="zh-CN">跳过顶栏，前往主内容</a>
    <header class="top-bar" role="banner">
      <h1 id="site-title" class="title">法律智能助手</h1>
    </header>

    <main id="main-content" class="main" aria-label="法律咨询与连接状态">
      <section class="card" aria-labelledby="consult-title">
        <h2 id="consult-title" class="card-title">法律咨询</h2>
        <p id="consult-disclaimer" class="disclaimer" role="note">
          本演示使用本机 Ollama 与示例法规片段；检索与图谱为开发样例数据。输出仅供参考，不构成法律意见；正式事项请咨询执业律师。
        </p>
        <p
          v-if="ragIndexEmpty"
          id="rag-empty-hint"
          class="rag-empty-callout"
          role="alert"
        >
          当前<strong>法规向量索引中可用片段为 0 条</strong>，相似度检索无法提供依据。请先在本机完成灌库或拷贝索引文件：将
          <code>application.yml</code> 中 <code>legal.rag.bootstrap-enabled</code> 设为
          <code>true</code> 并启动一次后端（需 Ollama 与嵌入模型），再改回
          <code>false</code>；或按 <code>docs/project-context.md</code> §5.3 拷贝
          <code>data/legal-embeddings.json</code> 与同目录 <code>*.fragcount</code>。完成后点击下文「重新检测」确认片段数大于 0。
        </p>
        <label class="label" for="q">请输入您的法律问题（自然语言，最多 {{ questionMaxLen }} 字）</label>
        <textarea
          id="q"
          v-model="question"
          class="textarea"
          rows="5"
          :maxlength="questionMaxLen"
          autocomplete="off"
          spellcheck="false"
          aria-describedby="q-char q-kbd"
          placeholder="例如：用人单位未签劳动合同，劳动者可以主张哪些权利？"
          @keydown="onQuestionKeydown"
        />
        <p id="q-char" class="char-count">{{ question.length }} / {{ questionMaxLen }}</p>
        <p id="q-kbd" class="kbd-hint">提示：按 <kbd>Ctrl</kbd>+<kbd>Enter</kbd>（Mac 为 <kbd>⌘</kbd>+<kbd>Enter</kbd>）可快速提交。</p>
        <button
          type="button"
          class="btn-primary"
          :disabled="!canSubmit"
          :aria-busy="askLoading"
          :aria-controls="askResult ? 'answer-output' : undefined"
          @click="submitQuestion"
        >
          {{ askLoading ? '提交中…' : '提交问题' }}
        </button>
        <p v-if="askError" ref="askErrorRef" class="error ask-error-anchor" role="alert">
          {{ askError }}
        </p>
        <div
          v-if="askResult"
          id="answer-output"
          ref="answerOutputRef"
          class="answer-output"
          role="region"
          aria-live="polite"
          aria-label="问答结果"
        >
          <div class="block block-question-echo">
            <h3 id="heading-echo" class="block-title">本次提问</h3>
            <p class="block-body">{{ lastSubmittedQuestion }}</p>
            <p v-if="lastSubmittedAt" class="submitted-at">
              提交时间（本机）：{{ formatLastSubmittedAt(lastSubmittedAt) }}
            </p>
            <p v-if="lastAnsweredAtIso" class="submitted-at">
              应答时间（服务端，按浏览器本地时区显示）：{{ formatServerAnsweredAt(lastAnsweredAtIso) }}
            </p>
          </div>
          <div class="block">
            <h3 id="heading-answer" class="block-title">回答</h3>
            <p class="block-body">{{ askResult.answer }}</p>
          </div>
          <div class="block block-ref">
            <h3 id="heading-citations" class="block-title">依据与引用</h3>
            <ul
              v-if="askResult.citations?.length"
              class="ref-list"
              aria-label="检索到的法规片段引用"
            >
              <li v-for="c in askResult.citations" :key="c.id" class="ref-item">
                <span class="ref-id">{{ c.id }}</span>
                <strong class="ref-title">{{ c.title }}</strong>
                <p class="ref-snippet">{{ c.snippet }}</p>
              </li>
            </ul>
            <p v-else class="muted" role="status">暂无可引用条款（当前回答基于一般性说明）。</p>
          </div>
          <div class="block block-graph">
            <h3 id="heading-graph" class="block-title">案件-法条-判决关联摘要</h3>
            <p v-if="askResult.graphSummary" class="block-body graph-summary">{{ askResult.graphSummary }}</p>
            <p v-else class="muted">{{ graphEmptyHint }}</p>
          </div>
          <div class="block">
            <h3 id="heading-analysis" class="block-title">初步案情分析</h3>
            <p class="block-body">{{ askResult.preliminaryAnalysis }}</p>
          </div>
        </div>
      </section>

      <section
        class="card card-secondary"
        aria-labelledby="backend-status-title"
        :aria-busy="loading"
      >
        <h2 id="backend-status-title" class="card-title">后端连接状态</h2>
        <p v-if="loading" class="muted" role="status">正在检测…</p>
        <p v-else-if="error" class="error" role="alert">
          无法连接后端：{{ error }}（请先在本机启动 Spring Boot：<code>mvn spring-boot:run</code>）
        </p>
        <div v-else id="backend-status-result" class="result" aria-live="polite">
          <p><strong>status</strong>：{{ health?.status }}</p>
          <p><strong>service</strong>：{{ health?.service }}</p>
          <p class="health-extra">
            <strong>Neo4j 事理图谱</strong>：{{ health?.neo4jEnabled === true ? '已开启' : '未开启' }}
          </p>
          <p class="health-extra rag-line-sub">
            <strong>RAG 检索</strong>：top-k {{ health?.ragTopK ?? '—' }}，min-score {{ health?.ragMinScore ?? '—' }}
          </p>
          <template v-if="ragStatus">
            <p class="rag-line">
              <strong>演示法规片段</strong>：已加载 {{ ragStatus.fragmentCount }} 条
            </p>
            <p class="rag-line rag-line-sub">
              <strong>启动灌库</strong>：{{ ragStatus.bootstrapEnabled === false ? '已关闭' : '已开启' }}
            </p>
            <p class="rag-line rag-line-sub">
              <strong>配置资源文件数</strong>：{{ ragStatus.resourceCount ?? 1 }}
            </p>
            <p
              v-if="ragStatus.embeddingStoreFile"
              class="rag-line rag-line-sub"
            >
              <strong>向量索引落盘</strong>：<code>{{ ragStatus.embeddingStoreFile }}</code>
            </p>
            <p
              v-if="Array.isArray(ragStatus.additionalKnowledgeResources) && ragStatus.additionalKnowledgeResources.length"
              class="rag-line rag-line-sub"
            >
              <strong>附加资源</strong>：{{ ragStatus.additionalKnowledgeResources.join('，') }}
            </p>
            <p v-if="ragStatus.bootstrapError" class="error rag-error" role="alert">
              RAG 启动告警：{{ ragStatus.bootstrapError }}
            </p>
            <p class="rag-path">
              <code>{{ ragStatus.knowledgeResource }}</code>
            </p>
          </template>
        </div>
        <button
          type="button"
          class="btn-secondary"
          :disabled="loading"
          :aria-busy="loading"
          aria-label="重新检测：后端健康与 RAG 状态"
          :aria-controls="!loading && !error ? 'backend-status-result' : undefined"
          @click="loadBackendStatus"
        >
          重新检测
        </button>
      </section>
    </main>
  </div>
</template>

<style scoped>
.layout {
  position: relative;
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.skip-to-main {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

.skip-to-main:focus-visible {
  position: fixed;
  left: 0.75rem;
  top: 0.75rem;
  z-index: 300;
  width: auto;
  height: auto;
  margin: 0;
  padding: 0.5rem 1rem;
  overflow: visible;
  clip: auto;
  white-space: normal;
  border-radius: 8px;
  background: var(--color-rice-orange);
  color: #fff;
  font-size: 0.95rem;
  font-weight: 500;
  text-decoration: none;
  box-shadow: 0 4px 12px rgba(44, 36, 25, 0.2);
}

.top-bar {
  background: linear-gradient(135deg, var(--color-rice-orange) 0%, var(--color-rice-orange-dark) 100%);
  color: #fff;
  padding: 1rem 1.5rem;
  box-shadow: 0 2px 8px rgba(44, 36, 25, 0.12);
}

.title {
  margin: 0;
  font-size: 1.25rem;
  font-weight: 600;
}

.main {
  flex: 1;
  padding: 1.5rem;
  max-width: 42rem;
  margin: 0 auto;
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 1.25rem;
}

.card {
  background: #fff;
  border-radius: 12px;
  padding: 1.25rem 1.5rem;
  box-shadow: 0 4px 20px rgba(44, 36, 25, 0.08);
}

.card-secondary {
  padding: 1rem 1.25rem;
}

.card-title {
  margin: 0 0 1rem;
  font-size: 1.05rem;
}

.disclaimer {
  font-size: 0.8rem;
  color: var(--color-muted);
  line-height: 1.55;
  margin: -0.35rem 0 1rem;
  padding: 0.55rem 0.7rem;
  background: #faf6f0;
  border-radius: 8px;
  border-left: 3px solid var(--color-rice-orange);
}

.rag-empty-callout {
  font-size: 0.82rem;
  color: #5c3d2e;
  line-height: 1.55;
  margin: 0 0 1rem;
  padding: 0.6rem 0.75rem;
  background: #fff4e8;
  border-radius: 8px;
  border: 1px solid #e8c9a8;
}

.rag-empty-callout code {
  font-size: 0.78rem;
  background: #f5f0e8;
  padding: 0.05rem 0.3rem;
  border-radius: 4px;
}

.label {
  display: block;
  font-size: 0.9rem;
  color: var(--color-muted);
  margin-bottom: 0.35rem;
}

.textarea {
  width: 100%;
  padding: 0.65rem 0.75rem;
  border-radius: 8px;
  border: 1px solid #e0d6c8;
  font: inherit;
  resize: vertical;
  margin-bottom: 0.75rem;
}

.textarea:focus {
  border-color: var(--color-rice-orange);
}

.textarea:focus-visible {
  outline: 2px solid var(--color-rice-orange);
  outline-offset: 0;
}

.char-count {
  font-size: 0.8rem;
  color: var(--color-muted);
  margin: -0.35rem 0 0.65rem;
  text-align: right;
}

.kbd-hint {
  font-size: 0.8rem;
  color: var(--color-muted);
  margin: -0.25rem 0 0.65rem;
  line-height: 1.5;
}

.kbd-hint kbd {
  font-family: inherit;
  font-size: 0.78rem;
  padding: 0.1rem 0.35rem;
  border-radius: 4px;
  border: 1px solid #e0d6c8;
  background: #faf6f0;
}

.muted {
  color: var(--color-muted);
  margin: 0 0 1rem;
}

.error {
  color: #b42318;
  margin: 0.75rem 0 0;
  line-height: 1.5;
}

.ask-error-anchor {
  scroll-margin-top: 0.75rem;
}

.result {
  margin: 0 0 1rem;
  line-height: 1.6;
}

.health-extra {
  margin: 0.5rem 0 0;
  font-size: 0.95rem;
}

.rag-line {
  margin: 0.75rem 0 0.5rem;
  font-size: 0.95rem;
}

.rag-line-sub {
  margin-top: 0.35rem;
  font-size: 0.9rem;
  color: var(--color-muted);
}

.rag-error {
  margin: 0.35rem 0 0.5rem;
}

.rag-path {
  margin: 0 0 0.25rem;
  font-size: 0.8rem;
  color: var(--color-muted);
  word-break: break-all;
}

.rag-path code {
  font-size: 0.78rem;
  background: #f5f0e8;
  padding: 0.15rem 0.35rem;
  border-radius: 4px;
}

.answer-output {
  scroll-margin-top: 0.75rem;
}

.block {
  margin-top: 1.25rem;
  padding-top: 1rem;
  border-top: 1px solid #eee5d9;
}

.block-ref {
  background: #faf6f0;
  margin-left: -0.5rem;
  margin-right: -0.5rem;
  padding: 1rem 0.75rem 1rem;
  border-radius: 8px;
  border: none;
}

.block-graph {
  background: #fff7ec;
  margin-left: -0.5rem;
  margin-right: -0.5rem;
  padding: 1rem 0.75rem 1rem;
  border-radius: 8px;
  border: none;
}

.block-question-echo {
  background: #f4f7f5;
  margin-left: -0.5rem;
  margin-right: -0.5rem;
  padding: 0.85rem 0.75rem 1rem;
  border-radius: 8px;
  border: none;
  border-left: 3px solid var(--color-rice-orange);
}

.submitted-at {
  margin: 0.5rem 0 0;
  font-size: 0.8rem;
  color: var(--color-muted);
  line-height: 1.5;
}

.block-title {
  margin: 0 0 0.5rem;
  font-size: 0.95rem;
  color: var(--color-muted);
}

.block-body {
  margin: 0;
  line-height: 1.65;
  white-space: pre-wrap;
}

.ref-list {
  margin: 0;
  padding-left: 1.1rem;
}

.ref-item {
  margin-bottom: 0.75rem;
}

.ref-id {
  display: inline-block;
  font-size: 0.75rem;
  background: #eee0d0;
  color: var(--color-text);
  padding: 0.1rem 0.4rem;
  border-radius: 4px;
  margin-right: 0.35rem;
}

.ref-title {
  font-size: 0.95rem;
}

.ref-snippet {
  margin: 0.35rem 0 0;
  font-size: 0.9rem;
  color: var(--color-muted);
  line-height: 1.5;
}

.graph-summary {
  white-space: pre-wrap;
}

.btn-primary {
  appearance: none;
  border: none;
  border-radius: 8px;
  padding: 0.5rem 1.25rem;
  font-size: 0.95rem;
  cursor: pointer;
  background: var(--color-rice-orange);
  color: #fff;
  font-weight: 500;
}

.btn-primary:hover:not(:disabled) {
  background: var(--color-rice-orange-dark);
}

.btn-primary:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.btn-secondary {
  appearance: none;
  border: 1px solid var(--color-rice-orange);
  border-radius: 8px;
  padding: 0.35rem 1rem;
  font-size: 0.9rem;
  cursor: pointer;
  background: #fff;
  color: var(--color-rice-orange-dark);
  font-weight: 500;
}

.btn-secondary:hover:not(:disabled) {
  background: #faf6f0;
}

.btn-secondary:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}
</style>

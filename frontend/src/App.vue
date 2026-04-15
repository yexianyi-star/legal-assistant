<script setup>
import { ref, onMounted, computed } from 'vue';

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
const askLoading = ref(false);
const askError = ref('');
const askResult = ref(null);

async function loadBackendStatus() {
  loading.value = true;
  error.value = '';
  ragStatus.value = null;
  try {
    const healthRes = await fetch('/api/health');
    if (!healthRes.ok) {
      throw new Error(`health HTTP ${healthRes.status}`);
    }
    health.value = await healthRes.json();

    const ragRes = await fetch('/api/rag/status');
    if (!ragRes.ok) {
      throw new Error(`rag/status HTTP ${ragRes.status}`);
    }
    ragStatus.value = await ragRes.json();
  } catch (e) {
    health.value = null;
    ragStatus.value = null;
    error.value = e instanceof Error ? e.message : String(e);
  } finally {
    loading.value = false;
  }
}

async function submitQuestion() {
  askLoading.value = true;
  askError.value = '';
  askResult.value = null;
  try {
    const res = await fetch('/api/ask', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ question: question.value }),
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      throw new Error(data.error || `HTTP ${res.status}`);
    }
    askResult.value = data;
  } catch (e) {
    askError.value = e instanceof Error ? e.message : String(e);
  } finally {
    askLoading.value = false;
  }
}

onMounted(loadBackendStatus);
</script>

<template>
  <div class="layout">
    <header class="top-bar">
      <h1 class="title">法律智能助手</h1>
    </header>

    <main class="main">
      <section class="card">
        <h2 class="card-title">法律咨询</h2>
        <p class="disclaimer">
          本演示使用本机 Ollama 与示例法规片段；检索与图谱为开发样例数据。输出仅供参考，不构成法律意见；正式事项请咨询执业律师。
        </p>
        <label class="label" for="q">请输入您的法律问题（自然语言，最多 {{ questionMaxLen }} 字）</label>
        <textarea
          id="q"
          v-model="question"
          class="textarea"
          rows="5"
          :maxlength="questionMaxLen"
          placeholder="例如：用人单位未签劳动合同，劳动者可以主张哪些权利？"
        />
        <p class="char-count">{{ question.length }} / {{ questionMaxLen }}</p>
        <button
          type="button"
          class="btn-primary"
          :disabled="askLoading"
          @click="submitQuestion"
        >
          {{ askLoading ? '提交中…' : '提交问题' }}
        </button>
        <p v-if="askError" class="error">{{ askError }}</p>
        <template v-if="askResult">
          <div class="block">
            <h3 class="block-title">回答</h3>
            <p class="block-body">{{ askResult.answer }}</p>
          </div>
          <div class="block block-ref">
            <h3 class="block-title">依据与引用</h3>
            <ul class="ref-list">
              <li v-for="c in askResult.citations" :key="c.id" class="ref-item">
                <span class="ref-id">{{ c.id }}</span>
                <strong class="ref-title">{{ c.title }}</strong>
                <p class="ref-snippet">{{ c.snippet }}</p>
              </li>
            </ul>
          </div>
          <div class="block">
            <h3 class="block-title">初步案情分析</h3>
            <p class="block-body">{{ askResult.preliminaryAnalysis }}</p>
          </div>
        </template>
      </section>

      <section class="card card-secondary">
        <h2 class="card-title">后端连接状态</h2>
        <p v-if="loading" class="muted">正在检测…</p>
        <p v-else-if="error" class="error">
          无法连接后端：{{ error }}（请先在本机启动 Spring Boot：<code>mvn spring-boot:run</code>）
        </p>
        <div v-else class="result">
          <p><strong>status</strong>：{{ health?.status }}</p>
          <p><strong>service</strong>：{{ health?.service }}</p>
          <p class="health-extra">
            <strong>Neo4j 事理图谱</strong>：{{ health?.neo4jEnabled === true ? '已开启' : '未开启' }}
          </p>
          <template v-if="ragStatus">
            <p class="rag-line">
              <strong>演示法规片段</strong>：已加载 {{ ragStatus.fragmentCount }} 条
            </p>
            <p class="rag-line rag-line-sub">
              <strong>启动灌库</strong>：{{ ragStatus.bootstrapEnabled === false ? '已关闭' : '已开启' }}
            </p>
            <p class="rag-path">
              <code>{{ ragStatus.knowledgeResource }}</code>
            </p>
          </template>
        </div>
        <button type="button" class="btn-secondary" :disabled="loading" @click="loadBackendStatus">
          重新检测
        </button>
      </section>
    </main>
  </div>
</template>

<style scoped>
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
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
  outline: 2px solid var(--color-rice-orange);
  outline-offset: 0;
  border-color: var(--color-rice-orange);
}

.char-count {
  font-size: 0.8rem;
  color: var(--color-muted);
  margin: -0.35rem 0 0.65rem;
  text-align: right;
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

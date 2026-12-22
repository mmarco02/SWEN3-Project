<script setup>
import { computed } from 'vue'
import { ocrStatus } from '@/utils/status'

const props = defineProps({
  document: { type: Object, required: true },
})

const LABELS = {
  processing: 'Processing',
  done: 'Done',
  empty: 'No text',
}

const status = computed(() => ocrStatus(props.document))
</script>

<template>
  <span v-if="status" class="badge" :class="status">{{ LABELS[status] }}</span>
  <span v-else class="muted">–</span>
</template>

<style scoped>
.badge {
  display: inline-block;
  padding: 0.1rem 0.55rem;
  border-radius: 999px;
  font-size: 0.85rem;
  white-space: nowrap;
}

.processing {
  background: var(--beige);
  color: var(--text-muted);
}

.done {
  background: var(--celadon);
}

.empty {
  background: transparent;
  border: 1px solid var(--beige);
  color: var(--text-muted);
}
</style>

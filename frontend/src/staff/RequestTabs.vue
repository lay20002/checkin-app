<script setup>
/** SubTabs with the numbers filled in for one kind of request, and the list of what is waiting or finished. */
import { computed } from 'vue';
import RequestItem from './RequestItem.vue';
import SubTabs from './SubTabs.vue';
import { KINDS, s, unseenOf } from './store.js';

const props = defineProps({ view: String, more: { type: Array, default: () => [] } });
const mine = computed(() => s.data.requests.filter((r) => r.kind === KINDS[props.view]));
const lists = computed(() => [mine.value.filter((r) => /^រង់ចាំ/.test(r.status)), mine.value.filter((r) => !/^រង់ចាំ/.test(r.status))]);
const TITLES = ['⏳ កំពុងរង់ចាំ', '✅ លទ្ធផល'];
</script>

<template>
  <SubTabs :view="view" :tabs="[['➕ ស្នើថ្មី'], ['⏳ រង់ចាំ', lists[0].length], ['✅ លទ្ធផល', unseenOf(view)], ...more]" />
  <div v-show="s.pane[view] === 0"><slot /></div>
  <template v-for="(list, i) in lists" :key="i">
    <div v-if="s.pane[view] === i + 1" :id="(i ? 'done-' : 'pend-') + view">
      <template v-if="view === 'leave'">
        <RequestItem v-for="r in list" :key="r.id" :r="r" />
        <div v-if="!list.length" class="card empty">មិនទាន់មាន</div>
      </template>
      <div v-else class="card">
        <h3>{{ TITLES[i] }}</h3>
        <div>
          <RequestItem v-for="r in list" :key="r.id" :r="r" />
          <div v-if="!list.length" class="empty">មិនទាន់មាន</div>
        </div>
      </div>
    </div>
  </template>
</template>

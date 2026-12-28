<script setup>
import { computed, ref } from 'vue';
import { BACKEND } from '../../shared/config.js';
import { api, tab } from '../store.js';

const log = ref(null), find = ref('');
api('adminAudit').then((d) => { log.value = d || { list: [] }; });
const rows = computed(() => log.value.list.filter((x) => `${x.who} ${x.action} ${x.detail}`.toLowerCase().includes(find.value.trim().toLowerCase())));
</script>

<template>
  <section id="v-log" class="view on">
    <div class="hd2"><button @click="tab('set')">‹ ការកំណត់</button><h2>កំណត់ត្រាការកែ</h2></div>
    <div class="card"><div v-if="BACKEND !== 'java'" style="font-size:13px;color:var(--mut);margin-bottom:8px">{{ log ? `Backup ចុងក្រោយ: ${log.backup || 'មិនទាន់មាន'}` : '' }}</div>
      <input id="logFind" v-model="find" class="find" placeholder="ស្វែងរកឈ្មោះ ឬសកម្មភាព">
      <div>
        <div v-if="!log" class="empty">កំពុងផ្ទុក...</div>
        <template v-else>
          <div v-for="(x, i) in rows" :key="i" style="padding:11px 0;border-bottom:1px solid var(--line)"><b>{{ x.action }}</b><div>{{ x.detail }}</div><div style="font-size:12px;color:var(--mut)">{{ x.who }} · {{ x.at }}</div></div>
          <div v-if="!rows.length" class="empty">មិនទាន់មាន</div>
        </template>
      </div></div>
  </section>
</template>

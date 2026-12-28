<script setup>
/** Manager ("team") and HR ("hr") approve requests here. The two screens differ only in their words. */
import { reactive } from 'vue';
import { safeUrl } from '../../shared/format.js';
import GroupTabs from '../GroupTabs.vue';
import { decideRequest, s } from '../store.js';
import { badgeClass, title, when } from '../text.js';

const role = s.view; // each has its own copy of this screen
const note = reactive({});
</script>

<template>
  <section :id="'v-' + role" class="view on">
    <div class="card">
      <h3>{{ role === 'hr' ? '🧾 រង់ចាំ HR សម្រេច' : '✅ សំណើក្រុម រង់ចាំអ្នកអនុញ្ញាត' }}</h3>
      <div v-if="role === 'hr'" style="font-size:13px;color:#6b7280;margin-bottom:6px">{{ s.hr.waitingMgr ? `⏳ ${s.hr.waitingMgr} សំណើ កំពុងរង់ចាំ Manager អនុញ្ញាតជាមុន` : '' }}</div>
      <div v-if="!s[role].loaded" class="empty">កំពុងផ្ទុក...</div>
      <GroupTabs v-else-if="s[role].pending.length" v-slot="{ r }" :rows="s[role].pending">
        <div :key="r.id" class="item" style="display:block">
          <div class="a">{{ r.name }} ({{ r.staffId }})<template v-if="r.photo">{{ ' ' }}<a :href="safeUrl(r.photo)" target="_blank">📎</a></template></div>
          <div class="b">{{ title(r) }} · {{ when(r) }}</div><div class="b">មូលហេតុ: {{ r.reason }}</div>
          <template v-if="role === 'hr'">
            <div v-if="r.balance" class="b">នៅសល់ {{ r.balance.left }} / {{ r.balance.quota }} ថ្ងៃ</div>
            <div v-if="r.manager" class="b" style="color:#166534">✅ {{ r.manager.replace(/^✅ /, '') }}</div>
          </template>
          <input v-model="note[r.id]" placeholder="កំណត់សម្គាល់ (ជម្រើស)" style="margin-top:8px;padding:10px 12px;font-size:14px">
          <div style="display:flex;gap:8px;margin-top:8px"><button class="rbtn" style="flex:1;background:#dcfce7;color:#166534" @click="decideRequest(role, r.id, true, note[r.id] || '')">✅ {{ role === 'hr' ? 'HR ' : '' }}អនុញ្ញាត</button><button class="rbtn" style="flex:1;background:#fee2e2;color:#991b1b" @click="decideRequest(role, r.id, false, note[r.id] || '')">❌ មិនអនុញ្ញាត</button></div>
        </div>
      </GroupTabs>
      <div v-else class="empty">មិនទាន់មាន</div>
    </div>
    <div class="card"><details><summary>🕘 បានសម្រេចថ្មីៗ</summary><div>
      <GroupTabs v-if="s[role].recent.length" v-slot="{ r }" :rows="s[role].recent">
        <div :key="r.id" class="item"><div><div class="a">{{ r.name }}</div><div class="b">{{ title(r) }} · {{ when(r) }}</div><div class="b">{{ role === 'hr' ? r.decided : r.manager }}</div></div><span class="badge" :class="badgeClass(r.status)">{{ r.status }}</span></div>
      </GroupTabs>
      <div v-else class="empty">មិនទាន់មាន</div>
    </div></details></div>
  </section>
</template>

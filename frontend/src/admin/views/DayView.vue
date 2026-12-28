<script setup>
import Icon from '../Icon.vue';
import { computed, reactive, ref } from 'vue';
import { call } from '../../shared/api.js';
import { dow, WEEKDAYS } from '../../shared/dates.js';
import { inHours, safeUrl } from '../../shared/format.js';
import { toast } from '../../shared/toast.js';
import PersonAvatar from '../PersonAvatar.vue';
import SubTabs from '../SubTabs.vue';
import { api, loadDay, loadWeekOffs, s } from '../store.js';

const FILTERS = [['all', 'ទាំងអស់'], ['absent', 'មិនទាន់មក'], ['late', 'យឺត'], ['present', 'ទាន់ម៉ោង'], ['leave', 'ច្បាប់ / ឈប់']];
const group = (p) => (p.state === 'off' ? 'leave' : p.state);
const list = computed(() => s.day?.list || []);
const count = (k) => (k === 'all' ? list.value.length : list.value.filter((p) => group(p) === k).length);
const shown = (p) => (s.dayFilter === 'all' || group(p) === s.dayFilter) && `${p.name} ${p.id}`.toLowerCase().includes(s.dayFind.trim().toLowerCase());
const BADGES = { present: 'b-ok', late: 'b-late', leave: 'b-leave', off: 'b-leave', absent: 'b-no' };
const detail = (p) => (p.inTime
  ? `ចូល ${p.inTime} · ចេញ ${p.outTime || '--'}${p.outStatus ? ` (${inHours(p.outStatus)})` : ''}${p.dist !== '' ? ` · ${p.dist}m` : ''}`
  : p.lateNote ? 'ជូនដំណឹង: ' + p.lateNote : p.state === 'off' ? 'ថ្ងៃឈប់ប្រចាំសប្តាហ៍' : 'មិនទាន់ Check-in') + (p.edited ? ' · ' + p.edited : '');

// Correct one person's times
const edit = ref(null), busy = ref(false);
function editAtt(p) { edit.value = { p, in: p.inTime, out: p.outTime, excuse: false, note: '' }; }
async function saveEdit() {
  const e = edit.value;
  busy.value = true;
  try {
    const r = await call('adminEditAttendance', s.token, s.day.date, e.p.id, e.in, e.out, e.excuse, e.note);
    edit.value = null;
    toast(`✔ បានកែ ${e.p.name}${r.inStatus ? ' · ' + inHours(r.inStatus) : ''}`, 'ok');
    loadDay();
  } catch (x) { toast(x.message, 'err'); }
  busy.value = false;
}

// Weekly days off
const off = reactive({ staff: '', date: '' });
const offStaff = computed({ get: () => off.staff || s.weekOffs.staff[0]?.id || '', set: (v) => { off.staff = v; } });
async function setWeekOff() {
  if (!offStaff.value || !off.date) return toast('សូមជ្រើសថ្ងៃ', 'err');
  const r = await api('adminSetWeekOff', offStaff.value, off.date);
  if (!r) return;
  toast(`✔ ${r.name} · ${r.date}`, 'ok');
  loadWeekOffs();
}
async function removeWeekOff(id) { if (await api('adminRemoveWeekOff', id)) loadWeekOffs(); }
</script>

<template>
  <section id="v-day" class="view on">
    <div class="hd2"><h2>វត្តមាន</h2></div>
    <SubTabs view="day" :tabs="[['cal', 'ថ្ងៃនេះ'], ['moon', 'ថ្ងៃឈប់']]" />
    <div v-if="s.pane.day === 0">
      <div class="bar"><input id="day" v-model="s.dayDate" type="date" @change="loadDay"><button class="btn ghost" @click="loadDay"><Icon name="refresh" /> Refresh</button></div>
      <div class="card"><h3>{{ s.day ? `បុគ្គលិក ${list.length} នាក់ · ${s.day.date}${s.day.holiday ? ' · ' + s.day.holiday : s.day.workDay ? '' : ' (ថ្ងៃឈប់)'}` : 'បុគ្គលិក' }}</h3>
        <div class="chips2"><button v-for="[k, label] in FILTERS" :key="k" type="button" :class="{ on: s.dayFilter === k }" @click="s.dayFilter = k">{{ label }} <b>{{ count(k) }}</b></button></div>
        <input v-model="s.dayFind" class="find" placeholder="ស្វែងរកឈ្មោះ ឬ ID">
        <div id="people">
          <div v-if="!s.day" class="empty">កំពុងផ្ទុក...</div>
          <div v-for="(p, i) in list" v-show="shown(p)" :key="p.id" class="person"><PersonAvatar :p="p" :i="i" /><div>
            <div class="nm">{{ p.name }} <span style="font-size:12px;font-weight:500;color:#46526E">ID {{ p.id }}</span><template v-if="p.role">{{ ' ' }}<span style="font-size:12px;font-weight:500;color:#b08a1e">· {{ p.role }}</span></template></div>
            <div class="dt">{{ detail(p) + (p.phone ? ' · ' : '') }}<a v-if="p.phone" :href="'tel:' + p.phone.replace(/[^0-9+]/g, '')" style="color:#1a3973;text-decoration:none"><Icon name="phone" /> {{ p.phone }}</a></div></div>
            <div class="right">
              <a v-if="p.photo" class="ic" target="_blank" title="Selfie" :href="safeUrl(p.photo)"><Icon name="camera" /></a>
              <a v-if="p.map" class="ic" target="_blank" title="ផែនទី" :href="safeUrl(p.map)"><Icon name="pin" /></a>
              <span class="badge" :class="BADGES[p.state]"><template v-if="p.state === 'leave'"><Icon name="cal" /> {{ p.leave }}</template><template v-else-if="p.state === 'off'"><Icon name="moon" /> ថ្ងៃឈប់</template><template v-else>{{ p.state === 'absent' ? 'មិនទាន់មក' : inHours(p.inStatus) }}</template></span>
              <button class="edit" title="កែ" @click="editAtt(p)"><Icon name="edit" /></button>
            </div></div>
          <div v-if="s.day && !list.length" class="empty">មិនទាន់មានបុគ្គលិកក្នុង tab Staff</div>
        </div></div>
    </div>
    <div v-else class="card">
      <h3><Icon name="moon" /> អ្នកណាឈប់ថ្ងៃណា (Sales, Engineering, QS)</h3>
      <div id="woList">
        <template v-for="(x, i) in s.weekOffs.list" :key="x.id">
          <div v-if="x.date !== s.weekOffs.list[i - 1]?.date" style="font-weight:700;margin-top:10px"><Icon name="cal" /> {{ WEEKDAYS[dow(x.date)] }} {{ x.date }}</div>
          <div class="person"><div><div class="nm">{{ x.name }}</div><div class="dt">{{ [x.dept, x.by].filter(Boolean).join(' · ') }}</div></div><div class="right"><span class="badge" :class="x.status === 'អនុញ្ញាត' ? 'b-ok' : 'b-wait'">{{ x.status }}</span><button class="edit" @click="removeWeekOff(x.id)">✕ លុប</button></div></div>
        </template>
        <div v-if="!s.weekOffs.list.length" class="empty">មិនទាន់មាន</div>
      </div>
      <div style="font-size:13px;color:var(--mut);margin:14px 0 6px">កំណត់ថ្ងៃឈប់ឲ្យបុគ្គលិកដោយផ្ទាល់</div>
      <div class="bar" style="margin:0">
        <select id="woStaff" v-model="offStaff" class="rolesel" style="width:auto;min-width:220px">
          <option v-for="p in s.weekOffs.staff" :key="p.id" :value="p.id">{{ p.name }} · {{ p.dept }}</option>
          <option v-if="!s.weekOffs.staff.length" value="">មិនទាន់មានបុគ្គលិកផ្នែកនេះ</option>
        </select>
        <input id="woDate" v-model="off.date" type="date">
        <button class="btn" @click="setWeekOff"><Icon name="save" /> កំណត់ថ្ងៃឈប់</button>
      </div>
    </div>

    <div v-if="edit" id="eaModal" class="psm" @click.self="edit = null"><div class="psbox">
      <h3 style="margin:0 0 4px"><Icon name="edit" /> កែវត្តមាន</h3><div style="color:#46526E;font-size:14px;margin-bottom:12px">{{ edit.p.name }} ({{ edit.p.id }}) · {{ s.day.date }}</div>
      <div class="grid">
        <label>ម៉ោងចូល<input id="eaIn" v-model="edit.in" type="time"></label>
        <label>ម៉ោងចេញ<input id="eaOut" v-model="edit.out" type="time"></label>
      </div>
      <label style="display:flex;gap:8px;align-items:center;margin:12px 0;font-size:15px"><input id="eaExcuse" v-model="edit.excuse" type="checkbox" style="width:20px;height:20px"> អនុញ្ញាត មិនរាប់ថាមកយឺត</label>
      <label style="font-size:13px;color:#46526E">មូលហេតុ / កំណត់សម្គាល់<input id="eaNote" v-model="edit.note" style="width:100%;margin-top:4px" placeholder="ឧ. ស្កេនមិនចូល / ទៅបំពេញការងារខាងក្រៅ"></label>
      <div style="font-size:12px;color:#46526E;margin-top:8px"><Icon name="info" /> ទុកម៉ោងទទេ = លុបការ Check-in/out ថ្ងៃនោះ</div>
      <div class="bar" style="margin:14px 0 0"><button class="btn" id="eaBtn" :disabled="busy" @click="saveEdit"><Icon name="save" /> រក្សាទុក</button><button class="btn ghost" @click="edit = null">បោះបង់</button></div>
    </div></div>
  </section>
</template>

<script setup>
import Icon from '../Icon.vue';
import { computed, reactive, ref } from 'vue';
import { call } from '../../shared/api.js';
import { BACKEND } from '../../shared/config.js';
import { safeUrl } from '../../shared/format.js';
import { toast } from '../../shared/toast.js';
import { ask } from '../ask.js';
import { api, signOut, openPassword, openUsers, s, tab } from '../store.js';

const me = computed(() => s.info.user), owner = computed(() => me.value.role === 'owner');
async function toggleLoginPin() {
  const on = await api('adminSetLoginPin', !s.info.loginPin);
  if (on === null) return;
  s.info.loginPin = on;
  toast(on ? '✔ បានបើក PIN: បុគ្គលិកត្រូវវាយ PIN ពេលចូល' : '✔ បានបិទ PIN: បុគ្គលិកចូលដោយ Staff ID តែប៉ុណ្ណោះ', 'ok');
}
async function leave() {
  if (!s.payDirty || (await ask('ប្រាក់ខែដែលកែ មិនទាន់រក្សាទុកទេ។ ចាកចេញ?'))) signOut();
}
async function saveOffMax() { if ((await api('adminSetOffMax', Number(s.weekOffs.max))) !== null) toast('✔ បានរក្សាទុក', 'ok'); }

// Projects (offices)
const f = reactive({ name: '', at: '', radius: '' }), editing = ref(''), busy = ref(false), nameBox = ref(null);
const people = (o) => s.staff.filter((p) => p.branch === o.name).length;
function ofHere() {
  if (!navigator.geolocation) return toast('ទូរស័ព្ទនេះមិនមាន GPS', 'err');
  toast('កំពុងរកទីតាំង...', 'info', true);
  navigator.geolocation.getCurrentPosition((p) => {
    f.at = `${p.coords.latitude.toFixed(6)}, ${p.coords.longitude.toFixed(6)}`;
    toast('✔ បានយកទីតាំង', 'ok');
  }, () => toast('សូមបើក Location ហើយចុច Allow', 'err'), { enableHighAccuracy: true, timeout: 15000 });
}
function editOffice(o) {
  editing.value = o.name;
  Object.assign(f, { name: o.name, at: `${o.lat}, ${o.lng}`, radius: o.radius });
  nameBox.value.focus();
}
function resetOffice() { editing.value = ''; Object.assign(f, { name: '', at: '', radius: '' }); }
async function saveOffice() {
  const m = f.at.match(/(-?\d+(?:\.\d+)?)\s*[, ]\s*(-?\d+(?:\.\d+)?)/);
  if (!m) return toast('សូមដាក់ទីតាំងជា Lat, Lng (ឧ. 11.53, 104.99)', 'err');
  busy.value = true;
  try {
    s.offices = await call('adminSaveOffice', s.token, { name: f.name, lat: +m[1], lng: +m[2], radius: f.radius }, editing.value);
    toast('✔ បានរក្សាទុកគម្រោង', 'ok');
    resetOffice();
  } catch (e) { toast(e.message, 'err'); }
  busy.value = false;
}
async function delOffice(o) {
  if (!(await ask(`លុបគម្រោង ${o.name}?`))) return;
  const list = await api('adminDeleteOffice', o.name);
  if (list) { s.offices = list; toast('✔ បានលុប', 'ok'); }
}
</script>

<template>
  <section id="v-set" class="view on">
    <div class="hd2"><h2>ការកំណត់</h2></div>
    <div class="card"><h3><Icon name="users" /> គណនីអ្នកប្រើ Admin</h3>
      <a href="#" v-if="owner" id="newAccLink" class="st" @click.prevent="openUsers(1)"><Icon name="plus" /> បង្កើតគណនីថ្មី<span>›</span></a>
      <a href="#" v-if="owner" id="usersLink" class="st" @click.prevent="openUsers(0)"><Icon name="list" /> បញ្ជីគណនី<span><em v-if="s.pendingUsers"> <span class="count">{{ s.pendingUsers }}</span></em> ›</span></a>
      <a href="#" v-if="owner" id="logLink" class="st" @click.prevent="tab('log')"><Icon name="file" /> កំណត់ត្រាការកែ<span>›</span></a>
      <a href="#" class="st" id="meLink" @click.prevent="openPassword()"><Icon name="key" /> ប្តូរពាក្យសម្ងាត់<span>{{ me.name || me.username }} ›</span></a>
    </div>
    <div class="card"><h3><Icon name="gear" /> ទូទៅ</h3>
      <a href="#" class="st" id="lpToggle" @click.prevent="toggleLoginPin"><Icon name="lock" /> PIN បុគ្គលិក<span>{{ s.info.loginPin ? 'បើក' : 'បិទ' }} ›</span></a>
      <a v-if="BACKEND !== 'java'" class="st" id="sheetLink" :href="safeUrl(s.info.sheetUrl)" target="_blank"><Icon name="file" /> បើក Google Sheet<span>›</span></a>
      <a href="#" class="st" style="color:#dc2626" @click.prevent="leave"><Icon name="logout" /> ចាកចេញ<span>›</span></a>
    </div>
    <div class="card"><h3><Icon name="moon" /> ថ្ងៃឈប់</h3>
      <div style="font-size:13px;color:var(--mut);margin:14px 0 6px">អតិបរមាប៉ុន្មាននាក់ឈប់ក្នុងមួយថ្ងៃ ក្នុងផ្នែកមួយ (0 = មិនកំណត់)</div>
      <div class="bar" style="margin:0">
        <input id="woMax" v-model="s.weekOffs.max" type="number" min="0" max="200" style="width:110px">
        <button class="btn" @click="saveOffMax"><Icon name="save" /> រក្សាទុក</button>
      </div>
    </div>
    <div class="card">
      <h3><Icon name="building" /> គម្រោង</h3>
      <div class="dt" style="font-size:13px;color:var(--mut);margin:-4px 0 8px">បុគ្គលិកត្រូវ Check-in នៅក្នុងរង្វង់ចម្ងាយនៃគម្រោងរបស់ខ្លួន</div>
      <div id="ofList">
        <div v-for="o in s.offices" :key="o.name" class="ofrow"><div class="ic"><Icon name="building" /></div><div><div class="nm">{{ o.name }}</div><div class="dt"><Icon name="pin" /> {{ o.lat }}, {{ o.lng }} · {{ o.radius }}m · <Icon name="users" /> {{ people(o) }} នាក់</div></div><div class="right"><a class="edit" target="_blank" :href="`https://maps.google.com/?q=${o.lat},${o.lng}`"><Icon name="map" /></a><button class="edit" @click="editOffice(o)"><Icon name="edit" /></button><button class="edit" style="color:#dc2626" @click="delOffice(o)"><Icon name="trash" /></button></div></div>
        <div v-if="!s.offices.length" class="empty">មិនទាន់មានគម្រោង</div>
      </div>
      <div class="grid" style="margin-top:12px">
        <label>ឈ្មោះគម្រោង *<input id="ofName" ref="nameBox" v-model="f.name" placeholder="ឧ. MK6"></label>
        <label>ទីតាំង (Lat, Lng) * <a href="#" @click.prevent="ofHere"><Icon name="pin" /> យកទីតាំងខ្ញុំឥឡូវ</a><input id="ofLL" v-model="f.at" placeholder="ឧ. 11.532968, 104.993419"></label>
        <label>ចម្ងាយអនុញ្ញាត (ម៉ែត្រ)<input id="ofRad" v-model="f.radius" type="number" min="20" placeholder="200"></label>
      </div>
      <div class="dt" style="font-size:12px;color:var(--mut);margin-top:6px"><Icon name="info" /> ក្នុង Google Maps ចុចសង្កត់លើទីតាំង → copy លេខ (ឧ. 11.53, 104.99) → paste ទីនេះ</div>
      <div class="bar" style="margin:12px 0 0">
        <button class="btn" id="ofBtn" :disabled="busy" @click="saveOffice"><Icon name="save" /> រក្សាទុកគម្រោង</button>
        <button v-if="editing" id="ofCancel" class="btn ghost" @click="resetOffice">បោះបង់ការកែ</button>
      </div>
    </div>
  </section>
</template>

<script setup>
import Icon from '../Icon.vue';
import { computed, reactive, ref, watch } from 'vue';
import { call } from '../../shared/api.js';
import { isPhoto, safeUrl } from '../../shared/format.js';
import { pickPhoto } from '../../shared/photo.js';
import { toast } from '../../shared/toast.js';
import { exportStaff } from '../excel.js';
import PersonAvatar from '../PersonAvatar.vue';
import SubTabs from '../SubTabs.vue';
import { loadStaff, s } from '../store.js';

const loading = ref(true), busy = ref(false);
async function load() { loading.value = !s.staff.length; await loadStaff(); loading.value = false; }
watch(() => s.staffAsked, load, { immediate: true }); // each time the menu is tapped

const detail = (p) => [p.role, p.access === 'HR' && 'HR អនុញ្ញាត', p.access === 'ADMIN' && 'Admin', p.dept && (p.access === 'Y' ? 'Manager ' : '') + p.dept,
  p.branch, p.phone, p.salary && '$' + p.salary].filter(Boolean).join(' · ') || '-';
const matches = (p) => `${p.name} ID ${p.id} ${detail(p)} ${p.onProbation ? 'សាកល្បងដល់ ' + p.probationEnd : 'AL នៅសល់ ' + p.left} កែ`.toLowerCase().includes(s.staffFind.trim().toLowerCase());
const depts = computed(() => [...new Set(s.staff.map((p) => p.dept).filter(Boolean))].sort());
const owner = computed(() => s.info.user.role === 'owner');

// Add / edit form
const EMPTY = { id: '', name: '', role: '', phone: '', email: '', al: '', probationEnd: '', branch: '', birthday: '', joinDate: '', salary: '', payPin: '',
  gender: '', marital: '', dept: '', idCard: '', nssfNo: '', status: 'Active', access: '' };
const f = reactive({ ...EMPTY }), editing = ref(null);
const photos = reactive({ photo: '', idPhoto: '', nssfPhoto: '' });
let changed = {}; // only photos that changed are sent; '' means delete
function setPhoto(k, v) { photos[k] = v; changed[k] = v; }
async function pickProfile() { setPhoto('photo', await pickPhoto({ max: 240, quality: 0.75, square: true })); }
async function pickDoc(k) { setPhoto(k, await pickPhoto({ max: 1400, quality: 0.82 })); }

function fill(p) {
  editing.value = p;
  changed = {};
  for (const k in EMPTY) f[k] = p ? p[k] || '' : EMPTY[k];
  for (const k in photos) photos[k] = p?.[k] || '';
}
function editStaff(p) { fill(p); s.pane.staff = 1; window.scrollTo(0, 0); }
function resetForm() { fill(null); s.pane.staff = 0; }
async function saveStaff() {
  busy.value = true;
  toast('កំពុងរក្សាទុក...', 'info', true);
  try {
    const r = await call('adminSaveStaff', s.token, { ...f, ...changed }, editing.value?.id || '');
    toast(`✔ ${r.added ? 'បានបន្ថែម ' : 'បានកែ '}${r.name} (${r.id})${r.payPin ? ' · PIN: ' + r.payPin : ''}`, 'ok');
    if (r.adminPw) s.newAdmin = r;
    resetForm();
    load();
  } catch (e) { toast(e.message, 'err'); }
  busy.value = false;
}
</script>

<template>
  <section id="v-staff" class="view on">
    <div class="hd2"><h2>បុគ្គលិក</h2></div>
      <SubTabs view="staff" :tabs="[['list', 'បញ្ជី'], ['plus', 'បន្ថែម / កែ']]" />
    <div v-if="s.pane.staff === 0">
    <div class="card"><div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap"><h3 style="margin:0">{{ loading ? 'បុគ្គលិក' : `បុគ្គលិកទាំងអស់ ${s.staff.length} នាក់` }}</h3><button class="btn ghost" @click="exportStaff"><Icon name="down" /> ទាញយក Masterlist Excel</button></div><input class="find" id="sfFind" v-model="s.staffFind" placeholder="ស្វែងរកឈ្មោះ ID ឬផ្នែក" style="margin-top:12px"><div id="staffList" style="margin-top:10px">
        <div v-if="loading" class="empty">កំពុងផ្ទុក...</div>
        <template v-else>
          <div v-for="(p, i) in s.staff" v-show="matches(p)" :key="p.id" class="person"><PersonAvatar :p="p" :i="i" /><div><div class="nm">{{ p.name }} <span style="font-size:12px;color:#46526E">ID {{ p.id }}</span></div><div class="dt">{{ detail(p) }}</div></div><div class="right">
            <span v-if="p.onProbation" class="badge b-wait"><Icon name="clock" /> សាកល្បងដល់ {{ p.probationEnd }}</span><span v-else class="badge b-leave">AL នៅសល់ {{ p.left }}</span><button class="edit" @click="editStaff(p)"><Icon name="edit" /> កែ</button></div></div>
          <div v-if="!s.staff.length" class="empty">មិនទាន់មានបុគ្គលិក</div>
        </template>
      </div></div>
    </div>
    <div v-else>
    <div class="card">
      <h3 id="sfTitle"><template v-if="editing">កែព័ត៌មាន {{ editing.name }}</template><template v-else><Icon name="plus" /> បន្ថែមបុគ្គលិកថ្មី</template></h3>
      <div class="phrow">
        <div class="av big"><img v-if="isPhoto(photos.photo)" :src="photos.photo" alt=""><Icon v-else name="user" /></div>
        <div><button class="edit" @click="pickProfile"><Icon name="camera" /> ដាក់រូប Profile</button>
        <button v-if="photos.photo" class="edit" style="color:#dc2626" @click="setPhoto('photo', '')">✕ លុបរូប</button>
        <div style="font-size:12px;color:#46526E;margin-top:4px">ជ្រើសរូប ឬថតរូប (កាត់ជាការ៉េដោយស្វ័យប្រវត្តិ)</div></div>
      </div>
      <details class="g" open><summary>① ព័ត៌មានចាំបាច់</summary><div class="grid">
        <label>Staff ID *<input id="sfId" v-model="f.id" placeholder="ឧ. S010"></label>
        <label>ឈ្មោះ *<input id="sfName" v-model="f.name" placeholder="ឧ. សុខ ដារ៉ា"></label>
        <label>តួនាទី<input id="sfRole" v-model="f.role" placeholder="ឧ. IT Support"></label>
        <label>លេខទូរស័ព្ទ<input id="sfPhone" v-model="f.phone" inputmode="tel" placeholder="ឧ. 012 345 678"></label>
        <label>ផ្នែក (Dept.) · Sales, Engineering, QS ឈប់ ១ថ្ងៃ/សប្តាហ៍<input id="sfDept" v-model="f.dept" list="deptList" placeholder="ឧ. Sales"><datalist id="deptList"><option v-for="d in depts" :key="d" :value="d"></option></datalist></label>
        <label>គម្រោង<input id="sfBranch" v-model="f.branch" list="branchList" placeholder="ឧ. MK5"><datalist id="branchList"><option v-for="o in s.offices" :key="o.name" :value="o.name"></option></datalist></label>
        <div style="grid-column:1/-1"><div style="font-size:14px;color:#46526E;margin-bottom:6px"><Icon name="check" /> សិទ្ធិ: Staff · Manager · HR · Admin (ជ្រើស ១)</div>
          <select id="sfAccess" v-model="f.access" class="rolesel" :disabled="!owner && f.access === 'ADMIN'">
            <option value="">Staff · បុគ្គលិកធម្មតា ផ្ញើសំណើ</option>
            <option value="Y">Manager · ពិនិត្យសំណើក្រុមខ្លួនមុន</option>
            <option value="HR">HR · សម្រេចចុងក្រោយ បន្ទាប់ពី Manager</option>
            <option value="ADMIN" :disabled="!owner && f.access !== 'ADMIN'">Admin · ចូលទំព័រ Admin (មានតែ Admin ធំ ផ្តល់បាន)</option>
          </select>
          <div v-if="f.access === 'ADMIN'" style="font-size:12px;color:#8A6A10;margin-top:6px"><Icon name="shield" /> username ចូល Admin = Staff ID។ ពាក្យសម្ងាត់បណ្តោះអាសន្ន នឹងបង្ហាញពេលរក្សាទុក។</div></div>
      </div></details>
      <details class="g"><summary>② ប្រាក់ខែ និង PIN</summary><div class="grid">
        <label><Icon name="money" /> ប្រាក់ខែគោល (USD)<input id="sfSalary" v-model="f.salary" inputmode="decimal" placeholder="ឧ. 450"></label>
        <label><Icon name="lock" /> PIN ចូល Check-in + Payslip (4-6 ខ្ទង់ · ទុកទទេ = បង្កើតស្វ័យប្រវត្តិ)<input id="sfPayPin" v-model="f.payPin" inputmode="numeric" maxlength="6" placeholder="ឧ. 2580"></label>
        <label>ច្បាប់ AL (ថ្ងៃ/ឆ្នាំ)<input id="sfAl" v-model="f.al" type="number" min="0" placeholder="ទុកទទេ = លំនាំដើម"></label>
        <label><Icon name="clock" /> សាកល្បងដល់ថ្ងៃ (ទុកទទេ = បុគ្គលិកពេញសិទ្ធិ)<input id="sfProb" v-model="f.probationEnd" type="date"></label>
      </div></details>
      <details class="g"><summary>③ ព័ត៌មានផ្ទាល់ខ្លួន និងឯកសារ</summary><div class="grid">
        <label>ថ្ងៃខែឆ្នាំកំណើត<input id="sfBirth" v-model="f.birthday" type="date"></label>
        <label>ថ្ងៃចូលធ្វើការ<input id="sfJoin" v-model="f.joinDate" type="date"></label>
        <label>ភេទ<select id="sfGender" v-model="f.gender"><option value=""></option><option value="ប្រុស / M">ប្រុស / M</option><option value="ស្រី / F">ស្រី / F</option></select></label>
        <label>ស្ថានភាពគ្រួសារ<select id="sfMarital" v-model="f.marital"><option value=""></option><option value="នៅលីវ / Single">នៅលីវ / Single</option><option value="រៀបការ / Married">រៀបការ / Married</option></select></label>
        <label>Email (សម្រាប់កត់ត្រាតែប៉ុណ្ណោះ · មិនផ្ញើ Gmail)<input id="sfEmail" v-model="f.email" type="email" placeholder="ជម្រើស"></label>
        <label>លេខអត្តសញ្ញាណប័ណ្ណ<input id="sfIdCard" v-model="f.idCard">
          <span class="idup"><button type="button" class="edit" @click="pickDoc('idPhoto')"><Icon name="clip" /> Upload រូបអត្តសញ្ញាណប័ណ្ណ</button><span><img v-if="isPhoto(photos.idPhoto)" :src="photos.idPhoto" alt=""><a v-else-if="photos.idPhoto" class="photo" target="_blank" :href="safeUrl(photos.idPhoto)"><Icon name="image" /> មើលរូប</a></span><button v-if="photos.idPhoto" type="button" class="edit" style="color:#dc2626" @click="setPhoto('idPhoto', '')">✕</button></span></label>
        <label>លេខ ប.ស.ស (NSSF)<input id="sfNssf" v-model="f.nssfNo">
          <span class="idup"><button type="button" class="edit" @click="pickDoc('nssfPhoto')"><Icon name="clip" /> Upload រូបកាត ប.ស.ស</button><span><img v-if="isPhoto(photos.nssfPhoto)" :src="photos.nssfPhoto" alt=""><a v-else-if="photos.nssfPhoto" class="photo" target="_blank" :href="safeUrl(photos.nssfPhoto)"><Icon name="image" /> មើលរូប</a></span><button v-if="photos.nssfPhoto" type="button" class="edit" style="color:#dc2626" @click="setPhoto('nssfPhoto', '')">✕</button></span></label>
        <label>ស្ថានភាព<select id="sfStatus" v-model="f.status"><option value="Active">Active</option><option value="Inactive">Inactive</option></select></label>
      </div></details>
      <div class="bar" style="margin:14px 0 0">
        <button class="btn" id="sfBtn" :disabled="busy" @click="saveStaff"><Icon name="save" /> រក្សាទុក</button>
        <button v-if="editing" id="sfCancel" class="btn ghost" @click="resetForm">បោះបង់ការកែ</button>
      </div>
    </div>
    </div>
  </section>
</template>

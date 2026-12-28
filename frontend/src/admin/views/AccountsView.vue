<script setup>
import Icon from '../Icon.vue';
import { reactive, ref } from 'vue';
import { call } from '../../shared/api.js';
import { toast } from '../../shared/toast.js';
import { ask, tell } from '../ask.js';
import SubTabs from '../SubTabs.vue';
import { api, s, tab } from '../store.js';

const STATUS = { active: ['សកម្ម', 'b-ok'], pending: ['រង់ចាំអនុញ្ញាត', 'b-wait'], disabled: ['បិទ', 'b-no'] };
const users = ref(null);
async function loadUsers() {
  users.value = (await api('adminListUsers')) || [];
  s.pendingUsers = users.value.filter((u) => u.status === 'pending').length;
}
loadUsers();
async function act(u, action) {
  if (action === 'delete' && !(await ask(`លុបគណនី ${u.username}?`))) return;
  const r = await api('adminUserAction', u.username, action);
  if (!r) return;
  if (r.tempPassword) await tell(`ពាក្យសម្ងាត់បណ្តោះអាសន្នរបស់ ${u.username}: ${r.tempPassword}\nសូមប្រាប់គាត់ផ្ទាល់។ គាត់ត្រូវប្តូរថ្មីពេលចូល។`);
  else toast('✔ រួចរាល់', 'ok');
  loadUsers();
}

const f = reactive({ name: '', user: '', role: 'admin', pw: '' }), done = ref(null), busy = ref(false);
async function createUser() {
  const name = f.name.trim(), user = f.user.trim().toLowerCase(), pw = f.pw.trim();
  if (!name || !user || !pw) return toast('សូមបំពេញឲ្យគ្រប់', 'err');
  if (pw.length < 6) return toast('ពាក្យសម្ងាត់ ត្រូវមានយ៉ាងហោចណាស់ ៦ តួ', 'err');
  busy.value = true;
  done.value = null;
  try {
    done.value = { user: (await call('adminCreateUser', s.token, user, name, pw, f.role)).username, pw };
    Object.assign(f, { name: '', user: '', pw: '' });
    loadUsers();
  } catch (e) { toast(e.message, 'err'); }
  busy.value = false;
}
</script>

<template>
  <section id="v-acc" class="view on">
    <div class="hd2"><button @click="tab('set')">‹ ការកំណត់</button><h2>គណនី Admin</h2></div>
      <SubTabs view="acc" :tabs="[['list', 'បញ្ជីគណនី'], ['plus', 'បង្កើតគណនីថ្មី']]" />
    <div v-if="s.pane.acc === 0"><div class="card">
      <div id="usersList">
          <div v-if="!users" class="empty">កំពុងផ្ទុក...</div>
          <div v-for="u in users" :key="u.username" class="urow">
            <div style="flex:1;min-width:180px"><b>{{ u.name }}</b> <span style="font-size:12px;color:#46526E">@{{ u.username }}</span><template v-if="u.role === 'owner'">{{ ' ' }}<span class="badge b-leave"><Icon name="crown" /> Admin ធំ</span></template><div style="font-size:12px;color:#46526E">ចូលចុងក្រោយ: {{ u.last || '-' }}</div></div>
            <span class="badge" :class="(STATUS[u.status] || [])[1]">{{ (STATUS[u.status] || [u.status])[0] }}</span>
            <span v-if="u.me" style="font-size:12px;color:#46526E">(អ្នក)</span>
            <template v-else>
              <button v-if="u.status !== 'active'" class="ub" style="background:#dcfce7;color:#166534" @click="act(u, 'approve')"><Icon name="check" /> អនុញ្ញាត</button>
              <button v-else class="ub" @click="act(u, 'disable')"><Icon name="ban" /> បិទ</button>
              <button class="ub" @click="act(u, 'reset')"><Icon name="refresh" /> Reset</button>
              <button v-if="u.role === 'owner'" class="ub" @click="act(u, 'admin')"><Icon name="down2" /> Admin ធម្មតា</button>
              <button v-else class="ub" @click="act(u, 'owner')"><Icon name="crown" /> ធ្វើជា Admin ធំ</button>
              <button class="ub" style="color:#dc2626" @click="act(u, 'delete')"><Icon name="trash" /></button>
            </template>
          </div>
        </div>
    </div></div>
    <div v-else><div class="card">
      <h3><Icon name="plus" /> បង្កើតគណនីថ្មី</h3>
      <div class="grid">
        <label>ឈ្មោះពេញ *<input id="naName" v-model="f.name" placeholder="ឧ. សុខ ដារ៉ា"></label>
        <label>ឈ្មោះអ្នកប្រើ (username) *<input id="naUser" v-model="f.user" placeholder="ឧ. dara.hr" autocapitalize="none" autocomplete="off"></label>
        <label>សិទ្ធិ<select id="naRole" v-model="f.role"><option value="admin">Admin ធម្មតា · ប្រើប្រាស់ប្រចាំថ្ងៃ</option><option value="owner">Admin ធំ · គ្រប់គ្រងគណនីបានផង</option></select></label>
        <label>ពាក្យសម្ងាត់បណ្តោះអាសន្ន (យ៉ាងតិច ៦ តួ) *<input id="naPw" v-model="f.pw" autocomplete="off"></label>
      </div>
      <div style="font-size:13px;color:var(--mut);margin-top:8px"><Icon name="info" /> ប្រាប់ឈ្មោះអ្នកប្រើ និងពាក្យសម្ងាត់ទៅគាត់ផ្ទាល់។ ចូលលើកដំបូង គាត់ត្រូវដាក់ពាក្យសម្ងាត់ផ្ទាល់ខ្លួន។</div>
      <div class="bar" style="margin:14px 0 0"><button class="btn" id="naBtn" :disabled="busy" @click="createUser"><Icon name="check" /> បង្កើតគណនី</button></div>
      <div v-if="done" id="naDone" style="background:#dcfce7;border-radius:16px;padding:14px 16px;margin-top:12px;line-height:1.9"><Icon name="check" /> <b>បានបង្កើតគណនី</b><br>ឈ្មោះអ្នកប្រើ៖ <b>{{ done.user }}</b><br>ពាក្យសម្ងាត់បណ្តោះអាសន្ន៖ <b>{{ done.pw }}</b></div>
    </div></div>
  </section>
</template>

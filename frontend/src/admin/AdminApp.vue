<script setup>
import { computed, onBeforeUnmount, onMounted } from 'vue';
import { COMPANY, LOGO } from '../shared/config.js';
import LangButton from '../shared/LangButton.vue';
import ToastBox from '../shared/ToastBox.vue';
import AskDialog from './AskDialog.vue';
import { excelFile } from './excel.js';
import Icon from './Icon.vue';
import NewAdminDialog from './NewAdminDialog.vue';
import { openDay, openPassword, s, tab } from './store.js';
import AccountsView from './views/AccountsView.vue';
import DayView from './views/DayView.vue';
import ExcelDialog from './views/ExcelDialog.vue';
import HomeView from './views/HomeView.vue';
import LoginView from './views/LoginView.vue';
import LogView from './views/LogView.vue';
import MonthView from './views/MonthView.vue';
import PasswordDialog from './views/PasswordDialog.vue';
import PayView from './views/PayView.vue';
import RequestsView from './views/RequestsView.vue';
import SettingsView from './views/SettingsView.vue';
import StaffView from './views/StaffView.vue';

const VIEWS = { home: HomeView, day: DayView, req: RequestsView, staff: StaffView, month: MonthView, pay: PayView, set: SettingsView, acc: AccountsView, log: LogView };
const NAV = [['home', 'home', 'ទំព័រដើម'], ['day', 'users', 'វត្តមាន'], ['req', 'inbox', 'សំណើ'], ['staff', 'user', 'បុគ្គលិក'],
  ['month', 'chart', 'របាយការណ៍', true], ['pay', 'money', 'ប្រាក់ខែ', true], ['set', 'gear', 'ការកំណត់', true]]; // true = under "More" on a phone
const navOn = computed(() => (s.view === 'acc' || s.view === 'log' ? 'set' : s.view));
const me = computed(() => s.info.user), myName = computed(() => me.value.name || me.value.username);

// Payroll typed but not saved: ask before the page closes
const warn = (e) => { if (s.payDirty) e.preventDefault(); };
onMounted(() => window.addEventListener('beforeunload', warn));
onBeforeUnmount(() => window.removeEventListener('beforeunload', warn));
</script>

<template>
  <LoginView v-if="!s.info" />

  <div v-else id="appView">
    <aside class="side">
      <div class="sbrand"><img :src="LOGO" alt=""><div><b>BM Attendance</b><small>{{ COMPANY }}</small></div></div>
      <nav id="nav" :class="{ open: s.more }">
        <button v-for="[v, icon, label, extra] in NAV" :id="'nav-' + v" :key="v" type="button" :class="{ on: navOn === v, x: extra }" @click="v === 'day' ? openDay('all') : tab(v)"><Icon :name="icon" /><span>{{ label }}</span><em v-if="v === 'req'" id="pendCount">{{ s.requests.pending.length || '' }}</em><em v-if="v === 'set'" id="setCount">{{ s.pendingUsers || '' }}</em></button>
        <button id="moreBtn" type="button" @click="s.more = !s.more"><Icon name="more" /><span>ច្រើនទៀត</span></button>
      </nav>
      <div class="sme" @click="openPassword()"><div class="av">{{ (myName || 'A').charAt(0) }}</div><div><b>{{ myName }}</b><small>{{ me.role === 'owner' ? 'Admin ធំ' : 'Admin' }}</small></div></div>
    </aside>

    <div class="main">
      <div class="tbar">
        <img :src="LOGO" alt=""><b>BM Attendance</b>
        <LangButton />
      </div>
      <!-- KeepAlive: what you typed on these screens stays when you open another screen -->
      <KeepAlive :include="['PayView', 'StaffView', 'MonthView', 'RequestsView']"><component :is="VIEWS[s.view]" /></KeepAlive>
    </div>
  </div>

  <PasswordDialog v-if="s.password" />
  <NewAdminDialog v-if="s.newAdmin" />
  <ExcelDialog v-if="excelFile" />
  <AskDialog />
  <ToastBox />
</template>

<script setup>
import { COMPANY, COMPANY_EN, LOGO } from '../shared/config.js';
import LangButton from '../shared/LangButton.vue';
import ToastBox from '../shared/ToastBox.vue';
import { go, s } from './store.js';
import AvatarImage from './AvatarImage.vue';
import IdCard from './IdCard.vue';
import LoginView from './views/LoginView.vue';
import HomeView from './views/HomeView.vue';
import AttendView from './views/AttendView.vue';
import LeaveView from './views/LeaveView.vue';
import LateView from './views/LateView.vue';
import FixView from './views/FixView.vue';
import OffView from './views/OffView.vue';
import ResultView from './views/ResultView.vue';
import HolidaysView from './views/HolidaysView.vue';
import ProfileView from './views/ProfileView.vue';
import PayView from './views/PayView.vue';
import DecideView from './views/DecideView.vue';

const VIEWS = {
  home: HomeView, attend: AttendView, leave: LeaveView, late: LateView, fix: FixView, off: OffView,
  result: ResultView, holidays: HolidaysView, profile: ProfileView, pay: PayView, team: DecideView, hr: DecideView,
};
const NAV = [['home', '🏠', 'ទំព័រដើម'], ['history', '🕘', 'ប្រវត្តិ'], ['attend', '✓', 'វត្តមាន'], ['leave', '📝', 'សុំច្បាប់'], ['profile', '👤', 'ខ្ញុំ']];
</script>

<template>
  <LoginView v-if="!s.staff" />

  <div v-else id="appView" :key="s.staff.id" class="app">
    <header class="topbar">
      <div class="tb-brand"><img :src="LOGO" alt=""><div><div class="kh">{{ COMPANY }}</div><div class="en">{{ COMPANY_EN }}</div></div></div>
      <div class="tb-right"><LangButton /><button id="avTop" class="avatar" @click="go('profile')"><AvatarImage /></button></div>
    </header>

    <div class="wrap">
      <!-- KeepAlive: what you typed in a form stays there when you open another screen -->
      <KeepAlive exclude="PayView"><component :is="VIEWS[s.view]" :key="s.view" /></KeepAlive>
      <IdCard v-if="s.showCard" />
    </div>

    <nav class="nav"><div class="in">
      <button v-for="[v, icon, label] in NAV" :id="'n-' + v" :key="v" :class="{ on: s.nav === v, center: v === 'attend' }" @click="go(v)"><span :class="v === 'attend' ? 'cbtn' : 'ic'">{{ icon }}</span>{{ label }}</button>
    </div></nav>
  </div>

  <ToastBox />
</template>

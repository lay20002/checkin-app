<script setup>
import { COMPANY, COMPANY_EN, LOGO } from '../shared/config.js';
import AvatarImage from './AvatarImage.vue';
import { s } from './store.js';
</script>

<template>
  <div id="idModal" class="modal" @click.self="s.showCard = false">
    <div class="idcard">
      <div class="idtop"><img :src="LOGO" alt=""><div><b>{{ COMPANY }}</b><small>{{ COMPANY_EN }}</small></div></div>
      <div class="idph"><AvatarImage /></div>
      <div class="idname">{{ s.staff.name }}</div>
      <div class="idrole">{{ [s.staff.role, s.staff.branch].filter(Boolean).join(' | ') }}</div>
      <div class="idno">ID: {{ s.staff.id }}</div>
      <button class="btn" @click="s.showCard = false">បិទ</button>
    </div>
  </div>
</template>

<script setup>
import { lang, toggleLang } from './i18n.js';
</script>

<template>
  <button type="button" class="langbtn" @click="toggleLang">{{ lang === 'en' ? 'ខ្មែរ' : 'EN' }}</button>
</template>

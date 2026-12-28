<script setup>
import Icon from './Icon.vue';
import { s } from './store.js';

defineProps({ view: String, tabs: Array }); // tabs: [icon, label]
</script>

<template>
  <div :id="'sm-' + view" class="smenu">
    <button v-for="([icon, label], i) in tabs" :key="i" :class="{ on: s.pane[view] === i }" @click="s.pane[view] = i"><Icon :name="icon" /> {{ label }}</button>
  </div>
</template>

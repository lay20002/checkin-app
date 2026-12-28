<script setup>
/** The round menu inside a screen: New / Waiting / Results */
import { s, setPane } from './store.js';

defineProps({ view: String, tabs: Array }); // tabs: [label, number]
</script>

<template>
  <div :id="'sm-' + view" class="smenu">
    <button v-for="([label, n], i) in tabs" :key="i" type="button" :class="{ on: s.pane[view] === i }" @click="setPane(view, i)">{{ label }}<em>{{ n || '' }}</em></button>
  </div>
</template>

<script setup>
import { ICONS } from './icons.js';

defineProps({ name: String });
</script>

<template><svg class="i" viewBox="0 0 24 24" aria-hidden="true" v-html="ICONS[name]"></svg></template>

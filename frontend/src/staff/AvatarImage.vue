<script setup>
import { isPhoto } from '../shared/format.js';
import { s } from './store.js';
</script>

<template><img v-if="isPhoto(s.staff.photo)" :src="s.staff.photo" alt=""><template v-else>{{ (s.staff.name || '?').charAt(0) }}</template></template>

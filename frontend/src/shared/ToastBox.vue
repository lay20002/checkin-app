<script setup>
import { toastState } from './toast.js';
</script>

<template>
  <div id="toast" class="toast" :class="toastState.kind" role="status">{{ toastState.text }}</div>
</template>

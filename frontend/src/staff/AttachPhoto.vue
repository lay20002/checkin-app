<script setup>
import { pickPhoto } from '../shared/photo.js';

const photo = defineModel({ type: String });
async function pick() { if (!photo.value) photo.value = await pickPhoto(); }
</script>

<template>
  <div class="attach" @click="pick">
    <template v-if="photo"><img :src="photo" alt=""><span>រូបបានភ្ជាប់</span><span class="x" @click.stop="photo = ''">✕ លុប</span></template>
    <span v-else>📷 ថតរូប ឬជ្រើសរូប</span>
  </div>
</template>

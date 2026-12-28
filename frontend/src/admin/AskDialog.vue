<script setup>
import { askState } from './ask.js';

const vFocus = { mounted: (el) => el.focus() };
</script>

<template>
  <div v-if="askState.done" id="askModal" class="psm" style="z-index:60" @click.self="askState.done(false)" @keydown.esc="askState.done(false)">
    <div class="psbox" role="alertdialog" aria-modal="true">
      <div style="font-size:15px;line-height:1.7;white-space:pre-line">{{ askState.text }}</div>
      <div class="bar" style="margin:14px 0 0">
        <button id="askYes" v-focus class="btn" @click="askState.done(true)">យល់ព្រម</button>
        <button v-if="askState.yesNo" class="btn ghost" @click="askState.done(false)">បោះបង់</button>
      </div>
    </div>
  </div>
</template>

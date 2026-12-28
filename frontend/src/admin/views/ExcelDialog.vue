<script setup>
import Icon from '../Icon.vue';
import { ref } from 'vue';
import { BACKEND } from '../../shared/config.js';
import { safeUrl } from '../../shared/format.js';
import { closeExcel, excelFile, excelBase64 } from '../excel.js';
import { api } from '../store.js';

const sending = ref(false), driveUrl = ref('');
async function xlDrive() {
  sending.value = true;
  const r = await api('adminSaveXlsx', excelFile.value.name, excelBase64());
  if (r) driveUrl.value = r.url;
  sending.value = false;
}
const closeSoon = () => setTimeout(closeExcel, 800);
</script>

<template>
  <div id="dlModal" class="psm" @click.self="closeExcel"><div class="psbox" style="text-align:center">
    <div style="font-size:42px"><Icon name="chart" /></div>
    <h3 style="margin:4px 0">Excel រួចរាល់</h3>
    <div style="color:#46526E;font-size:13px;margin-bottom:14px;word-break:break-all">{{ excelFile.name }} ({{ Math.max(1, Math.round(excelFile.bytes.length / 1024)) }} KB)</div>
    <a id="dlLink" class="btn" style="display:block;text-decoration:none;margin-bottom:10px" target="_blank" rel="noopener" :href="excelFile.url" :download="excelFile.name" @click="closeSoon"><Icon name="down" /> ទាញយក Excel</a>
    <template v-if="BACKEND !== 'java'">
    <button v-if="!driveUrl" id="dlDrive" class="btn ghost" style="width:100%" :disabled="sending" @click="xlDrive">{{ sending ? 'កំពុងផ្ញើទៅ Drive...' : 'បើកតាម Google Drive' }}</button>
    <a v-else :href="safeUrl(driveUrl)" class="btn" style="display:block;text-decoration:none;background:#16a34a" target="_blank" rel="noopener">✔ ចុចទីនេះ ដើម្បីទាញយកពី Drive</a>
    <div style="font-size:12px;color:#46526E;margin-top:10px"><Icon name="info" /> បើប៊ូតុងទី១ មិនទាញយក សូមប្រើ Google Drive</div>
    </template>
    <button class="btn ghost" style="margin-top:10px;width:100%" @click="closeExcel">បិទ</button>
  </div></div>
</template>

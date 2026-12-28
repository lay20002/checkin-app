<script setup>
import { toast } from '../../shared/toast.js';
import AvatarImage from '../AvatarImage.vue';
import { go, signOut, s } from '../store.js';
import { period, shortDate } from '../text.js';
</script>

<template>
  <section id="v-profile" class="view on">
    <h2 class="ptitle">ប្រវត្តិរូបខ្ញុំ</h2>
    <div class="card pcard" style="cursor:pointer" @click="s.showCard = true">
      <div class="avatar big-av"><AvatarImage /></div>
      <div class="pinfo">
        <div class="pname">{{ s.staff.name }}</div>
        <div class="prole">{{ [s.staff.role, s.staff.branch].filter(Boolean).join(' | ') }}</div>
        <div class="pbtns"><button class="pill">🪪 ID CARD</button><span class="pill ghost">🆔 {{ s.staff.id }}</span></div>
      </div>
      <span class="chev">›</span>
    </div>

    <div class="card info">
      <h3>ព័ត៌មានការងារ</h3>
      <div class="irow"><span>ថ្ងៃខែឆ្នាំកំណើត</span><b>{{ shortDate(s.staff.birthday, true) }}</b></div>
      <div class="irow"><span>ថ្ងៃចូលធ្វើការ</span><b>{{ shortDate(s.staff.joinDate) }}</b></div>
      <div class="irow"><span>ថ្ងៃបញ្ចប់សាកល្បង</span><b>{{ shortDate(s.staff.probationEnd) }}</b></div>
      <div class="irow"><span>រយៈពេលធ្វើការ</span><b>{{ period(s.staff.joinDate) }}</b></div>
      <div class="irow"><span>លេខទូរស័ព្ទ</span><b>{{ s.staff.phone || '-' }}</b></div>
    </div>

    <h4 class="sec2">ច្បាប់ និងវត្តមាន</h4>
    <div class="menu plain">
      <button id="p-pay" class="mrow" @click="go('pay')"><span class="mt">💰 Payslip ប្រាក់ខែ</span><span class="go">›</span></button>
      <button class="mrow" @click="go('leave')"><span class="mt">🏖 ច្បាប់ AL នៅសល់</span><span class="tag">{{ s.staff.onProbation ? '⏳ សាកល្បង' : `${s.data.balance.left} / ${s.data.balance.quota} ថ្ងៃ` }}</span><span class="go">›</span></button>
      <button class="mrow" @click="go('history')"><span class="mt">🕘 ប្រវត្តិវត្តមាន</span><span class="go">›</span></button>
      <button class="mrow" @click="go('late')"><span class="mt">⏰ ជូនដំណឹងមកយឺត</span><span class="go">›</span></button>
      <button class="mrow" @click="go('holidays')"><span class="mt">🇰🇭 ថ្ងៃបុណ្យជាតិ</span><span class="go">›</span></button>
    </div>
    <h4 class="sec2">គណនី</h4>
    <div class="menu plain">
      <button class="mrow" @click="toast('📲 ប្រើបានពេលដាក់ app លើ server ពិតប្រាកដ')"><span class="mt">📲 ដាក់ app លើអេក្រង់ទូរស័ព្ទ</span><span class="go">›</span></button>
      <button class="mrow" @click="signOut"><span class="mt" style="color:#dc2626">🚪 ចាកចេញ / ប្តូរអ្នកប្រើ</span><span class="go">›</span></button>
    </div>
  </section>
</template>

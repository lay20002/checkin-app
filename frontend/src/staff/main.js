import { createApp } from 'vue';
import './staff.css';
import StaffApp from './StaffApp.vue';
import { resume } from './store.js';
import { loadPageInfo } from '../shared/config.js';
import { startI18n } from '../shared/i18n.js';
import shared from '../shared/english.json';
import english from './english.json';

loadPageInfo().then(resume).then(() => {
  createApp(StaffApp).mount('#app');
  startI18n(shared, english);
});

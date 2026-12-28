import { createApp } from 'vue';
import './admin.css';
import AdminApp from './AdminApp.vue';
import { resume } from './store.js';
import { loadPageInfo } from '../shared/config.js';
import { startI18n } from '../shared/i18n.js';
import shared from '../shared/english.json';
import english from './english.json';

loadPageInfo().then(resume).then(() => {
  createApp(AdminApp).mount('#app');
  startI18n(shared, english);
});

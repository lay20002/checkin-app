import { reactive } from 'vue';

/** Company settings the pages need. In Code.gs these were in CONFIG. */
export const COMPANY = 'បុរីមង្គលភ្នំពេញ';
export const COMPANY_EN = 'Borey Mongkul Phnom Penh';
export const LOGO = './logo.png';
export const REQUIRE_GPS = true;
export const REQUIRE_SELFIE = false;

/** 'java' = the real server. 'sample' = invented data inside the page, no server needed. Set by VITE_BACKEND in .env. */
export const BACKEND = import.meta.env.VITE_BACKEND || 'sample';
/** Facts from the server before anyone signs in. */
export const page = reactive({ loginPin: true });
export async function loadPageInfo() {
  if (BACKEND !== 'java') return;
  try { Object.assign(page, await (await fetch('/api/info', { signal: AbortSignal.timeout(10000) })).json()); } catch { /* the sign-in page will say that the server is not reachable */ }
}

/**
 * Keeps the sign-in when the page is refreshed. sessionStorage belongs to one tab:
 * closing the tab signs out, so nobody finds it open later on a shared phone or computer.
 */
export function remember(key, value) {
  try {
    if (value) sessionStorage.setItem(key, JSON.stringify(value)); else sessionStorage.removeItem(key);
  } catch { /* private window: a refresh signs out */ }
}
export function remembered(key) {
  try { return JSON.parse(sessionStorage.getItem(key)); } catch { return null; }
}
/** True when the server refused the sign-in itself, not when the internet or the server is down. */
export const refused = (e) => e.status >= 400 && e.status < 500;

import { reactive } from 'vue';

export const toastState = reactive({ text: '', kind: '' });
let timer;

/** kind: 'ok' | 'err' | 'info'. keep = stay until the next message. */
export function toast(text, kind = 'info', keep = false) {
  clearTimeout(timer);
  Object.assign(toastState, { text, kind });
  if (!keep) timer = setTimeout(hideToast, kind === 'err' ? 6000 : 3500);
}
export function hideToast() { toastState.kind = ''; }

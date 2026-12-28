/** Yes/No box and message box, in place of the browser's confirm() and alert(). */
import { reactive } from 'vue';

export const askState = reactive({ text: '', yesNo: true, done: null });
const open = (text, yesNo) => new Promise((resolve) => {
  Object.assign(askState, { text, yesNo, done: (answer) => { askState.done = null; resolve(answer); } });
});
/** if (await ask('Delete?')) ... */
export const ask = (text) => open(text, true);
export const tell = (text) => open(text, false);

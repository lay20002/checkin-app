import { hideToast, toast } from './toast.js';

/**
 * Opens the photo picker and gives back a small JPEG as a data: address.
 * square = cut to a square (profile photo). selfie = open the front camera on a phone.
 */
export function pickPhoto({ max = 900, quality = 0.72, square = false, selfie = false } = {}) {
  return new Promise((resolve) => {
    const input = Object.assign(document.createElement('input'), { type: 'file', accept: 'image/*' });
    if (selfie) input.setAttribute('capture', 'user');
    input.onchange = () => {
      const file = input.files?.[0];
      if (!file) return;
      toast('📷 កំពុងរៀបចំរូប...', 'info', true);
      const img = new Image();
      img.onload = () => {
        const c = document.createElement('canvas'), g = c.getContext('2d');
        if (square) {
          const m = Math.min(img.width, img.height);
          c.width = c.height = max;
          g.drawImage(img, (img.width - m) / 2, (img.height - m) / 2, m, m, 0, 0, max, max);
        } else {
          const k = Math.min(1, max / Math.max(img.width, img.height));
          c.width = Math.round(img.width * k); c.height = Math.round(img.height * k);
          g.drawImage(img, 0, 0, c.width, c.height);
        }
        URL.revokeObjectURL(img.src);
        hideToast();
        resolve(c.toDataURL('image/jpeg', quality));
      };
      img.onerror = () => toast('មិនអាចអានរូបបានទេ។ សូមសាកម្តងទៀត', 'err');
      img.src = URL.createObjectURL(file);
    };
    input.click();
  });
}

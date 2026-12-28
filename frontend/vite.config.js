import { defineConfig } from 'vite';
import vue from '@vitejs/plugin-vue';

// Two pages, like the old app: index.html = Staff, admin.html = Admin.
export default defineConfig({
  base: './',
  plugins: [vue()],
  build: {
    chunkSizeWarningLimit: 1200, // ExcelJS is big, and loads only when someone taps an Excel button
    rollupOptions: { input: ['index.html', 'admin.html'] },
  },
  // `npm run dev`: send /api to Spring Boot. Admin calls have their own port
  server: { proxy: { '/api/admin': 'http://localhost:8081', '/api': 'http://localhost:8080' } },
});

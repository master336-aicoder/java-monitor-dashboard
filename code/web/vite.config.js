import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// The application is always served under /monitor (dev, prod and nginx).
const proxy = {
  '/monitor/api': { target: 'http://127.0.0.1:18080', changeOrigin: true },
  '/monitor/agent': { target: 'http://127.0.0.1:18080', changeOrigin: true },
  '/monitor/v3': { target: 'http://127.0.0.1:18080', changeOrigin: true },
  '/monitor/swagger-ui': { target: 'http://127.0.0.1:18080', changeOrigin: true }
}

export default defineConfig({
  base: '/monitor/',
  plugins: [vue()],
  server: { port: 5173, proxy },
  preview: { port: 4173, proxy },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 1200,
    rollupOptions: {
      output: {
        manualChunks: { echarts: ['echarts'], vendor: ['vue', 'vue-router', 'axios'] }
      }
    }
  }
})
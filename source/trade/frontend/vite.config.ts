import { defineConfig } from 'vitest/config'
import vue from '@vitejs/plugin-vue'
import path from 'node:path'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

// Keep Element Plus styles provided by the global CSS fallback.
const elementPlusResolverOptions = { importStyle: false } as const
const apiProxyTarget = process.env.VITE_API_PROXY_TARGET || process.env.E2E_API_BASE_URL || 'http://localhost:18080'

export default defineConfig({
  plugins: [
    vue(),
    AutoImport({
      imports: ['vue', 'vue-router', 'pinia'],
      resolvers: [ElementPlusResolver(elementPlusResolverOptions)],
      dts: 'src/auto-imports.d.ts',
    }),
    Components({
      resolvers: [ElementPlusResolver(elementPlusResolverOptions)],
      dts: 'src/components.d.ts',
    }),
  ],
  optimizeDeps: {
    include: [
      'element-plus',
      'element-plus/es',
      '@element-plus/icons-vue',
    ],
  },
  resolve: {
    alias: {
      '@': path.resolve(__dirname, 'src'),
    },
  },
  server: {
    host: '0.0.0.0',
    port: 5173,
    proxy: {
      '/api': {
        target: apiProxyTarget,
        changeOrigin: true,
      },
    },
  },
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          const normalizedId = id.replace(/\\/g, '/')

          if (!normalizedId.includes('/node_modules/')) {
            return undefined
          }

          if (
            normalizedId.includes('/node_modules/vue/') ||
            normalizedId.includes('/node_modules/vue-router/') ||
            normalizedId.includes('/node_modules/pinia/')
          ) {
            return 'vue-vendor'
          }

          if (
            normalizedId.includes('/node_modules/element-plus/') ||
            normalizedId.includes('/node_modules/@element-plus/')
          ) {
            return 'element-plus'
          }

          if (normalizedId.includes('/node_modules/echarts/') || normalizedId.includes('/node_modules/zrender/')) {
            return 'echarts'
          }

          if (normalizedId.includes('/node_modules/axios/')) {
            return 'http-vendor'
          }

          return 'vendor'
        },
      },
    },
  },
  test: {
    environment: 'jsdom',
    globals: false,
    include: ['src/**/*.test.ts', 'src/**/*.spec.ts'],
    coverage: {
      provider: 'v8',
      reporter: ['text', 'html', 'json', 'lcov'],
      reportsDirectory: 'coverage',
      include: [
        'src/utils/format.ts',
        'src/utils/clientFlow.ts',
        'src/api/aiAdvisor.ts',
        'src/api/trade.ts',
        'src/api/reconciliation.ts',
        'src/api/operationTrade.ts',
      ],
      exclude: ['src/**/*.d.ts'],
    },
  },
})

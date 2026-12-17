/**********************************
 * @Author: Ronnie Zhang
 * @LastEditor: Ronnie Zhang
 * @LastEditTime: 2023/12/05 21:31:02
 * @Email: zclzone@outlook.com
 * Copyright © 2023 Ronnie Zhang(大脸怪) | https://isme.top
 **********************************/

import { existsSync } from 'node:fs'
import path from 'node:path'
import Vue from '@vitejs/plugin-vue'
import VueJsx from '@vitejs/plugin-vue-jsx'
import Unocss from 'unocss/vite'
import AutoImport from 'unplugin-auto-import/vite'
import { NaiveUiResolver } from 'unplugin-vue-components/resolvers'
import Components from 'unplugin-vue-components/vite'
import { defineConfig, loadEnv } from 'vite'
import removeNoMatch from 'vite-plugin-router-warn'
import VueDevTools from 'vite-plugin-vue-devtools'
import { pluginIcons, pluginPagePathes } from './build/plugin-isme'

function ProNaiveUiResolver() {
  return (componentName) => {
    if (componentName.startsWith('Pro')) {
      return { name: componentName, from: 'pro-naive-ui' }
    }
  }
}

// 1.0.9 只有根入口。安装支持分包的版本后，直接使用 npm 包声明的 exports。
function camundaAliases() {
  const pkg = '@zeng-alt/camunda7-ui'
  const installed = path.resolve('node_modules', pkg, 'dist')
  if (existsSync(path.join(installed, 'viewer.es.js')))
    return {}

  const local = path.resolve('../../camunda7-ui/dist')
  const entries = ['modeler', 'viewer', 'form-preview']
  const ready = entries.every(name => existsSync(path.join(local, `${name}.es.js`)) && existsSync(path.join(local, `${name}.css`)))
  return Object.fromEntries(entries.flatMap(name => [
    [`${pkg}/${name}`, ready ? path.join(local, `${name}.es.js`) : pkg],
    [`${pkg}/${name}.css`, ready ? path.join(local, `${name}.css`) : `${pkg}/style.css`],
  ]))
}

export default defineConfig(({ mode }) => {
  const viteEnv = loadEnv(mode, process.cwd())
  const { VITE_PUBLIC_PATH, VITE_PROXY_TARGET, VITE_PROXY_CAMUNDA_TARGET } = viteEnv

  return {
    base: VITE_PUBLIC_PATH || '/',
    plugins: [
      Vue(),
      VueJsx(),
      VueDevTools(),
      Unocss(),
      AutoImport({
        exclude: [/[\\/](?:node_modules|\.git|dist)[\\/]/],
        imports: [
          'vue',
          'vue-router',
          {
            'pro-naive-ui': [
              'useRequest',
              'useNDataTable',
            ],
          },
        ],
        dts: false,
      }),
      Components({
        resolvers: [
          NaiveUiResolver(),
          ProNaiveUiResolver(),
        ],
        dts: false,
      }),
      // 自定义插件，用于生成页面文件的path，并添加到虚拟模块
      pluginPagePathes(),
      // 自定义插件，用于生成自定义icon，并添加到虚拟模块
      pluginIcons(),
      // 移除非必要的vue-router动态路由警告: No match found for location with path
      removeNoMatch(),
    ],
    resolve: {
      alias: {
        '@': path.resolve(process.cwd(), 'src'),
        '~': path.resolve(process.cwd()),
        ...camundaAliases(),
      },
      // 同级组件库与应用共享 Vue、Naive UI 和编辑器实例。
      dedupe: [
        'vue',
        'naive-ui',
        '@codemirror/autocomplete',
        '@codemirror/commands',
        '@codemirror/language',
        '@codemirror/state',
        '@codemirror/view',
      ],
    },
    server: {
      host: '0.0.0.0',
      port: 3200,
      open: false,
      proxy: {
        // 8080：/api/v1/admin/* 及后续内容
        '/admin': {
          target: VITE_PROXY_TARGET,
          changeOrigin: true,
          rewrite: path => path.replace(/^\/admin/, ''),
          secure: false,
          configure: (proxy, options) => {
            // 配置此项可在响应头中看到请求的真实地址
            proxy.on('proxyRes', (proxyRes, req) => {
              proxyRes.headers['x-real-url'] = new URL(req.url || '', options.target)?.href || ''
            })
          },
        },
        // 8081：/api/camunda/* 及后续内容
        '/camunda': {
          target: VITE_PROXY_CAMUNDA_TARGET,
          changeOrigin: true,
          rewrite: path => path.replace(/^\/camunda/, ''),
          secure: false,
          configure: (proxy, options) => {
            // 配置此项可在响应头中看到请求的真实地址
            proxy.on('proxyRes', (proxyRes, req) => {
              proxyRes.headers['x-real-url'] = new URL(req.url || '', options.target)?.href || ''
            })
          },
        },
      },
    },
    optimizeDeps: {
      include: ['vue3-intro-step'],
    },
    build: {
      chunkSizeWarningLimit: 1024, // chunk 大小警告的限制（单位kb）
      rollupOptions: {
        output: {
          manualChunks(id) {
            if (/\/node_modules\/(?:vue|vue-router|pinia|@vue\/[^/]+)\//.test(id))
              return 'vue-runtime'
            if (/\/node_modules\/(?:@codemirror|@lezer)\//.test(id))
              return 'codemirror'

            if (id.includes('/camunda7-ui/dist/chunks/')) {
              // 查看器和设计器共用引擎与运行时，不能让 Rollup 将它们并入属性面板。
              if (id.includes('~viewer-') || id.includes('/rolldown-runtime-'))
                return 'bpmn-viewer'
              return id.match(/\/(bpmn-\w+)~/)?.[1]
            }
          },
        },
      },
    },
  }
})

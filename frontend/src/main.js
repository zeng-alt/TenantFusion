/**********************************
 * @Description: 入口文件
 * @FilePath: main.js
 * @Author: Ronnie Zhang
 * @LastEditor: Ronnie Zhang
 * @LastEditTime: 2023/12/04 22:41:32
 * @Email: zclzone@outlook.com
 * Copyright © 2023 Ronnie Zhang(大脸怪) | https://isme.top
 **********************************/

import { plugin } from '@formkit/vue'
import { formkitConfig } from '@zeng-alt/formkit-form-builder/renderer'
import { createApp } from 'vue'

import App from './App.vue'
import { setupDirectives } from './directives'
import { setupRouter } from './router'
import { setupStore } from './store'
import { lStorage, setupNaiveDiscreteApi } from './utils'
import { migrateLoginInfo } from './utils/storage/loginPreference'

import '@/styles/reset.css'
import '@/styles/global.css'
import 'uno.css'
import '@zeng-alt/formkit-form-builder/builder.css'

async function bootstrap() {
  migrateLoginInfo(lStorage)
  const app = createApp(App)
  setupStore(app)
  setupDirectives(app)
  await setupRouter(app)
  app.use(plugin, formkitConfig())
  app.mount('#app')
  setupNaiveDiscreteApi()
}

bootstrap()

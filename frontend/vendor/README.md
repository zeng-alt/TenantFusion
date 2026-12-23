# 流程组件临时依赖

`@zeng-alt/camunda7-ui` 的 npm 版本 `1.0.9` 只有统一入口。为了让流程查看和表单预览按需加载，项目暂时使用仓库内的 `1.0.9-split.5782f52` 包。执行 `pnpm install --frozen-lockfile` 即可安装，校验值见 `pnpm-lock.yaml`，无需在相邻目录检出组件源码。

包来自 `camunda7-ui` 的提交 `5782f527c46c47d8bdb53d5098b1caad303781c6`。将该版本的构建目录 `dist`、原始清单、说明、变更记录和许可证放入临时目录，在清单中设置上述版本号、`private: true` 和 `gitHead`，再运行 `npm pack --offline --ignore-scripts`。包内保留原始 `LICENSE`。

当正式版本提供 `modeler`、`viewer`、`form-preview` 及其 CSS 入口后，用 `pnpm add --save-exact @zeng-alt/camunda7-ui@版本号` 更新依赖和锁文件。执行 `pnpm test` 和 `pnpm build --manifest`，确认预览入口不再引用设计器后即可移除临时包。

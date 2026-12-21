import { rsbuildConfig } from "@halo-dev/ui-plugin-bundler-kit/rsbuild";
import Icons from "unplugin-icons/rspack";
import { pluginSass } from "@rsbuild/plugin-sass";
import type { RsbuildConfig, RsbuildPlugin } from "@rsbuild/core";

const scopeLotteryCardCssPlugin = (): RsbuildPlugin => ({
  name: "lottery:scope-card-css",
  setup(api) {
    api.transform({ test: /lottery-card\.css$/ }, ({ code }) => {
      const keyframesToPrefix = [
        "header-glow",
        "float1",
        "float2",
        "float3",
        "breathe",
        "btn-pulse",
        "btn-shine",
        "twinkle",
        "toast-in",
        "skeleton-pulse",
      ];

      let transformed = code
        .replace(/:root\s*\{/g, ".lottery-card-editor-wrapper{")
        .replace(
          /\.dark\s*,\s*\[data-theme\s*=\s*["']?dark["']?\]\s*\{/g,
          '.dark .lottery-card-editor-wrapper,[data-theme="dark"] .lottery-card-editor-wrapper{'
        );

      for (const name of keyframesToPrefix) {
        transformed = transformed
          .replace(new RegExp(`@keyframes\\s+${name}\\b`, "g"), `@keyframes lottery-${name}`)
          .replace(new RegExp(`(animation(?:-name)?\\s*:[^;{}]*?)\\b${name}\\b`, "g"), `$1lottery-${name}`);
      }

      return `@layer halo-plugins.lottery {\n${transformed}\n}`;
    });
  },
});

export default rsbuildConfig({
  rsbuild: {
    resolve: {
      alias: {
        "@": "./src",
      },
    },
    plugins: [pluginSass(), scopeLotteryCardCssPlugin()],
    tools: {
      rspack: {
        plugins: [Icons({ compiler: "vue3" })],
      },
    },
  },
}) as RsbuildConfig;

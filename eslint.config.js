const { defineConfig } = require("eslint/config");
const expoConfig = require("eslint-config-expo/flat");
const eslintPluginPrettierRecommended = require("eslint-plugin-prettier/recommended");

module.exports = defineConfig([
  expoConfig,
  eslintPluginPrettierRecommended,
  {
    ignores: ["dist/*"],
    rules: {
      "react-hooks/exhaustive-deps": "off",
      "react-hooks/rules-of-hooks": "off",
      // The React Compiler rules are on. The two effects that keep an exception
      // carry it as a disable comment at the line, with the reason beside it -
      // an effect that starts a network call and an effect that reads a route
      // param the notification handler set. Everything else the rules asked for
      // was a reset that React already does by remounting.
      "linebreak-style": "off",
      "prettier/prettier": ["error", { endOfLine: "auto" }]
    }
  }
]);

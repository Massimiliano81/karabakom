// SPDX-License-Identifier: Apache-2.0
{{flutter_js}}
{{flutter_build_config}}
// Keep fallback requests on the installation even for provider-supplied text.
_flutter.loader.load({
  config: {fontFallbackBaseUrl: new URL('assets/fonts/', document.baseURI).href}
});
